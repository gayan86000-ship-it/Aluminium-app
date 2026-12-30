# BizFlow Dual Tracker — App + ChatGPT Integration

## Goal
Provide one owner-only development tracker in the Android app and a matching ChatGPT workflow. Both views must refer to the same task IDs and authoritative status records.

## Non-negotiable boundaries
- Work only on `feature/multi-business-system`.
- Never merge to `main`, deploy, or publish a release without separate explicit approval.
- Preserve Alawala Aluminium business ID 1, the Room database, and all existing customer/business data.
- Tracker visibility and mutations are restricted to the two verified owner emails already enforced by the Worker:
  - `gayan86000@gmail.com`
  - `gayan75000@gmail.com`
- Never ship GitHub tokens, Cloudflare API tokens, OpenAI API keys, or other service secrets inside the APK.
- Do not mark a feature complete merely because a task was clicked, a commit exists, or a build passed. Completion requires relevant tests and integration evidence.

## Target architecture

### Shared source of truth
Use the isolated BizFlow staging Cloudflare Worker + D1 database as the task/status API. The Android app and a ChatGPT-connected MCP/Action endpoint read and update the same task records. The current Worker has no tracker endpoints and the D1 tracker migration has not yet been applied; this is planned work, not a live integration.

### Android app
- Add an Owner-only Development Tracker screen.
- Display task groups, search/filter, progress summary, and charts for Completed / In Progress / Pending / Blocked.
- Each task row shows title, details, status, last update, and verification evidence.
- Actions: Start, Open in ChatGPT, Retry, View GitHub run, and Manual Update.
- Opening in ChatGPT should pass a task-specific prompt/deep link; do not claim the Android app can silently control an existing ChatGPT conversation.
- Refresh on screen open and provide manual refresh.
- Manual status changes require a note and are audit logged.
- Never expose tracker data to ordinary customer accounts.

### ChatGPT
- Provide a narrowly scoped authenticated MCP/Action integration that can list tasks, read task detail, set In Progress, append implementation notes, and request verification.
- ChatGPT should use the same task IDs and update the shared task record after code work.
- A task may become Completed only after the verification policy passes.
- The ChatGPT integration must be explicitly connected/authorized by the owner. A normal Android app cannot directly write into an existing ChatGPT conversation or invoke ChatGPT's private UI.

### GitHub verification sync
- GitHub Actions should publish run status for the feature branch.
- The backend should ingest signed webhook events or securely poll GitHub from a server-side secret.
- The APK must never contain GitHub credentials.
- Store commit SHA, workflow/run ID, conclusion, and verification timestamp as evidence.
- Failed/cancelled/no-run statuses must not be treated as success.

## Suggested task state machine
- `pending`
- `in_progress`
- `blocked`
- `verification`
- `completed`

Manual updates are allowed for owner admins but must retain actor, timestamp, previous state, new state, and note. Manual override cannot erase failed CI evidence.

## API contract to implement on staging
- `GET /owner/tracker/tasks` — list tasks and current status.
- `GET /owner/tracker/tasks/{taskId}` — task detail and audit history.
- `POST /owner/tracker/tasks/{taskId}/start` — start a task.
- `POST /owner/tracker/tasks/{taskId}/notes` — append a note.
- `POST /owner/tracker/tasks/{taskId}/status` — owner manual status update with mandatory note.
- `POST /owner/tracker/tasks/{taskId}/verification` — attach CI/test evidence.
- `GET /owner/tracker/summary` — chart totals and progress.
All routes require an authenticated session and verified allowlisted owner email. Never trust owner IDs or status claims supplied by the client.

## ChatGPT bridge
- Implement as a separately hosted MCP server or supported ChatGPT Action with owner authentication.
- Scope tools to the tracker API only; do not expose arbitrary Worker administration or secrets.
- Provide tools equivalent to list_tasks, get_task, start_task, add_task_note, and submit_verification.
- Connection/authorization is a separate owner action. Do not pretend this integration is active until the connector is deployed and connected.

## Rollout sequence
1. Add additive D1 migration for tracker tasks and audit events on isolated staging only.
2. Implement owner-verified Worker endpoints and tests.
3. Seed the task catalogue from `BIZFLOW_COMPLETION_TRACKER.md` using stable task IDs.
4. Implement Android tracker UI, charts, manual updates, and ChatGPT deep-link handoff.
5. Implement and deploy the narrowly scoped ChatGPT MCP/Action bridge.
6. Add GitHub Actions status ingestion and verify the full round trip.
7. Run tenant-isolation, owner-access, audit, Android build, and end-to-end tests.
8. Request separate approval before any staging Worker deployment; Production remains untouched absent separate explicit approval.

## Current truthful status
- Existing Markdown checklist: available in this repository.
- Shared task D1 schema, stable task catalogue, owner-only Worker API, hashed/revocable MCP token storage, and a separate MCP server source file are committed to the feature branch.
- Tracker schema migrations 0004-0006 are applied to isolated staging D1; the staging API and MCP Workers are deployed. No owner token has been minted and no ChatGPT connection is active.
- Android in-app Tracker UI and ChatGPT deep-link handoff are not implemented yet.
- GitHub Actions evidence ingestion is not implemented. MCP-submitted verification metadata is explicitly untrusted and does not mark tasks completed.
- ChatGPT custom MCP connection availability is account/workspace dependent. Current OpenAI Help Center states custom MCP connections are available on ChatGPT Business and Enterprise/Edu, and connection setup is web-only; this user's current Free plan may not be eligible. Do not promise a direct connection until the Plugins page confirms availability.
- No staging migration or Worker deployment has been performed for this tracker.
