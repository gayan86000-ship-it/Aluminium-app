import { CanActivate, ExecutionContext, Injectable, UnauthorizedException, ForbiddenException } from '@nestjs/common';
import { AuthService } from './auth.service';
import { PrismaService } from './prisma.service';

export type AuthenticatedRequest = {
  headers: Record<string, string | string[] | undefined>;
  user?: { id: string; email: string };
  businessId?: string;
};

@Injectable()
export class TenantGuard implements CanActivate {
  constructor(private readonly auth: AuthService, private readonly prisma: PrismaService) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const request = context.switchToHttp().getRequest<AuthenticatedRequest>();
    const authorization = request.headers.authorization;
    const header = Array.isArray(authorization) ? authorization[0] : authorization;
    if (!header?.startsWith('Bearer ')) throw new UnauthorizedException('Bearer access token required.');
    const claims = this.auth.verifyToken(header.slice(7));
    if (claims.purpose) throw new UnauthorizedException('An access token is required.');
    const businessHeader = request.headers['x-business-id'];
    const businessId = Array.isArray(businessHeader) ? businessHeader[0] : businessHeader;
    if (!businessId) throw new ForbiddenException('Select a business before accessing business data.');
    const membership = await this.prisma.membership.findUnique({
      where: { businessId_userId: { businessId, userId: claims.sub } },
      select: { id: true, user: { select: { isActive: true } } },
    });
    if (!membership || !membership.user.isActive) throw new ForbiddenException('You do not have access to this business.');
    request.user = { id: claims.sub, email: claims.email };
    request.businessId = businessId;
    return true;
  }
}
