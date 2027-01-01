import {
  Injectable, UnauthorizedException, ConflictException,
  InternalServerErrorException, ServiceUnavailableException,
} from '@nestjs/common';
import {
  createCipheriv, createDecipheriv, createHmac, randomBytes, randomInt, scrypt as scryptCallback, timingSafeEqual,
} from 'node:crypto';
import { promisify } from 'node:util';
import { PrismaService } from './prisma.service';
import { LoginDto, RegisterDto, VerifyEmailOtpDto } from './auth.dto';

const scrypt = promisify(scryptCallback);
const TOKEN_TTL_SECONDS = 15 * 60;
const OTP_TTL_MS = 10 * 60 * 1000;
const OTP_MAX_ATTEMPTS = 5;

type TokenClaims = { sub: string; email: string; iat: number; exp: number; purpose?: string };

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

  private issueToken(user: { id: string; email: string }, purpose?: string): string {
    const now = Math.floor(Date.now() / 1000);
    const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const payload = Buffer.from(JSON.stringify({
      sub: user.id, email: user.email, iat: now, exp: now + TOKEN_TTL_SECONDS, ...(purpose ? { purpose } : {}),
    } satisfies TokenClaims)).toString('base64url');
    const unsigned = `${header}.${payload}`;
    const signature = createHmac('sha256', this.secret()).update(unsigned).digest('base64url');
    return `${unsigned}.${signature}`;
  }

  verifyToken(token: string): TokenClaims {
    const parts = token.split('.');
    if (parts.length !== 3) throw new UnauthorizedException('Invalid access token.');
    try {
      const header = JSON.parse(Buffer.from(parts[0], 'base64url').toString('utf8')) as { alg?: string; typ?: string };
      if (header.alg !== 'HS256' || header.typ !== 'JWT') throw new Error('algorithm');
    } catch {
      throw new UnauthorizedException('Invalid access token.');
    }
    const unsigned = `${parts[0]}.${parts[1]}`;
    const expected = createHmac('sha256', this.secret()).update(unsigned).digest();
    const actual = Buffer.from(parts[2], 'base64url');
    if (actual.length !== expected.length || !timingSafeEqual(expected, actual)) {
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

  private refreshTokenHash(token: string): string {
    return createHmac('sha256', this.secret()).update(`refresh-token:${token}`).digest('hex');
  }

  private async issueSession(user: {
    id: string;
    email: string;
    memberships?: Array<{ role: string; business: { id: string; name: string; currency: string } }>;
  }) {
    const refreshToken = randomBytes(48).toString('base64url');
    await this.prisma.refreshSession.create({
      data: {
        userId: user.id,
        tokenHash: this.refreshTokenHash(refreshToken),
        expiresAt: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000),
      },
    });
    return {
      ok: true,
      user: { id: user.id, email: user.email },
      businesses: (user.memberships ?? []).map((membership) => ({
        ...membership.business, role: membership.role,
      })),
      accessToken: this.issueToken(user),
      refreshToken,
      tokenType: 'Bearer',
      expiresIn: TOKEN_TTL_SECONDS,
      refreshExpiresIn: 30 * 24 * 60 * 60,
    };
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
    const existingOtp = await this.prisma.emailOtp.findUnique({ where: { userId }, select: { createdAt: true } });
    if (existingOtp && Date.now() - existingOtp.createdAt.getTime() < 60_000) return;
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
      where: { email }, select: { id: true, email: true, emailVerifiedAt: true, memberships: { select: { role: true, business: { select: { id: true, name: true, currency: true } } } } },
    });
    if (user && !user.emailVerifiedAt) await this.sendEmailOtp(user.email, user.id);
    return { ok: true, message: 'If the account needs verification, a code will be sent.' };
  }

  async verifyEmail(dto: VerifyEmailOtpDto) {
    const email = dto.email.trim().toLowerCase();
    const user = await this.prisma.user.findUnique({
      where: { email },
      select: { id: true, email: true, emailVerifiedAt: true, memberships: { select: { role: true, business: { select: { id: true, name: true, currency: true } } } } },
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
    return this.issueSession(user);
  }


  private mfaKey(): Buffer {
    const configured = process.env.MFA_ENCRYPTION_KEY;
    if (!configured) throw new InternalServerErrorException('MFA encryption is not configured.');
    const key = /^[a-f0-9]{64}$/i.test(configured)
      ? Buffer.from(configured, 'hex')
      : Buffer.from(configured, 'base64');
    if (key.length !== 32) throw new InternalServerErrorException('MFA encryption key must decode to 32 bytes.');
    return key;
  }

  private encryptMfaSecret(secret: string): string {
    const iv = randomBytes(12);
    const cipher = createCipheriv('aes-256-gcm', this.mfaKey(), iv);
    const encrypted = Buffer.concat([cipher.update(secret, 'utf8'), cipher.final()]);
    return [iv.toString('base64url'), cipher.getAuthTag().toString('base64url'), encrypted.toString('base64url')].join('.');
  }

  private decryptMfaSecret(value: string): string {
    try {
      const [iv, tag, encrypted] = value.split('.');
      const decipher = createDecipheriv('aes-256-gcm', this.mfaKey(), Buffer.from(iv, 'base64url'));
      decipher.setAuthTag(Buffer.from(tag, 'base64url'));
      return Buffer.concat([decipher.update(Buffer.from(encrypted, 'base64url')), decipher.final()]).toString('utf8');
    } catch {
      throw new InternalServerErrorException('Stored MFA secret cannot be decrypted.');
    }
  }

  private base32Encode(input: Buffer): string {
    const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
    let bits = 0, value = 0, output = '';
    for (const byte of input) {
      value = (value << 8) | byte;
      bits += 8;
      while (bits >= 5) {
        output += alphabet[(value >>> (bits - 5)) & 31];
        bits -= 5;
      }
    }
    if (bits > 0) output += alphabet[(value << (5 - bits)) & 31];
    return output;
  }

  private base32Decode(input: string): Buffer {
    const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
    let bits = 0, value = 0;
    const output: number[] = [];
    for (const char of input.replace(/=+$/g, '').toUpperCase()) {
      const index = alphabet.indexOf(char);
      if (index < 0) throw new UnauthorizedException('Invalid authenticator secret.');
      value = (value << 5) | index;
      bits += 5;
      if (bits >= 8) {
        output.push((value >>> (bits - 8)) & 255);
        bits -= 8;
      }
    }
    return Buffer.from(output);
  }

  private totp(secret: string, counter: number): string {
    const message = Buffer.alloc(8);
    message.writeBigUInt64BE(BigInt(counter));
    const digest = createHmac('sha1', this.base32Decode(secret)).update(message).digest();
    const offset = digest[digest.length - 1] & 0x0f;
    const binary = ((digest[offset] & 0x7f) << 24) |
      ((digest[offset + 1] & 0xff) << 16) |
      ((digest[offset + 2] & 0xff) << 8) |
      (digest[offset + 3] & 0xff);
    return (binary % 1_000_000).toString().padStart(6, '0');
  }

  private verifyTotp(secret: string, code: string): boolean {
    if (!/^\\d{6}$/.test(code)) return false;
    const counter = Math.floor(Date.now() / 30_000);
    for (const drift of [-1, 0, 1]) {
      const expected = Buffer.from(this.totp(secret, counter + drift));
      const actual = Buffer.from(code);
      if (timingSafeEqual(expected, actual)) return true;
    }
    return false;
  }

  async setupMfa(userId: string) {
    const secret = this.base32Encode(randomBytes(20));
    await this.prisma.user.update({
      where: { id: userId },
      data: { mfaPendingSecretEncrypted: this.encryptMfaSecret(secret) },
    });
    const user = await this.prisma.user.findUnique({
      where: { id: userId }, select: { email: true },
    });
    const label = encodeURIComponent(`BizFlow:${user?.email ?? userId}`);
    const issuer = encodeURIComponent('BizFlow');
    const uri = `otpauth://totp/${label}?secret=${secret}&issuer=${issuer}&algorithm=SHA1&digits=6&period=30`;
    return { ok: true, secret, provisioningUri: uri, message: 'Add this account to an authenticator app, then confirm with its six-digit code.' };
  }

  async confirmMfa(userId: string, code: string) {
    const user = await this.prisma.user.findUnique({
      where: { id: userId },
      select: { mfaPendingSecretEncrypted: true },
    });
    if (!user?.mfaPendingSecretEncrypted) throw new UnauthorizedException('Start MFA setup first.');
    const secret = this.decryptMfaSecret(user.mfaPendingSecretEncrypted);
    if (!this.verifyTotp(secret, code)) throw new UnauthorizedException('Authenticator code is invalid.');
    await this.prisma.user.update({
      where: { id: userId },
      data: {
        mfaSecretEncrypted: user.mfaPendingSecretEncrypted,
        mfaPendingSecretEncrypted: null,
        mfaEnabledAt: new Date(),
      },
    });
    return { ok: true, mfaEnabled: true };
  }

  async disableMfa(userId: string, code: string) {
    const user = await this.prisma.user.findUnique({
      where: { id: userId }, select: { mfaSecretEncrypted: true },
    });
    if (!user?.mfaSecretEncrypted || !this.verifyTotp(this.decryptMfaSecret(user.mfaSecretEncrypted), code)) {
      throw new UnauthorizedException('Authenticator code is invalid.');
    }
    await this.prisma.user.update({
      where: { id: userId },
      data: { mfaSecretEncrypted: null, mfaPendingSecretEncrypted: null, mfaEnabledAt: null },
    });
    return { ok: true, mfaEnabled: false };
  }

  async verifyMfaChallenge(token: string, code: string) {
    const claims = this.verifyToken(token);
    if (claims.purpose !== 'mfa') throw new UnauthorizedException('Invalid MFA challenge.');
    const user = await this.prisma.user.findUnique({
      where: { id: claims.sub },
      select: { id: true, email: true, isActive: true, mfaSecretEncrypted: true, emailVerifiedAt: true, memberships: { select: { role: true, business: { select: { id: true, name: true, currency: true } } } } },
    });
    if (!user?.isActive || !user.emailVerifiedAt || !user.mfaSecretEncrypted ||
        !this.verifyTotp(this.decryptMfaSecret(user.mfaSecretEncrypted), code)) {
      throw new UnauthorizedException('Authenticator code is invalid.');
    }
    return this.issueSession(user);
  }

  async login(dto: LoginDto) {
    const email = dto.email.trim().toLowerCase();
    const user = await this.prisma.user.findUnique({
      where: { email },
      select: {
        id: true, email: true, passwordHash: true, isActive: true, emailVerifiedAt: true,
        mfaEnabledAt: true,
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
    if (user.mfaEnabledAt) {
      return {
        ok: true,
        mfaRequired: true,
        mfaToken: this.issueToken(user, 'mfa'),
        expiresIn: TOKEN_TTL_SECONDS,
      };
    }
    return this.issueSession(user);
  }

  async refreshSession(refreshToken: string) {
    const token = refreshToken.trim();
    if (token.length < 32 || token.length > 256) throw new UnauthorizedException('Invalid refresh token.');
    const tokenHash = this.refreshTokenHash(token);
    const session = await this.prisma.refreshSession.findUnique({
      where: { tokenHash },
      select: {
        id: true, expiresAt: true, revokedAt: true,
        user: {
          select: {
            id: true, email: true, isActive: true, emailVerifiedAt: true,
            memberships: { select: { role: true, business: { select: { id: true, name: true, currency: true } } } },
          },
        },
      },
    });
    const now = new Date();
    if (!session || session.revokedAt || session.expiresAt <= now ||
        !session.user.isActive || !session.user.emailVerifiedAt) {
      throw new UnauthorizedException('Refresh session is invalid or expired. Sign in again.');
    }
    const nextRefreshToken = randomBytes(48).toString('base64url');
    await this.prisma.$transaction(async (tx) => {
      const revoked = await tx.refreshSession.updateMany({
        where: { id: session.id, revokedAt: null, expiresAt: { gt: now } },
        data: { revokedAt: now },
      });
      if (revoked.count !== 1) throw new UnauthorizedException('Refresh session has already been used.');
      await tx.refreshSession.create({
        data: {
          userId: session.user.id,
          tokenHash: this.refreshTokenHash(nextRefreshToken),
          expiresAt: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000),
        },
      });
    });
    return {
      ok: true,
      user: { id: session.user.id, email: session.user.email },
      businesses: session.user.memberships.map((membership) => ({
        ...membership.business, role: membership.role,
      })),
      accessToken: this.issueToken(session.user),
      refreshToken: nextRefreshToken,
      tokenType: 'Bearer',
      expiresIn: TOKEN_TTL_SECONDS,
      refreshExpiresIn: 30 * 24 * 60 * 60,
    };
  }

  async logout(refreshToken: string) {
    const token = refreshToken.trim();
    if (token.length >= 32 && token.length <= 256) {
      await this.prisma.refreshSession.updateMany({
        where: { tokenHash: this.refreshTokenHash(token), revokedAt: null },
        data: { revokedAt: new Date() },
      });
    }
    return { ok: true };
  }
}
