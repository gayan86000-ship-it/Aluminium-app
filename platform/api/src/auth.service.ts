import { Injectable, UnauthorizedException, ConflictException, InternalServerErrorException } from '@nestjs/common';
import { createHmac, randomBytes, scrypt as scryptCallback, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';
import { PrismaService } from './prisma.service';
import { LoginDto, RegisterDto } from './auth.dto';

const scrypt = promisify(scryptCallback);
const TOKEN_TTL_SECONDS = 15 * 60;

type TokenClaims = { sub: string; email: string; iat: number; exp: number };

@Injectable()
export class AuthService {
  constructor(private readonly prisma: PrismaService) {}

  private secret(): string {
    const value = process.env.JWT_SECRET;
    if (!value || value.length < 32) {
      throw new InternalServerErrorException('Authentication is not configured securely.');
    }
    return value;
  }

  private async hashPassword(password: string): Promise<string> {
    const salt = randomBytes(16);
    const derived = (await scrypt(password, salt, 64)) as Buffer;
    return `scrypt:${salt.toString('hex')}:${derived.toString('hex')}`;
  }

  private async verifyPassword(password: string, stored: string): Promise<boolean> {
    const [scheme, saltHex, hashHex] = stored.split(':');
    if (scheme !== 'scrypt' || !saltHex || !hashHex) return false;
    const expected = Buffer.from(hashHex, 'hex');
    const actual = (await scrypt(password, Buffer.from(saltHex, 'hex'), expected.length)) as Buffer;
    return expected.length === actual.length && timingSafeEqual(expected, actual);
  }

  private issueToken(user: { id: string; email: string }): string {
    const now = Math.floor(Date.now() / 1000);
    const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const payload = Buffer.from(JSON.stringify({
      sub: user.id, email: user.email, iat: now, exp: now + TOKEN_TTL_SECONDS,
    } satisfies TokenClaims)).toString('base64url');
    const unsigned = `${header}.${payload}`;
    const signature = createHmac('sha256', this.secret()).update(unsigned).digest('base64url');
    return `${unsigned}.${signature}`;
  }

  verifyToken(token: string): TokenClaims {
    const parts = token.split('.');
    if (parts.length !== 3) throw new UnauthorizedException('Invalid access token.');
    const unsigned = `${parts[0]}.${parts[1]}`;
    const expected = createHmac('sha256', this.secret()).update(unsigned).digest();
    let actual: Buffer;
    try { actual = Buffer.from(parts[2], 'base64url'); } catch { throw new UnauthorizedException('Invalid access token.'); }
    if (actual.length !== expected.length || !timingSafeEqual(actual, expected)) {
      throw new UnauthorizedException('Invalid access token.');
    }
    try {
      const claims = JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8')) as TokenClaims;
      if (!claims.sub || !claims.email || !Number.isFinite(claims.exp) || claims.exp <= Date.now() / 1000) {
        throw new Error('expired');
      }
      return claims;
    } catch {
      throw new UnauthorizedException('Access token is invalid or expired.');
    }
  }

  async register(dto: RegisterDto) {
    const email = dto.email.trim().toLowerCase();
    const existing = await this.prisma.user.findUnique({ where: { email }, select: { id: true } });
    if (existing) throw new ConflictException('An account with this email already exists.');
    const passwordHash = await this.hashPassword(dto.password);
    try {
      const user = await this.prisma.$transaction(async (tx) => {
        const created = await tx.user.create({
          data: { email, passwordHash },
          select: { id: true, email: true },
        });
        const business = await tx.business.create({
          data: { name: dto.businessName.trim(), currency: 'LKR', locale: 'en' },
          select: { id: true, name: true, currency: true },
        });
        await tx.membership.create({
          data: { userId: created.id, businessId: business.id, role: 'OWNER' },
        });
        return { ...created, business };
      });
      return {
        ok: true,
        user: { id: user.id, email: user.email },
        businesses: [user.business],
        accessToken: this.issueToken(user),
        tokenType: 'Bearer',
        expiresIn: TOKEN_TTL_SECONDS,
      };
    } catch (error) {
      if (error instanceof ConflictException) throw error;
      throw error;
    }
  }

  async login(dto: LoginDto) {
    const email = dto.email.trim().toLowerCase();
    const user = await this.prisma.user.findUnique({
      where: { email },
      select: {
        id: true, email: true, passwordHash: true, isActive: true,
        memberships: {
          select: { role: true, business: { select: { id: true, name: true, currency: true } } },
        },
      },
    });
    if (!user || !user.isActive || !(await this.verifyPassword(dto.password, user.passwordHash))) {
      throw new UnauthorizedException('Email or password is incorrect.');
    }
    return {
      ok: true,
      user: { id: user.id, email: user.email },
      businesses: user.memberships.map((membership) => ({
        ...membership.business, role: membership.role,
      })),
      accessToken: this.issueToken(user),
      tokenType: 'Bearer',
      expiresIn: TOKEN_TTL_SECONDS,
    };
  }
}
