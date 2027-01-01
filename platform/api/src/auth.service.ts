import {
  Injectable, UnauthorizedException, ConflictException,
  InternalServerErrorException, ServiceUnavailableException,
} from '@nestjs/common';
import {
  createHmac, randomBytes, randomInt, scrypt as scryptCallback, timingSafeEqual,
} from 'node:crypto';
import { promisify } from 'node:util';
import { PrismaService } from './prisma.service';
import { LoginDto, RegisterDto, VerifyEmailOtpDto } from './auth.dto';

const scrypt = promisify(scryptCallback);
const TOKEN_TTL_SECONDS = 15 * 60;
const OTP_TTL_MS = 10 * 60 * 1000;
const OTP_MAX_ATTEMPTS = 5;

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

  private otpHash(userId: string, code: string): string {
    return createHmac('sha256', this.secret()).update(`email-otp:${userId}:${code}`).digest('hex');
  }

  private async sendEmailOtp(email: string, userId: string): Promise<void> {
    const apiKey = process.env.RESEND_API_KEY;
    const from = process.env.BIZFLOW_EMAIL_FROM;
    if (!apiKey || !from) {
      throw new ServiceUnavailableException('Email verification delivery is not configured.');
    }
    const code = randomInt(0, 1_000_000).toString().padStart(6, '0');
    await this.prisma.emailOtp.upsert({
      where: { userId },
      create: {
        userId, codeHash: this.otpHash(userId, code),
        expiresAt: new Date(Date.now() + OTP_TTL_MS), attempts: 0,
      },
      update: {
        codeHash: this.otpHash(userId, code),
        expiresAt: new Date(Date.now() + OTP_TTL_MS), attempts: 0,
        createdAt: new Date(),
      },
    });
    const response = await fetch('https://api.resend.com/emails', {
      method: 'POST',
      headers: { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        from,
        to: [email],
        subject: 'Verify your BizFlow account',
        text: `Your BizFlow verification code is ${code}. It expires in 10 minutes. If you did not request this, ignore this email.`,
        html: `<p>Your BizFlow verification code is:</p><p style="font-size:28px;font-weight:700;letter-spacing:6px">${code}</p><p>This code expires in 10 minutes. If you did not request this, ignore this email.</p>`,
      }),
    });
    if (!response.ok) {
      await this.prisma.emailOtp.deleteMany({ where: { userId } });
      throw new ServiceUnavailableException('Unable to deliver verification email. Check the email provider configuration.');
    }
  }

  async register(dto: RegisterDto) {
    const email = dto.email.trim().toLowerCase();
    const existing = await this.prisma.user.findUnique({ where: { email }, select: { id: true } });
    if (existing) throw new ConflictException('An account with this email already exists.');
    const passwordHash = await this.hashPassword(dto.password);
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
    await this.sendEmailOtp(user.email, user.id);
    return {
      ok: true,
      verificationRequired: true,
      message: 'A verification code has been sent to your email address.',
    };
  }

  async resendEmailOtp(emailInput: string) {
    const email = emailInput.trim().toLowerCase();
    const user = await this.prisma.user.findUnique({
      where: { email }, select: { id: true, email: true, emailVerifiedAt: true },
    });
    if (user && !user.emailVerifiedAt) await this.sendEmailOtp(user.email, user.id);
    return { ok: true, message: 'If the account needs verification, a code will be sent.' };
  }

  async verifyEmail(dto: VerifyEmailOtpDto) {
    const email = dto.email.trim().toLowerCase();
    const user = await this.prisma.user.findUnique({
      where: { email },
      select: { id: true, email: true, emailVerifiedAt: true },
    });
    if (!user) throw new UnauthorizedException('Invalid verification code.');
    if (user.emailVerifiedAt) {
      return { ok: true, message: 'Email address is already verified.' };
    }
    const otp = await this.prisma.emailOtp.findUnique({ where: { userId: user.id } });
    if (!otp || otp.expiresAt.getTime() <= Date.now() || otp.attempts >= OTP_MAX_ATTEMPTS) {
      throw new UnauthorizedException('Verification code is invalid or expired. Request a new code.');
    }
    const expected = Buffer.from(otp.codeHash, 'hex');
    const actual = Buffer.from(this.otpHash(user.id, dto.code), 'hex');
    if (expected.length !== actual.length || !timingSafeEqual(expected, actual)) {
      await this.prisma.emailOtp.updateMany({
        where: { userId: user.id, attempts: { lt: OTP_MAX_ATTEMPTS } },
        data: { attempts: { increment: 1 } },
      });
      throw new UnauthorizedException('Verification code is invalid or expired.');
    }
    await this.prisma.$transaction([
      this.prisma.user.update({
        where: { id: user.id }, data: { emailVerifiedAt: new Date() },
      }),
      this.prisma.emailOtp.delete({ where: { userId: user.id } }),
    ]);
    return {
      ok: true,
      user: { id: user.id, email: user.email },
      accessToken: this.issueToken(user),
      tokenType: 'Bearer',
      expiresIn: TOKEN_TTL_SECONDS,
    };
  }

  async login(dto: LoginDto) {
    const email = dto.email.trim().toLowerCase();
    const user = await this.prisma.user.findUnique({
      where: { email },
      select: {
        id: true, email: true, passwordHash: true, isActive: true, emailVerifiedAt: true,
        memberships: {
          select: { role: true, business: { select: { id: true, name: true, currency: true } } },
        },
      },
    });
    if (!user || !user.isActive || !(await this.verifyPassword(dto.password, user.passwordHash))) {
      throw new UnauthorizedException('Email or password is incorrect.');
    }
    if (!user.emailVerifiedAt) {
      throw new UnauthorizedException('Verify your email address before signing in.');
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
