import { Controller, Get, Req, UseGuards } from '@nestjs/common';
import { PrismaService } from './prisma.service';
import { AuthenticatedRequest, TenantGuard } from './tenant.guard';

@Controller('business')
@UseGuards(TenantGuard)
export class BusinessesController {
  constructor(private readonly prisma: PrismaService) {}

  @Get('profile')
  async profile(@Req() request: AuthenticatedRequest) {
    const business = await this.prisma.business.findUnique({
      where: { id: request.businessId! },
      select: { id: true, name: true, currency: true, locale: true, createdAt: true },
    });
    return { ok: true, business };
  }
}
