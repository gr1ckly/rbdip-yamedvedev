SET LOCAL lock_timeout = '2s';
LOCK TABLE customers IN ACCESS EXCLUSIVE MODE;

CREATE OR REPLACE FUNCTION find_or_create_customer(input_name text, input_address text, input_phone text)
RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    parts text[] := split_customer_name(input_name);
BEGIN
    INSERT INTO customers (first_name, last_name, address, phone)
    VALUES (parts[1], parts[2], input_address, input_phone)
    ON CONFLICT (first_name, last_name, address, phone) DO NOTHING;

    RETURN (
        SELECT id FROM customers
        WHERE first_name = parts[1] AND last_name = parts[2]
            AND address IS NOT DISTINCT FROM input_address
            AND phone IS NOT DISTINCT FROM input_phone
    );
END;
$$;

DROP TRIGGER customers_sync_names ON customers;
DROP FUNCTION sync_customer_names();
ALTER TABLE customers
    ALTER COLUMN first_name SET NOT NULL,
    ALTER COLUMN last_name SET NOT NULL,
    DROP COLUMN full_name;
ALTER TABLE customers
    DROP CONSTRAINT customers_first_name_present,
    DROP CONSTRAINT customers_last_name_present;
