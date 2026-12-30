# BizFlow ERP — Document Appearance Customization

Status: requested; implementation not yet complete.
GitHub issue: https://github.com/gayan86000-ship-it/Aluminium-app/issues/4

## Goal

Let every BizFlow ERP user control the appearance of exported invoices, quotations, and reports, with settings isolated per business.

## Settings model

Store document appearance as business-scoped preferences (keyed by the active business ID). Do not add columns to existing business, invoice, quotation, or report tables merely for presentation preferences. Existing Room records and the Alawala Aluminium business ID 1 must remain untouched.

Each document family has independent settings:
- Invoice design
- Quotation design
- Report design

Each family should support:
- Professional preset/template selection
- Accent/header color and table-header color
- Page/background and section styling
- Readable font scale and spacing/density choices
- Live preview
- Independent reset to defaults

## Rendering

The selected design must be applied consistently to PDF and JPG generation for the matching document family. CSV exports remain semantic data exports and do not receive visual styling.

Keep readable contrast and print-safe colors. Avoid user choices that make text unreadable. Design selection is business-specific; never read or apply another business's preferences.

## UX

Expose a clear “Document Design” area in Settings with three tabs/sections: Invoice, Quotation, Reports. Show presets and color controls, a preview, Save, and Reset. Labels must be localized in the app's three supported languages: English, Sinhala, Tamil.

## Verification

- Independent settings for all three document families.
- Business A settings do not affect Business B.
- PDF/JPG outputs match the selected preview.
- Existing business/customer/document data remains unchanged.
- Defaults restore the current standard design.
- Unit tests cover preference isolation, defaults, and color validation.
- Android validation and APK workflows pass on feature/multi-business-system.

## Safety

Work only on feature/multi-business-system. Do not modify main/Production, merge, deploy, or publish a release without separate explicit authorization.
