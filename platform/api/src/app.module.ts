import { Module } from '@nestjs/common';
import { APP_GUARD } from '@nestjs/core';
import { ThrottlerGuard, ThrottlerModule } from '@nestjs/throttler';
import { HealthController } from './health.controller';
import { AuthController } from './auth.controller';
import { AuthService } from './auth.service';
import { BusinessesController } from './businesses.controller';
import { PrismaService } from './prisma.service';
import { TenantGuard } from './tenant.guard';
import { JwtUserGuard } from './jwt-user.guard';

@Module({
  imports: [ThrottlerModule.forRoot([{ ttl: 60_000, limit: 120 }])],
  controllers: [HealthController, AuthController, BusinessesController],
  providers: [
    PrismaService,
    AuthService,
    TenantGuard,
    JwtUserGuard,
    { provide: APP_GUARD, useClass: ThrottlerGuard },
  ],
})
export class AppModule {}
