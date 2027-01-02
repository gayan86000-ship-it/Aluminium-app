# BizFlow Tracker MCP — Staging Setup

## Current status
Source code is committed on `feature/multi-business-system`. The additive migrations 0004-0006 have been applied to the isolated `bizflow-erp-staging` D1 database. The updated staging API Worker and separate MCP Worker are deployed; Production is untouched.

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
4. **Done:** deployed `mcp-worker.js` as `bizflow-tracker-mcp`, bound to the same staging D1 database. Its HTTPS endpoint is `https://bizflow-tracker-mcp.gayan86000.workers.dev/mcp`.
5. **Pending:** register a BizFlow cloud account using the BizFlow Owner Admin email, complete email OTP after the Resend sender is configured, then use the app to call `POST /owner/tracker/mcp-token`. The token is returned once; never log it or put it in source control. The matching `DELETE` endpoint revokes active MCP tokens for that owner.
6. **Blocked by ChatGPT plan eligibility:** OpenAI currently documents custom MCP connections for Business and Enterprise/Edu workspaces; the connected ChatGPT account is currently Free. Once an eligible account/workspace is available, add a custom MCP server in ChatGPT web using the HTTPS endpoint above and configure Bearer authentication with the one-time token.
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
- Configure `RESEND_API_KEY` and `BIZFLOW_EMAIL_FROM` in the Cloudflare staging API Worker; no email provider secret is currently configured, so owner OTP requests will return HTTP 503.
- Signed GitHub Actions webhook validation and independent CI evidence ingestion.
- MCP protocol integration tests, owner-access tests, token-revocation tests, and full round-trip tests.
- Staging D1 migrations 0004-0006 and both Worker deployments are complete. Owner account/OTP setup and the app-to-tracker UI remain pending.
- User-initiated custom MCP connection from ChatGPT web, if supported by the account.
