import { Module } from '@nestjs/common';
import { HealthController } from './health.controller';
import { AuthController } from './auth.controller';
import { AuthService } from './auth.service';
import { BusinessesController } from './businesses.controller';
import { PrismaService } from './prisma.service';
import { TenantGuard } from './tenant.guard';

@Module({
  controllers: [HealthController, AuthController, BusinessesController],
  providers: [PrismaService, AuthService, TenantGuard],
})
export class AppModule {}
