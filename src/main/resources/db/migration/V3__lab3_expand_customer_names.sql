SET LOCAL lock_timeout = '2s';

CREATE FUNCTION split_customer_name(input_name text) RETURNS text[]
LANGUAGE sql IMMUTABLE STRICT AS $$
    SELECT CASE
        WHEN position(' ' IN input_name) BETWEEN 2 AND length(input_name) - 1
        THEN ARRAY[split_part(input_name, ' ', 1), substr(input_name, position(' ' IN input_name) + 1)]
        ELSE ARRAY[input_name, '']
    END;
$$;

ALTER TABLE customers
    ADD COLUMN first_name VARCHAR(255),
    ADD COLUMN last_name VARCHAR(255),
    ADD CONSTRAINT customers_first_name_present CHECK (first_name IS NOT NULL) NOT VALID,
    ADD CONSTRAINT customers_last_name_present CHECK (last_name IS NOT NULL) NOT VALID;

CREATE FUNCTION sync_customer_names() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    parts text[] := split_customer_name(NEW.full_name);
BEGIN
    NEW.first_name := parts[1];
    NEW.last_name := parts[2];
    RETURN NEW;
END;
$$;

CREATE TRIGGER customers_sync_names
    BEFORE INSERT OR UPDATE ON customers
    FOR EACH ROW EXECUTE FUNCTION sync_customer_names();

CREATE FUNCTION find_or_create_customer(input_name text, input_address text, input_phone text)
RETURNS bigint LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO customers (full_name, address, phone)
    VALUES (input_name, input_address, input_phone)
    ON CONFLICT ON CONSTRAINT customers_contact_key DO NOTHING;

    RETURN (
        SELECT id FROM customers
        WHERE full_name = input_name
            AND address IS NOT DISTINCT FROM input_address
            AND phone IS NOT DISTINCT FROM input_phone
    );
END;
$$;
