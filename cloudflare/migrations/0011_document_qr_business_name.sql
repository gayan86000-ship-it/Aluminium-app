-- Add the public issuer name to existing BizFlow document QR verification records.
ALTER TABLE document_qr_verifications ADD COLUMN business_name TEXT NOT NULL DEFAULT '';
