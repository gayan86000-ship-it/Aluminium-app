# BizFlow Tracker MCP — Staging Setup

## Current status
Source code is committed on `feature/multi-business-system`. It is not deployed or connected. Do not point Production at this Worker.

## Components
- API Worker source: `cloudflare/staging-worker.js`
- MCP Worker source: `cloudflare/mcp-worker.js`
- D1 migrations: `0005_shared_development_tracker.sql` and `0006_tracker_mcp_tokens.sql`
- MCP endpoint path: `/mcp`
- D1 binding name on both Workers: `DB` (the same isolated staging D1 database)

## Staging rollout order
1. Confirm the intended Cloudflare account and locate the isolated BizFlow staging D1 database. Never guess a database from its display name.
2. Confirm migration 0004 (owner email verification) has been applied to that staging database. Then apply 0005 and 0006 in order.
3. Deploy the updated `staging-worker.js` as the staging API Worker, binding the isolated D1 database as `DB`. Configure existing email secrets only in Cloudflare's secret manager.
4. Deploy `mcp-worker.js` as a separate Worker, binding the exact same staging D1 database as `DB`. Enable a public HTTPS `/mcp` endpoint.
5. In the BizFlow app, sign in to one of the two verified owner accounts and call `POST /owner/tracker/mcp-token` with that account's existing secure session. The token is returned once; never log it or put it in source control. The matching `DELETE` endpoint revokes active MCP tokens for that owner.
6. In ChatGPT web, if the account/workspace exposes custom MCP connections, add a custom MCP server using the HTTPS endpoint ending in `/mcp`, configure Bearer authentication with the one-time token, inspect the discovered tool list, and test read/write actions. Rotate/revoke the token immediately if exposed.
7. Test both directions against the same seeded task IDs and inspect audit events. Do not mark a task complete based on MCP-submitted claims.

## Security model
- Only the two verified BizFlow owner email accounts can mint or revoke tracker tokens.
- MCP tokens are random, stored only as SHA-256 hashes, and can be revoked.
- MCP tools can list/read/start/add notes/change non-completed status/submit verification metadata.
- MCP cannot set `completed`. The current verification endpoint deliberately treats MCP-submitted CI metadata as untrusted.
- The Android APK must never contain the MCP token, GitHub token, Cloudflare API token, or OpenAI key.
- The app's existing cloud session token is not the MCP token and must not be pasted into ChatGPT.
- CORS is not an authentication boundary. Bearer-token authentication and HTTPS are required.

## ChatGPT account eligibility
OpenAI's current Help Center says custom MCP server connections are available on ChatGPT Business and Enterprise/Edu workspaces and are configured on ChatGPT web, not mobile. A Free-plan account may therefore be unable to add this custom server even after it is deployed. Check the Plugins page in the actual account before planning a live connection. Do not assume a plan upgrade or workspace permission.

## Still required before live use
- Android Tracker screen with secure one-time token display/copy/revoke and task list/updates.
- Signed GitHub Actions webhook validation and independent CI evidence ingestion.
- MCP protocol integration tests, owner-access tests, token-revocation tests, and full round-trip tests.
- Staging D1 migration and staging-only deployment after credentials/account are verified.
- User-initiated custom MCP connection from ChatGPT web, if supported by the account.
