const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const request = require('supertest');
const { Test } = require('@nestjs/testing');
const { ValidationPipe } = require('@nestjs/common');
const { AppModule } = require('../dist/app.module');
const { AuthService } = require('../dist/auth.service');
const { PrismaService } = require('../dist/prisma.service');

process.env.JWT_SECRET = 'ci-only-jwt-secret-with-more-than-32-characters';
process.env.MFA_ENCRYPTION_KEY = '0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef';

let app, prisma, auth;
let userA, userB, businessA, businessB;

test('HTTP business route enforces bearer auth and tenant membership', async () => {
  const moduleRef = await Test.createTestingModule({ imports: [AppModule] }).compile();
  app = moduleRef.createNestApplication();
  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(new ValidationPipe({ whitelist: true, forbidNonWhitelisted: true, transform: true }));
  await app.init();
  prisma = moduleRef.get(PrismaService);
  auth = moduleRef.get(AuthService);

  const suffix = randomUUID();
  userA = await prisma.user.create({ data: { email: `api-a-${suffix}@example.test`, passwordHash: 'test-only', emailVerifiedAt: new Date() } });
  userB = await prisma.user.create({ data: { email: `api-b-${suffix}@example.test`, passwordHash: 'test-only' } });
  businessA = await prisma.business.create({ data: { name: `API Tenant A ${suffix}` } });
  businessB = await prisma.business.create({ data: { name: `API Tenant B ${suffix}` } });
  await prisma.membership.create({ data: { userId: userA.id, businessId: businessA.id, role: 'OWNER' } });
  await prisma.membership.create({ data: { userId: userB.id, businessId: businessB.id, role: 'OWNER' } });

  const tokenA = auth.issueToken({ id: userA.id, email: userA.email });
  const mfaChallenge = auth.issueToken({ id: userA.id, email: userA.email }, 'mfa');

  await request(app.getHttpServer())
    .get('/api/v1/business/profile')
    .set('Authorization', `Bearer ${tokenA}`)
    .set('x-business-id', businessA.id)
    .expect(200)
    .then((response) => {
      assert.equal(response.body.business.id, businessA.id);
    });

  await request(app.getHttpServer())
    .get('/api/v1/business/profile')
    .set('Authorization', `Bearer ${tokenA}`)
    .set('x-business-id', businessB.id)
    .expect(403);

  await request(app.getHttpServer())
    .get('/api/v1/business/profile')
    .set('Authorization', `Bearer ${mfaChallenge}`)
    .set('x-business-id', businessA.id)
    .expect(401);

  await request(app.getHttpServer())
    .get('/api/v1/business/profile')
    .set('x-business-id', businessA.id)
    .expect(401);

  const initialSession = await auth.issueSession({
    id: userA.id,
    email: userA.email,
    memberships: [{ role: 'OWNER', business: { id: businessA.id, name: businessA.name, currency: 'LKR' } }],
  });
  const rotated = await request(app.getHttpServer())
    .post('/api/v1/auth/refresh')
    .send({ refreshToken: initialSession.refreshToken })
    .expect(201);
  assert.ok(rotated.body.refreshToken);
  assert.notEqual(rotated.body.refreshToken, initialSession.refreshToken);

  await request(app.getHttpServer())
    .post('/api/v1/auth/refresh')
    .send({ refreshToken: initialSession.refreshToken })
    .expect(401);

  await request(app.getHttpServer())
    .post('/api/v1/auth/logout')
    .send({ refreshToken: rotated.body.refreshToken })
    .expect(201);

  await request(app.getHttpServer())
    .post('/api/v1/auth/refresh')
    .send({ refreshToken: rotated.body.refreshToken })
    .expect(401);
});

test.after(async () => {
  if (businessA) await prisma.business.deleteMany({ where: { id: businessA.id } });
  if (businessB) await prisma.business.deleteMany({ where: { id: businessB.id } });
  if (userA) await prisma.user.deleteMany({ where: { id: userA.id } });
  if (userB) await prisma.user.deleteMany({ where: { id: userB.id } });
  if (app) await app.close();
});
