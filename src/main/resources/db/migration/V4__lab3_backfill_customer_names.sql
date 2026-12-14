-- The trigger also covers rows created or updated by the old application during backfill.
UPDATE customers
SET (first_name, last_name) = ((split_customer_name(full_name))[1], (split_customer_name(full_name))[2])
WHERE first_name IS NULL OR last_name IS NULL;

ALTER TABLE customers VALIDATE CONSTRAINT customers_first_name_present;
ALTER TABLE customers VALIDATE CONSTRAINT customers_last_name_present;
