const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { PrismaClient } = require('@prisma/client');

const prisma = new PrismaClient();

test('PostgreSQL is reachable and membership scoping isolates tenants', async (t) => {
  await prisma.$connect();
  const suffix = randomUUID();
  const emailA = `tenant-a-${suffix}@example.test`;
  const emailB = `tenant-b-${suffix}@example.test`;
  let userA, userB, businessA, businessB;

  try {
    userA = await prisma.user.create({ data: { email: emailA, passwordHash: 'test-only' } });
    userB = await prisma.user.create({ data: { email: emailB, passwordHash: 'test-only' } });
    businessA = await prisma.business.create({ data: { name: `Tenant A ${suffix}` } });
    businessB = await prisma.business.create({ data: { name: `Tenant B ${suffix}` } });
    await prisma.membership.create({
      data: { userId: userA.id, businessId: businessA.id, role: 'OWNER' },
    });
    await prisma.membership.create({
      data: { userId: userB.id, businessId: businessB.id, role: 'OWNER' },
    });

    const allowed = await prisma.membership.findUnique({
      where: { businessId_userId: { businessId: businessA.id, userId: userA.id } },
    });
    const crossTenant = await prisma.membership.findUnique({
      where: { businessId_userId: { businessId: businessA.id, userId: userB.id } },
    });
    assert.ok(allowed, 'owner should see their own business membership');
    assert.equal(crossTenant, null, 'a different tenant owner must not have membership access');
  } finally {
    if (businessA) await prisma.business.deleteMany({ where: { id: businessA.id } });
    if (businessB) await prisma.business.deleteMany({ where: { id: businessB.id } });
    if (userA) await prisma.user.deleteMany({ where: { id: userA.id } });
    if (userB) await prisma.user.deleteMany({ where: { id: userB.id } });
  }
});

test.after(async () => {
  await prisma.$disconnect();
});
