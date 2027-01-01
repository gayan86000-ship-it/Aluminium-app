# BizFlow modern platform foundation

This directory introduces the agreed TypeScript platform alongside the existing Kotlin/Jetpack Compose Android application. It is an additive migration foundation; it does not replace the current Android client or change any deployed service.

## Components

- `web/`: Next.js + React + TypeScript business workspace shell.
- `api/`: NestJS + TypeScript API with versioned health endpoint and strict request validation.
- `api/prisma/schema.prisma`: PostgreSQL tenant, user and membership foundation. Business-owned data must always be queried through an authenticated membership/tenant context.
- `docker-compose.yml`: local PostgreSQL and Redis services with persistent volumes and health checks.

## Local development

1. Start data services: `docker compose -f platform/docker-compose.yml up -d`.
2. API: `cd platform/api && npm install && npm run build && npm run start:dev`.
3. Web: `cd platform/web && npm install && npm run build && npm run dev`.

API health: `GET http://localhost:3001/api/v1/health`.

## Security and migration rules

- Never commit real secrets. Use environment variables and a secret manager.
- Production database credentials and endpoints must not be used for local development.
- Enforce tenant scoping in every business-data repository and service; the initial schema is only the identity/membership foundation, not authorization by itself.
- Passwords must be hashed with a modern adaptive password hash; never store plaintext credentials.
- Add authentication, authorization guards, audit events, migrations and integration tests before connecting production data.
- Migrate incrementally with backups and verified rollback plans. No production deployment or data migration is performed by this foundation commit.
