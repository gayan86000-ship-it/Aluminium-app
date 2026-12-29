# BizFlow — Customer Experience, Accounts, Support and Payments

Status: product requirements and safe implementation plan. This document does not enable public registration, production support routing, or live payments.

## Product experience principle

BizFlow should feel like a simple business assistant, not a complicated ERP. Keep common tasks visible and use progressive disclosure: show the essentials first, place advanced controls behind clearly named sections, and explain premium features without blocking access to existing data.

## Account creation and sign-in

### Customer-facing flow
1. Welcome screen with two primary actions: **Create account** and **Log in**.
2. Create account fields: email, password, chosen username, and display/business name. Keep phone optional initially.
3. Verify email before enabling cloud backup, account recovery, and cross-device sync.
4. Offer **Continue with Google** as a second prominent sign-up/sign-in method.
5. Login accepts either username or email plus password. Returning Google users can use the Google button.
6. Include Forgot password, resend verification, sign out, and account deletion/export entry points.
7. Remember the signed-in session securely; never store a plaintext password.

### Identity model
- A stable server-generated account ID owns the user's businesses and subscription.
- Username is a unique, case-insensitive public login handle; email is verified and unique.
- Google sign-in uses Android Credential Manager and a Google ID token. The Cloudflare Worker must validate issuer, audience, expiry, signature and verified email before linking/creating the account.
- Link Google and email/password credentials only after proving ownership of both. Prevent duplicate accounts and account-takeover by email collision.
- Do not add Firebase Auth unless a deliberate architecture decision is made; the current account/session service is Cloudflare Worker + D1. Avoid two competing identity stores.
- Keep the current staging-only username/password registration isolated. Do not enable Production registration or alter existing Alawala users until a migration and recovery path are tested.

## Friendly onboarding and navigation
- First-run setup asks only for business name and business type; other profile fields can be skipped.
- Provide short optional guided steps: add first customer, create first invoice, add a reminder.
- Dashboard should prioritize today's work: money to collect, recent invoices, reminders due, and quick actions.
- Use plain labels, sensible defaults, search, inline validation and clear empty states. Avoid jargon and long forms.
- Advanced modules remain discoverable under a single Modules area; don't put every ERP function on the first screen.
- Add a Help button in Settings and on important forms.

## Sharing
- One-tap Android share sheet for invoice, quotation, receipt and report files.
- Add a WhatsApp shortcut where WhatsApp is installed; otherwise fall back to the Android share sheet.
- Preview the message and attachment before sending. Never auto-send a customer's financial document.
- Share PDFs/images and optionally a concise text summary. Respect business and tenant boundaries.

## Reminders
- Simple reminder creation: title, due date/time, optional note and related customer/invoice/project.
- Offer presets such as payment follow-up, quotation follow-up, appointment/site visit and task due.
- Local notifications first; handle notification permission gracefully and allow snooze/done.
- Use tenant-scoped records and test time-zone, reboot, duplicate scheduling and overdue behavior before release.
- Cloud reminders/push across devices can follow after account sync is secure.

## Customer support through WhatsApp
- Add **Help & Support** with: WhatsApp support, report a problem, FAQ and app version.
- WhatsApp support number must be an owner-configurable international-format setting; do not hard-code a personal number or infer that the legacy Alawala sales number is the BizFlow support line.
- Prefill a short message with app version and a user-written description. Do not include passwords, access tokens, invoice contents or private customer data.
- The user must review and tap Send in WhatsApp. The app cannot silently message the owner.

## Automatic error diagnostics
- Add a privacy-conscious crash/error reporting layer for crashes and handled failures.
- Capture app version, Android version, device model category, screen/feature code, timestamp, correlation ID and a redacted stack trace.
- Never collect passwords, tokens, payment-card details, full invoice/customer records, or arbitrary clipboard/content.
- Provide a clear privacy notice and an opt-out / consent control where required. Add a manual **Send diagnostic report** action.
- Send diagnostics to a dedicated ingestion endpoint, initially staging only. Rate-limit, redact, restrict admin access, define retention, and show a support reference ID to the customer.
- Do not write diagnostics into the production business-data tables. Do not enable production telemetry until privacy notice, retention and access policy are approved.

## Payments and subscription lifecycle

### Candidate provider: PayHere
- PayHere is a Sri Lankan gateway with card, mobile wallet and internet-banking methods and Android SDK/API options. It supports one-time checkout and recurring billing.
- Current published LITE plan: no monthly fee, 3.30% processing fee, up to LKR 50,000 per payment and LKR 200,000/month; one-time payments only.
- Current published PLUS plan: LKR 3,990/month, 2.99% processing fee, up to LKR 250,000 per payment and LKR 3,000,000/month; recurring billing supported.
- Current published PREMIUM plan: LKR 9,990/month, 2.69% processing fee, up to LKR 1,000,000 per payment and no monthly payment cap; automated charging supported.
- Verify merchant eligibility, latest fees, taxes, settlement, refund/chargeback rules and mobile-app terms directly with PayHere before contracting. These published fees are provider fees, not BizFlow customer subscription prices.
- Alternative WEBXPAY should be evaluated against PayHere for merchant onboarding, recurring billing, fees and support before choosing.

### Initial provider recommendation (subject to merchant approval)
- Prefer PayHere for the first integration because it publishes a clear Sri Lankan LKR fee schedule and documents Android SDK, checkout APIs, recurring billing and server notification callbacks.
- Start with PayHere LITE only for user-initiated one-time monthly/annual payments: no monthly gateway subscription fee, 3.30% processing fee, maximum LKR 50,000 per payment and LKR 200,000 per month. This is a launch option, not a guarantee that the account will be approved.
- Do not promise automatic monthly renewals on LITE. PayHere PLUS is the minimum published tier that supports recurring billing (LKR 3,990/month plus 2.99% processing); evaluate that upgrade only when the business can justify its fixed cost.
- Monitor monthly payment volume and upgrade before reaching the LITE limits. Recheck the provider's live fees and limits before onboarding.
- WEBXPAY remains a comparison option; its published pricing shows an annual Starter fee and recurring/tokenization availability on higher-volume Economy/Business tiers, so confirm eligibility and recurring requirements directly before selecting it.

### Safe launch sequence
1. Keep the 7-day Premium trial free and non-renewing; no card required.
2. After trial, Free remains active; existing data stays viewable and is never deleted.
3. Initially consider a user-initiated one-time monthly/annual payment checkout (only after merchant approval and pricing decision). Do not claim payment is complete based on the app redirect.
4. Verify the provider's signed server notification/webhook, amount, currency, order ID, merchant ID, status and idempotency on the Cloudflare Worker before activating Premium.
5. Store payment/subscription events in a dedicated append-only ledger; make activation/revocation idempotent and auditable.
6. Consider automatic recurring billing only after validating provider requirements and recurring-capable merchant plan. PayHere recurring currently requires PLUS or higher; LITE is one-time only.
7. Never store card numbers or CVV in BizFlow. Let the payment provider handle card entry.
8. Refunds, cancellations, failed renewals, grace periods, invoices/receipts and customer notifications need explicit policies before public billing.

### Approved proposed launch pricing (owner-selected)

The initial customer-facing pricing decision is:
- Free: LKR 0 forever.
- Premium monthly: LKR 1,990 per month.
- Premium annual: LKR 14,900 per year.
- Early-customer offer: first 100 eligible paying customers receive the first 6 monthly billing periods at LKR 1,490 per month. The offer is limited to the first 100 qualifying accounts, applies only to monthly billing, and must be clearly shown before checkout. Do not silently convert an annual plan or change an existing customer's agreed price.
- The 7-day Premium trial remains separate, free and non-renewing. Trial does not require a payment card.
- Prices are customer-facing proposed launch prices; gateway fees/taxes and any legally required tax treatment must be checked before checkout is enabled.
- Show the billing period, amount due now, renewal amount/date, cancellation instructions and refund policy before the user confirms payment.
- No automatic recurring charge until the customer has explicitly opted in and the chosen merchant plan/provider supports it. Until then, use user-initiated payment and verified server-side payment confirmation.

### Still to be decided
- Whether to use PayHere or WEBXPAY.
- Merchant account and live credentials.
- Official BizFlow WhatsApp support number.
- Privacy notice, diagnostics retention and production telemetry consent.
- Google OAuth Android client ID / verified brand configuration.

## Safe delivery order
1. Complete the current branch build and regression checks.
2. Finish staging-only account model: email verification, username uniqueness, password recovery and session lifecycle.
3. Implement and test Google token verification in staging after OAuth client configuration is available.
4. Add WhatsApp share/support, reminder UX and privacy-safe diagnostic capture.
5. Validate staging data isolation, restore, account deletion/export and admin support workflow.
6. Obtain merchant approval and choose provider/pricing; then build signed webhook verification in staging.
7. Production migration/release only after explicit owner approval. Never modify the existing Alawala production Worker or main branch as part of this work.


## Owner-selected launch payment method: manual bank transfer

Decision: use manual bank transfer with owner/admin verification as the initial BizFlow Premium payment method. Do not require a PayHere or other payment-gateway merchant account for the initial launch.

### Customer flow
1. Customer chooses monthly or annual Premium and sees the exact amount, billing period, and any eligible early-customer price before proceeding.
2. App displays bank transfer instructions from owner-configured payment settings. Do not hard-code or assume the Alawala Aluminium operating account is the subscription settlement account.
3. Customer submits a payment reference and proof-of-transfer attachment, plus payer name and payment date. Warn customers not to upload card details, PINs, passwords, or unrelated bank statements.
4. Submission is recorded as pending. A receipt image is evidence only; it is not proof that funds have settled.
5. An authorized BizFlow administrator checks the actual bank credit independently, then approves or rejects the request with an audit record.
6. Only server-side approval activates Premium. Client-side flags or uploaded images must never grant entitlement.
7. Show the customer the request status and send an in-app confirmation when approved or rejected. Provide a clear contact path for questions.

### Admin and security requirements
- Add a dedicated payment_requests table scoped to the BizFlow account, with plan, amount, currency, billing period, payer details, transfer reference, attachment metadata, status, timestamps, reviewer ID and decision note.
- Enforce idempotency and prevent duplicate approval/activation for the same request or transfer reference.
- Admin approval must require an authenticated, role-authorized admin session; never expose an approval endpoint to ordinary customers.
- Store uploaded proof privately with size/type validation and access controls. Avoid public object URLs.
- Keep an append-only audit trail for submission, review, approval, rejection and entitlement changes.
- Never activate Premium based only on client input or uploaded proof. The server must own subscription state.
- Payment instructions (bank name, account holder, account number, branch, support contact) must be editable in owner/admin settings and hidden until configured. Never commit real bank details to source control.
- Add an explicit payment policy: manual verification may take up to the published support window; no automatic renewal; customer must initiate each billing period; refund/cancellation terms are shown before submission.
- Keep the existing Free tier and 7-day non-renewing trial. Existing customer data remains viewable and is never deleted when a subscription expires.
- Keep the flow staging-only until admin identity, private proof storage, privacy notice, refund policy and end-to-end tests are complete. Do not change the existing Alawala Production API or database.

### Implementation order
1. Add staging D1 migration for payment requests and audit events.
2. Add customer submission/status endpoints and private proof-upload handling.
3. Add admin-only pending queue and approve/reject endpoints with server-side subscription activation.
4. Add Android Premium payment instructions, transfer-reference/proof submission, and request-status UI.
5. Add owner-configurable bank instructions; keep fields blank until the owner supplies and confirms the correct settlement account.
6. Test duplicate references, forged approvals, expired sessions, cross-account access, oversized/invalid uploads, approval idempotency and trial/paid entitlement transitions.
7. Only after staging verification, prepare a separate production migration plan for explicit owner approval.
