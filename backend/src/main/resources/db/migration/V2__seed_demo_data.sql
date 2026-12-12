INSERT INTO app_user (id, username, password_hash, role)
VALUES (
    '00000000-0000-4000-8000-000000000001',
    'demo-user',
    NULL,
    'TENANT'
);

INSERT INTO customer (id, user_id, customer_number, full_name, street, postal_code, city, email)
VALUES (
    '00000000-0000-4000-8000-000000000002',
    '00000000-0000-4000-8000-000000000001',
    'KD-100482',
    'Alex Mustermann',
    'Berliner Straße 1',
    '73265',
    'Dettingen unter Teck',
    'alex.mustermann@example.com'
);

INSERT INTO tariff (
    id,
    name,
    valid_from,
    valid_to,
    energy_price_net,
    base_price_net,
    reference_name,
    reference_energy_price_net,
    reference_base_price_net,
    vat_rate
) VALUES
(
    '00000000-0000-4000-8000-000000000011',
    'Mieterstrom Solar',
    DATE '2025-01-01',
    DATE '2025-12-31',
    0.270000,
    9.00,
    'Grundversorgung (Vergleichstarif)',
    0.300000,
    10.00,
    0.19
),
(
    '00000000-0000-4000-8000-000000000012',
    'Mieterstrom Solar',
    DATE '2026-01-01',
    NULL,
    0.288000,
    9.45,
    'Grundversorgung (Vergleichstarif)',
    0.320000,
    10.50,
    0.19
);

INSERT INTO contract (
    id,
    customer_id,
    tariff_id,
    contract_number,
    start_date,
    status,
    notice_period,
    payment_method,
    account_holder,
    iban,
    mandate_reference,
    mandate_signed_on,
    invoice_delivery
) VALUES (
    '00000000-0000-4000-8000-000000000003',
    '00000000-0000-4000-8000-000000000002',
    '00000000-0000-4000-8000-000000000011',
    'VTR-2025-0482',
    DATE '2025-01-01',
    'ACTIVE',
    'ONE_MONTH_TO_MONTH_END',
    'SEPA_DIRECT_DEBIT',
    'Alex Mustermann',
    'DE89370400440532013000',
    'MREF-DEMO-100482',
    DATE '2024-12-15',
    'EMAIL'
);

INSERT INTO meter (id, contract_id, meter_number, malo_id)
VALUES (
    '00000000-0000-4000-8000-000000000004',
    '00000000-0000-4000-8000-000000000003',
    '1EMU0000000001',
    '50481234567'
);

INSERT INTO generation_state (id, last_reading_date, last_run_at)
VALUES (1, NULL, NULL);
