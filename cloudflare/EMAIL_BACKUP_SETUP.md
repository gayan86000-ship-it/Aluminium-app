# BizFlow ERP email verification and cloud backups

The staging Worker supports email verification and email delivery of a saved cloud backup.

## Required secrets and sender

Configure outbound email on the **BizFlow staging Worker only**. The Worker supports Resend and the native Cloudflare Email Service binding. It uses Resend when `RESEND_API_KEY` is configured; otherwise it can use the `EMAIL` binding.

Resend option (recommended for account-specific recipients):
- Set `RESEND_API_KEY` to the Resend API key.
- Verify the sending domain in Resend and use a sender address from that domain for `BIZFLOW_EMAIL_FROM`.

Cloudflare Email Service option:
- Onboard the sending domain in Cloudflare Email Service and complete its SPF/DKIM DNS verification.
- Add a Worker `send_email` binding named `EMAIL`.
- Set `BIZFLOW_EMAIL_FROM` to a sender address on that onboarded domain.
- Check the account's recipient eligibility before relying on this option. The current Cloudflare account reports `recipient_mode=verified_only`, so app-verified recipients may still need to be verified as Cloudflare destination addresses.

Never commit API keys to this repository.

## Database migration

Apply `migrations/0007_email_backup_tracking.sql` to the staging D1 database before deploying this Worker version. It adds the last-successful-email-backup timestamp used by the manual resend cooldown.

## Manual email backup

1. The user connects their BizFlow cloud account.
2. The user verifies their account email address.
3. The user presses **Sync Now** so the latest phone data is saved to the cloud.
4. The user presses **Email Saved Cloud Copy**.
5. The Worker extracts the app's restorable `androidAppBackup` JSON payload from the cloud wrapper and emails that JSON file as an attachment to the verified account address. The attachment can be selected directly in the app's Backup & Restore screen.

Manual email backup requests are limited to one successful send per account every 15 minutes. The endpoint does not email arbitrary recipient addresses.

## Daily automatic email backup

The Worker has a `scheduled` handler. Configure the Cloudflare Worker Cron Trigger to:

```text
30 18 * * *
```

This runs daily at 18:30 UTC (00:00 Sri Lanka time). It emails each account that has a verified email address and a saved cloud backup. Failed sends are isolated per account so one failed recipient does not stop the remaining accounts.

## Deployment and verification checklist

- Apply migration 0007 to the staging D1 database.
- Configure `RESEND_API_KEY` plus `BIZFLOW_EMAIL_FROM` (recommended), or configure the native `EMAIL` binding plus `BIZFLOW_EMAIL_FROM` after confirming recipient eligibility.
- Configure the Cron Trigger above.
- Deploy only the staging Worker after reviewing the target Worker and D1 bindings.
- Verify one test account receives a verification code.
- Verify manual backup attachment can be opened and restored.
- Verify the Cron Trigger sends one backup to a test account.
- Check Worker logs for delivery errors without logging backup contents or verification codes.

This repository change does not deploy the Worker or configure account secrets, sender-domain verification, D1 migrations, or Cron Triggers. Those are Cloudflare account operations and must be completed in the staging environment before real email delivery is enabled.
