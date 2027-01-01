# BizFlow modern platform foundation

This directory adds the agreed TypeScript platform alongside the existing Kotlin/Jetpack Compose Android application. It is an incremental migration; it does not replace the current Android client or modify the existing Cloudflare production service.

## Components

- `web/`: Next.js + React + TypeScript business workspace shell.
- `api/`: NestJS + TypeScript API, versioned routes, validation, rate limiting, authentication and tenant membership checks.
- `api/prisma/`: PostgreSQL schema and versioned SQL migrations for users, businesses, memberships, email verification OTP and MFA.
- `docker-compose.yml`: local PostgreSQL and Redis services with persistent volumes and health checks.
- Android `BizFlowPlatformAuthClient.kt`: typed HTTP client for the next-generation email/OTP/TOTP API. It remains separate from the existing Cloudflare account gateway until a verified staging API URL and end-to-end sign-in migration are available.

## Local development

1. Start data services: `docker compose -f platform/docker-compose.yml up -d`.
2. Copy `.env.example` to `.env` and set unique secrets. Do not commit `.env`.
3. Configure `DATABASE_URL`, `JWT_SECRET` (at least 32 characters), `MFA_ENCRYPTION_KEY` (32 random bytes encoded as 64 hex characters or base64), `RESEND_API_KEY`, and `BIZFLOW_EMAIL_FROM` (a sender verified with Resend).
4. API: `cd platform/api && npm install && npm run db:validate && npm run db:migrate && npm run build && npm run start:dev`.
5. Web: `cd platform/web && npm install && npm run build && npm run dev`.

API health: `GET http://localhost:3001/api/v1/health`.

## Authentication API

- `POST /api/v1/auth/register`: create an account and empty business; sends a six-digit email OTP.
- `POST /api/v1/auth/verify-email`: verify the OTP before an access token is issued.
- `POST /api/v1/auth/resend-verification`: request another OTP (delivery is rate-limited).
- `POST /api/v1/auth/login`: verifies password and email; returns an access token or an MFA challenge.
- `POST /api/v1/auth/verify-mfa`: finish sign-in with a six-digit authenticator code.
- `POST /api/v1/auth/refresh` rotates a one-use 30-day refresh token; `POST /api/v1/auth/logout` revokes the supplied refresh session. The Android client stores refresh tokens using Android Keystore AES-GCM.
- Authenticated `POST /api/v1/auth/mfa/setup`, `mfa/confirm`, and `mfa/disable`: enroll, verify and disable TOTP MFA.
- Authenticated `GET /api/v1/business/profile` requires both a bearer access token and an `x-business-id` for a business the user belongs to.

Passwords are hashed using Node.js scrypt with a per-password random salt. Email OTP values are HMAC-hashed in PostgreSQL, expire after ten minutes, and are limited to five verification attempts. TOTP secrets are encrypted at rest using AES-256-GCM. Access tokens use HS256 and expire after fifteen minutes. Refresh tokens are opaque, HMAC-hashed in PostgreSQL, rotated on use, and revocable on logout. Authentication endpoints have per-route throttling. Helmet security headers are enabled.

## Validation

The GitHub Actions platform workflow validates Prisma schema and TypeScript, builds API and Web, applies migrations to a disposable PostgreSQL service, runs JWT/TOTP cryptographic tests, and checks that tenant membership lookup does not cross business boundaries. The Android build workflow also runs Kotlin compilation and unit tests on the next-generation branch.

## Security and migration rules

- Never commit real secrets. Use environment variables and a secret manager.
- Production database credentials and endpoints must not be used for local development.
- Every business-data route must enforce authenticated membership and tenant scoping; the current profile route is a minimal example, not a complete ERP data API.
- The Android API client is not switched on in the existing login screen yet. Do not point it at the legacy Cloudflare endpoint; the NestJS API needs a separately deployed and verified staging URL first.
- Live Resend delivery, production secret provisioning, Android sign-in end-to-end, backup/restore, and production deployment remain pending until tested in a controlled staging environment.
- Migrate incrementally with backups and verified rollback plans. No production deployment or data migration is performed by this foundation.
