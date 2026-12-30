# BizFlow ERP email verification and cloud backups

The staging Worker supports email verification and email delivery of a saved cloud backup.

## Required secrets and sender

Configure these secrets on the **BizFlow staging Worker only**:

- `RESEND_API_KEY`: the Resend API key.
- `BIZFLOW_EMAIL_FROM`: a sender address on a domain verified in Resend, for example `BizFlow ERP <backups@your-verified-domain.example>`. Replace the example with the actual verified sender; do not use an unverified address.

Never commit either value to this repository.

## Database migration

Apply `migrations/0007_email_backup_tracking.sql` to the staging D1 database before deploying this Worker version. It adds the last-successful-email-backup timestamp used by the manual resend cooldown.

## Manual email backup

1. The user connects their BizFlow cloud account.
2. The user verifies their account email address.
3. The user presses **Sync Now** so the latest phone data is saved to the cloud.
4. The user presses **Email Saved Cloud Copy**.
5. The Worker emails the saved JSON backup as an attachment to that verified account address.

Manual email backup requests are limited to one successful send per account every 15 minutes. The endpoint does not email arbitrary recipient addresses.

## Daily automatic email backup

The Worker has a `scheduled` handler. Configure the Cloudflare Worker Cron Trigger to:

```text
30 18 * * *
```

This runs daily at 18:30 UTC (00:00 Sri Lanka time). It emails each account that has a verified email address and a saved cloud backup. Failed sends are isolated per account so one failed recipient does not stop the remaining accounts.

## Deployment and verification checklist

- Apply migration 0007 to the staging D1 database.
- Add the two secrets to the staging Worker.
- Configure the Cron Trigger above.
- Deploy only the staging Worker after reviewing the target Worker and D1 bindings.
- Verify one test account receives a verification code.
- Verify manual backup attachment can be opened and restored.
- Verify the Cron Trigger sends one backup to a test account.
- Check Worker logs for delivery errors without logging backup contents or verification codes.

This repository change does not deploy the Worker or configure account secrets, sender-domain verification, D1 migrations, or Cron Triggers. Those are Cloudflare account operations and must be completed in the staging environment before real email delivery is enabled.
