-- Run as BAZAAR after the application tables have been created.
-- Adds 20 rows per table, plus one shared customer in APP_USERS.
-- Demo accounts are disabled. Invoice file paths are sample metadata.
-- Running the script again skips the existing demo batch.

INSERT ALL
    WHEN row_number_value = 1 THEN
        INTO app_users (id, full_name, email, password_hash, role, provider, enabled, created_at)
        VALUES (customer_id, 'Demo Customer', 'bazaar-demo-customer@example.test',
                'disabled-demo-account', 'CUSTOMER', 'LOCAL', FALSE, seeded_at)
    WHEN 1 = 1 THEN
        INTO app_users (id, full_name, email, password_hash, role, provider, enabled, created_at)
        VALUES (vendor_user_id, 'Demo Vendor ' || row_suffix,
                'bazaar-demo-vendor-' || row_suffix || '@example.test',
                'disabled-demo-account', 'VENDOR', 'LOCAL', FALSE, seeded_at)
        INTO vendor_profiles (id, user_id, shop_name, status)
        VALUES (vendor_id, vendor_user_id, 'Demo Shop ' || row_suffix, 'APPROVED')
        INTO products (id, vendor_id, name, description, price, stock, category,
                       clothing_size, warranty_months, material, min_age)
        VALUES (product_id, vendor_id, product_name || ' ' || row_suffix,
                'Sample item from Demo Shop ' || row_suffix, unit_price,
                MOD(row_number_value, 10), product_category,
                CASE WHEN product_category = 'CLOTHES' THEN 'M' END,
                CASE WHEN product_category = 'ELECTRONICS' THEN 12 END,
                CASE WHEN product_category = 'FURNITURE' THEN 'Oak' END,
                CASE WHEN product_category = 'TOYS' THEN 6 END)
        INTO customer_orders (id, customer_id, status, placed_at)
        VALUES (order_id, customer_id, 'PLACED', order_time)
        INTO order_items (id, order_id, product_id, quantity, unit_price)
        VALUES (order_item_id, order_id, product_id, item_quantity, unit_price)
        INTO invoices (id, order_id, invoice_number, subtotal, fees, vat, total, file_path, issued_at)
        VALUES (invoice_id, order_id, invoice_number, subtotal_value, fee_value,
                vat_value, subtotal_value + fee_value + vat_value,
                'invoices/' || invoice_number || '.txt', order_time)
        INTO scan_records (id, timestamp, source_ip, input, output)
        VALUES (scan_id, order_time, '192.0.2.' || TO_CHAR(row_number_value), 'abbcc', '[2,6]')
WITH demo_rows AS (
    SELECT LEVEL AS row_number_value, TO_CHAR(LEVEL, 'FM00') AS row_suffix,
           LOCALTIMESTAMP AS seeded_at,
           LOCALTIMESTAMP - NUMTODSINTERVAL(20 - LEVEL, 'SECOND') AS order_time,
           2.500 + LEVEL * 0.750 AS unit_price,
           MOD(LEVEL - 1, 3) + 1 AS item_quantity,
           MOD(LEVEL - 1, 4) AS category_index
    FROM dual
    CONNECT BY LEVEL <= 20
), product_rows AS (
    SELECT demo_rows.*,
           DECODE(category_index, 0, 'CLOTHES', 1, 'ELECTRONICS',
                                  2, 'FURNITURE', 3, 'TOYS') AS product_category,
           DECODE(category_index, 0, 'Cotton T-Shirt', 1, 'USB Desk Lamp',
                                  2, 'Oak Side Table', 3, 'Wooden Puzzle') AS product_name,
           item_quantity * unit_price AS subtotal_value
    FROM demo_rows
), billing_rows AS (
    SELECT product_rows.*,
           CASE product_category
               WHEN 'ELECTRONICS' THEN ROUND(subtotal_value * 0.02, 3)
               WHEN 'FURNITURE' THEN 5.000
               ELSE 0.000
           END AS fee_value
    FROM product_rows
)
SELECT billing_rows.*,
       ROUND((subtotal_value + fee_value) * 0.05, 3) AS vat_value,
       -- Demo numbers leave the checkout sequence untouched.
       'DEMO-INV-' || TO_CHAR(order_time, 'YYYY') || '-0000' || row_suffix AS invoice_number,
       STANDARD_HASH('bazaar-demo-customer', 'MD5') AS customer_id,
       STANDARD_HASH('bazaar-demo-vendor-user-' || row_suffix, 'MD5') AS vendor_user_id,
       STANDARD_HASH('bazaar-demo-vendor-profile-' || row_suffix, 'MD5') AS vendor_id,
       STANDARD_HASH('bazaar-demo-product-' || row_suffix, 'MD5') AS product_id,
       STANDARD_HASH('bazaar-demo-order-' || row_suffix, 'MD5') AS order_id,
       STANDARD_HASH('bazaar-demo-order-item-' || row_suffix, 'MD5') AS order_item_id,
       STANDARD_HASH('bazaar-demo-invoice-' || row_suffix, 'MD5') AS invoice_id,
       STANDARD_HASH('bazaar-demo-scan-' || row_suffix, 'MD5') AS scan_id
FROM billing_rows
WHERE NOT EXISTS (
    SELECT 1 FROM app_users WHERE email = 'bazaar-demo-customer@example.test'
);

COMMIT;
