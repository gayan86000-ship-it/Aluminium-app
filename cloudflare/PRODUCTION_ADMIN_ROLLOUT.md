# Production Worker — Owner Admin Access

## Why this file exists

The deployed `alawala-aluminium-api` Worker did not expose the owner-admin endpoints used by the current Android app. Its `app_users` table contains only the original account fields (`id`, `username`, `password_hash`, `created_at`), and the production database currently has one registered cloud account.

This source adds read-only owner-admin endpoints without changing the existing account records or requiring email verification columns.

## Owner authorization

The first account created through the one-time `/setup` flow is the workspace owner. The Worker compares the authenticated session's user ID with the earliest `app_users.rowid`. It does not trust a client-provided role or username.

## Endpoints

- `GET /admin/overview`
- `GET /admin/users`
- `GET /admin/payments`
- `GET /owner/tracker/tasks`
- `GET /owner/tracker/summary`

Payment requests and development tracker records are returned as empty collections because those services are not present in the legacy production database. Premium activation/payment review endpoints are not implemented by this compatibility layer.

## Deployment safety

This file is a prepared source copy for review and CI only. It is **not deployed**. Do not update the production Worker or production database without separate explicit authorization. Before a future deployment, back up the production D1 database and compare this source against the then-current deployed Worker to avoid overwriting unrelated changes.
