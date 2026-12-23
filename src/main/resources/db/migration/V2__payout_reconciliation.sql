-- =====================================================================
-- JomeTech: payout reconciliation migration (PostgreSQL)
--
-- Safe to run on a FRESH or an EXISTING database, and safe to run twice:
--   * every statement is idempotent (IF EXISTS / IF NOT EXISTS / guarded blocks)
--   * on a fresh database it does nothing; Hibernate then creates the tables
--
-- Use it either:
--   A) manually once:   psql -U <user> -d jometech_db -f V2__payout_reconciliation.sql
--   B) via Flyway:      save as src/main/resources/db/migration/V2__payout_reconciliation.sql
-- =====================================================================

-- 1) Allow the new enum values (PROCESSING, FAILED, ...).
--    Hibernate creates CHECK constraints on enum columns and 'ddl-auto=update'
--    never changes them, so storing a new value fails until they are dropped.
DO $$
DECLARE r RECORD;
BEGIN
  FOR r IN
    SELECT c.conrelid::regclass AS tbl, c.conname
    FROM pg_constraint c
    WHERE c.contype = 'c'
      AND c.conrelid::regclass::text IN (
            'payroll_items', 'payroll_batches', 'purchase_requisition',
            'order_payment_milestone', 'direct_job_expenses',
            'build_orders', 'repair_requests', 'ready_made_bodies')
      AND pg_get_constraintdef(c.oid) ~* '(status|method)'
  LOOP
    EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', r.tbl, r.conname);
  END LOOP;
END $$;

-- 2) New payout-tracking columns
ALTER TABLE IF EXISTS payroll_items
    ADD COLUMN IF NOT EXISTS attempt_count integer DEFAULT 0,
    ADD COLUMN IF NOT EXISTS failure_reason varchar(500),
    ADD COLUMN IF NOT EXISTS processing_started_at timestamptz;

ALTER TABLE IF EXISTS purchase_requisition
    ADD COLUMN IF NOT EXISTS attempt_count integer DEFAULT 0,
    ADD COLUMN IF NOT EXISTS failure_reason varchar(500),
    ADD COLUMN IF NOT EXISTS attempted_references varchar(500);

ALTER TABLE IF EXISTS order_payment_milestone
    ADD COLUMN IF NOT EXISTS processing_started_at timestamptz;

-- 3) Expense approval status. Old rows that already had an approver stay APPROVED,
--    the rest become PENDING so a Super Admin can review them.
DO $$
BEGIN
  IF to_regclass('direct_job_expenses') IS NOT NULL THEN
    ALTER TABLE direct_job_expenses ADD COLUMN IF NOT EXISTS approved_by_super_admin_id uuid;
    ALTER TABLE direct_job_expenses ADD COLUMN IF NOT EXISTS status varchar(255);
    UPDATE direct_job_expenses
       SET status = CASE WHEN approved_by_super_admin_id IS NOT NULL
                         THEN 'APPROVED' ELSE 'PENDING_SUPER_ADMIN_APPROVAL' END
     WHERE status IS NULL;
    ALTER TABLE direct_job_expenses ALTER COLUMN status SET NOT NULL;
  END IF;
END $$;

-- 4) Optimistic-lock version on inventory
DO $$
BEGIN
  IF to_regclass('inventory_item') IS NOT NULL THEN
    ALTER TABLE inventory_item ADD COLUMN IF NOT EXISTS version bigint;
    UPDATE inventory_item SET version = 0 WHERE version IS NULL;
  END IF;
END $$;
