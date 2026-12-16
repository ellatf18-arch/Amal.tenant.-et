-- AMAL 2027 — PostgreSQL 16+ Additive Consistency Migration 011
-- Each business has at most one primary (branch_id IS NULL) menu QR record.
-- Fail closed if historical duplicates exist; never delete or merge QR records automatically.

DO $$
BEGIN
  IF EXISTS (
    SELECT business_id
    FROM public.qr_records
    WHERE branch_id IS NULL
    GROUP BY business_id
    HAVING count(*) > 1
  ) THEN
    RAISE EXCEPTION
      'Duplicate primary QR records exist; review and resolve them before applying migration 011';
  END IF;
END
$$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_qr_records_one_primary_per_business
  ON public.qr_records (business_id)
  WHERE branch_id IS NULL;
