-- Mali car's 14h overage charge gets its own ledger entry type.
ALTER TABLE ledger_entries DROP CONSTRAINT chk_ledger_type;
ALTER TABLE ledger_entries ADD CONSTRAINT chk_ledger_type CHECK (entry_type IN ('PAYMENT', 'REVERSAL', 'WAIVER', 'PENALTY', 'FEE', 'OVERAGE'));
