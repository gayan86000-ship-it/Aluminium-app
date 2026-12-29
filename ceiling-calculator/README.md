# Ceiling Calculator SaaS

An independent, mobile-first ceiling estimation and quotation product housed in this repository as an isolated project.

## Repository boundary
- Existing Android application remains in the repository root and `app/`.
- This product lives only under `ceiling-calculator/`.
- Do not change the Android app's Gradle configuration, Room database, existing business records, or production behavior as part of this project.
- Future integration with Alawala Aluminium must use a versioned API and explicit user-authorized data exchange. Do not directly share or migrate the Android app's local database.

## Planned product
- Free, Pro and Business plans (pricing configurable by the platform administrator).
- Ceiling calculators, material estimates and editable price lists.
- Customer/project records and branded quotations.
- PDF export and shareable quotation links.
- Subscription, payment status and platform administration.
- Tenant/business data isolation from the beginning.

## Development
Vite + React + TypeScript web app, designed to become a Progressive Web App (PWA).

```bash
npm install
npm run dev
npm run build
```

## Calculation accuracy
This first screen is a project foundation only. Do not use estimates for paid customer quotations until material rules, stock lengths, spacing, wastage and installation practices have been verified against the reference calculator and local trade practice.

## Future integration
A separately deployed, versioned API (for example `/api/v1`) will support authenticated, business-scoped requests from the Alawala Aluminium Android app. Use immutable IDs, never editable business names, as identifiers.
