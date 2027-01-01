import { Body, Controller, Post, Req, UseGuards } from '@nestjs/common';
import { Throttle } from '@nestjs/throttler';
import { AuthService } from './auth.service';
import { LoginDto, MfaChallengeDto, MfaCodeDto, RefreshTokenDto, RegisterDto, RequestEmailOtpDto, VerifyEmailOtpDto } from './auth.dto';
import { JwtUserGuard, UserRequest } from './jwt-user.guard';

@Controller('auth')
export class AuthController {
  constructor(private readonly auth: AuthService) {}

  @Post('register')
  @Throttle({ default: { limit: 3, ttl: 60_000 } })
  register(@Body() dto: RegisterDto) {
    return this.auth.register(dto);
  }

  @Post('verify-email')
  @Throttle({ default: { limit: 5, ttl: 60_000 } })
  verifyEmail(@Body() dto: VerifyEmailOtpDto) {
    return this.auth.verifyEmail(dto);
  }

  @Post('resend-verification')
  @Throttle({ default: { limit: 2, ttl: 60_000 } })
  resendVerification(@Body() dto: RequestEmailOtpDto) {
    return this.auth.resendEmailOtp(dto.email);
  }

  @Post('login')
  @Throttle({ default: { limit: 5, ttl: 60_000 } })
  login(@Body() dto: LoginDto) {
    return this.auth.login(dto);
  }

  @Post('refresh')
  @Throttle({ default: { limit: 10, ttl: 60_000 } })
  refresh(@Body() dto: RefreshTokenDto) {
    return this.auth.refreshSession(dto.refreshToken);
  }

  @Post('logout')
  @Throttle({ default: { limit: 10, ttl: 60_000 } })
  logout(@Body() dto: RefreshTokenDto) {
    return this.auth.logout(dto.refreshToken);
  }

  @Post('verify-mfa')
  @Throttle({ default: { limit: 5, ttl: 60_000 } })
  verifyMfa(@Body() dto: MfaChallengeDto) {
    return this.auth.verifyMfaChallenge(dto.mfaToken, dto.code);
  }

  @Post('mfa/setup')
  @Throttle({ default: { limit: 2, ttl: 60_000 } })
  @UseGuards(JwtUserGuard)
  setupMfa(@Req() request: UserRequest) {
    return this.auth.setupMfa(request.user!.id);
  }

  @Post('mfa/confirm')
  @Throttle({ default: { limit: 5, ttl: 60_000 } })
  @UseGuards(JwtUserGuard)
  confirmMfa(@Req() request: UserRequest, @Body() dto: MfaCodeDto) {
    return this.auth.confirmMfa(request.user!.id, dto.code);
  }

  @Post('mfa/disable')
  @Throttle({ default: { limit: 5, ttl: 60_000 } })
  @UseGuards(JwtUserGuard)
  disableMfa(@Req() request: UserRequest, @Body() dto: MfaCodeDto) {
    return this.auth.disableMfa(request.user!.id, dto.code);
  }
}
