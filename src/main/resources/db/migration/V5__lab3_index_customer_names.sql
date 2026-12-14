SET LOCAL lock_timeout = '2s';
SET LOCAL statement_timeout = '2s';

CREATE UNIQUE INDEX IF NOT EXISTS customers_split_contact_idx
    ON customers (first_name, last_name, address, phone) NULLS NOT DISTINCT;

-- An operator may prebuild this index concurrently on a large table.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_index
        WHERE indexrelid = 'customers_split_contact_idx'::regclass
            AND indrelid = 'customers'::regclass
            AND indisvalid AND indisunique AND indnullsnotdistinct
            AND indpred IS NULL AND indnkeyatts = 4
            AND pg_get_indexdef(indexrelid, 1, true) = 'first_name'
            AND pg_get_indexdef(indexrelid, 2, true) = 'last_name'
            AND pg_get_indexdef(indexrelid, 3, true) = 'address'
            AND pg_get_indexdef(indexrelid, 4, true) = 'phone'
    ) THEN
        RAISE EXCEPTION 'Invalid customers_split_contact_idx';
    END IF;
END;
$$;
