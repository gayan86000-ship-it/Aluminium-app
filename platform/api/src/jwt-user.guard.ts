import { CanActivate, ExecutionContext, Injectable, UnauthorizedException } from '@nestjs/common';
import { AuthService } from './auth.service';

export type UserRequest = {
  headers: Record<string, string | string[] | undefined>;
  user?: { id: string; email: string };
};

@Injectable()
export class JwtUserGuard implements CanActivate {
  constructor(private readonly auth: AuthService) {}

  canActivate(context: ExecutionContext): boolean {
    const request = context.switchToHttp().getRequest<UserRequest>();
    const headerValue = request.headers.authorization;
    const header = Array.isArray(headerValue) ? headerValue[0] : headerValue;
    if (!header?.startsWith('Bearer ')) throw new UnauthorizedException('Bearer access token required.');
    const claims = this.auth.verifyToken(header.slice(7));
    if (claims.purpose) throw new UnauthorizedException('An access token is required.');
    request.user = { id: claims.sub, email: claims.email };
    return true;
  }
}
