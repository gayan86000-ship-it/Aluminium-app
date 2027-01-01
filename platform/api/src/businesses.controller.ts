import {
  Body, Controller, ForbiddenException, Get, Post, Req, UseGuards,
} from '@nestjs/common';
import { IsIn, IsString, MaxLength, MinLength } from 'class-validator';
import { PrismaService } from './prisma.service';
import { AuthenticatedRequest, TenantGuard } from './tenant.guard';

class CreateBusinessDto {
  @IsString()
  @MinLength(2)
  @MaxLength(120)
  name!: string;

  @IsIn(['LKR', 'USD', 'INR'])
  currency!: string;

  @IsIn(['si', 'en', 'ta'])
  locale!: string;
}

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

  @Post()
  async create(@Req() request: AuthenticatedRequest, @Body() dto: CreateBusinessDto) {
    const membership = await this.prisma.membership.findUnique({
      where: { businessId_userId: { businessId: request.businessId!, userId: request.user!.id } },
      select: { role: true },
    });
    if (!membership || !['OWNER', 'ADMIN'].includes(membership.role)) {
      throw new ForbiddenException('Only a business owner or admin can create another business.');
    }

    const business = await this.prisma.$transaction(async (tx) => {
      const created = await tx.business.create({
        data: {
          name: dto.name.trim(),
          currency: dto.currency,
          locale: dto.locale,
        },
        select: { id: true, name: true, currency: true, locale: true, createdAt: true },
      });
      await tx.membership.create({
        data: { userId: request.user!.id, businessId: created.id, role: 'OWNER' },
      });
      return created;
    });
    return { ok: true, business, role: 'OWNER' };
  }
}
