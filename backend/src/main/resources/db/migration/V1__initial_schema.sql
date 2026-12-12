CREATE TABLE app_user (
    id            UUID         PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(255),
    role          VARCHAR(32)  NOT NULL
);

CREATE TABLE refresh_token (
    id          UUID         PRIMARY KEY,
    user_id     UUID         NOT NULL REFERENCES app_user (id),
    token_hash  CHAR(64)     NOT NULL UNIQUE,
    family_id   UUID         NOT NULL,
    expires_at  TIMESTAMPTZ  NOT NULL,
    revoked_at  TIMESTAMPTZ,
    replaced_by UUID         REFERENCES refresh_token (id),
    created_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_refresh_token_family_id ON refresh_token (family_id);
CREATE INDEX idx_refresh_token_user_id ON refresh_token (user_id);

CREATE TABLE customer (
    id              UUID         PRIMARY KEY,
    user_id         UUID         NOT NULL UNIQUE REFERENCES app_user (id),
    customer_number VARCHAR(32)  NOT NULL UNIQUE,
    full_name       VARCHAR(120) NOT NULL,
    street          VARCHAR(120) NOT NULL,
    postal_code     VARCHAR(16)  NOT NULL,
    city            VARCHAR(120) NOT NULL,
    email           VARCHAR(160) NOT NULL
);

CREATE TABLE tariff (
    id                         UUID           PRIMARY KEY,
    name                       VARCHAR(120)   NOT NULL,
    valid_from                 DATE           NOT NULL,
    valid_to                   DATE,
    energy_price_net           NUMERIC(12, 6) NOT NULL,
    base_price_net             NUMERIC(12, 2) NOT NULL,
    reference_name             VARCHAR(120)   NOT NULL,
    reference_energy_price_net NUMERIC(12, 6) NOT NULL,
    reference_base_price_net   NUMERIC(12, 2) NOT NULL,
    vat_rate                   NUMERIC(4, 2)  NOT NULL
);

CREATE TABLE contract (
    id                UUID         PRIMARY KEY,
    customer_id       UUID         NOT NULL REFERENCES customer (id),
    tariff_id         UUID         NOT NULL REFERENCES tariff (id),
    contract_number   VARCHAR(32)  NOT NULL UNIQUE,
    start_date        DATE         NOT NULL,
    status            VARCHAR(32)  NOT NULL,
    notice_period     VARCHAR(64)  NOT NULL,
    payment_method    VARCHAR(32)  NOT NULL,
    account_holder    VARCHAR(70)  NOT NULL,
    iban              VARCHAR(34)  NOT NULL,
    mandate_reference VARCHAR(64)  NOT NULL,
    mandate_signed_on DATE         NOT NULL,
    invoice_delivery  VARCHAR(32)  NOT NULL
);

CREATE TABLE meter (
    id           UUID        PRIMARY KEY,
    contract_id  UUID        NOT NULL UNIQUE REFERENCES contract (id),
    meter_number VARCHAR(32) NOT NULL UNIQUE,
    malo_id      VARCHAR(32) NOT NULL UNIQUE
);

CREATE TABLE daily_reading (
    meter_id          UUID           NOT NULL REFERENCES meter (id),
    reading_date      DATE           NOT NULL,
    consumption_kwh   NUMERIC(12, 2) NOT NULL,
    pv_kwh            NUMERIC(12, 2) NOT NULL,
    grid_kwh          NUMERIC(12, 2) NOT NULL,
    meter_reading_kwh NUMERIC(14, 2) NOT NULL,
    PRIMARY KEY (meter_id, reading_date),
    CONSTRAINT chk_daily_reading_sum CHECK (pv_kwh + grid_kwh = consumption_kwh)
);

CREATE TABLE generation_state (
    id                SMALLINT    PRIMARY KEY CHECK (id = 1),
    last_reading_date DATE,
    last_run_at       TIMESTAMPTZ
);

CREATE TABLE invoice (
    id                   UUID           PRIMARY KEY,
    contract_id          UUID           NOT NULL REFERENCES contract (id),
    invoice_number       VARCHAR(32)    NOT NULL UNIQUE,
    billing_month        DATE           NOT NULL,
    period_start         DATE           NOT NULL,
    period_end           DATE           NOT NULL,
    issued_on            DATE           NOT NULL,
    collection_on        DATE           NOT NULL,
    consumption_kwh      NUMERIC(12, 2) NOT NULL,
    pv_kwh               NUMERIC(12, 2) NOT NULL,
    grid_kwh             NUMERIC(12, 2) NOT NULL,
    meter_start_kwh      NUMERIC(14, 2) NOT NULL,
    meter_end_kwh        NUMERIC(14, 2) NOT NULL,
    prior_year_kwh       NUMERIC(12, 2),
    energy_net           NUMERIC(14, 2) NOT NULL,
    base_net             NUMERIC(14, 2) NOT NULL,
    net_amount           NUMERIC(14, 2) NOT NULL,
    vat_amount           NUMERIC(14, 2) NOT NULL,
    gross_amount         NUMERIC(14, 2) NOT NULL,
    counterfactual_gross NUMERIC(14, 2) NOT NULL,
    currency             CHAR(3)        NOT NULL DEFAULT 'EUR',
    CONSTRAINT uq_invoice_contract_month UNIQUE (contract_id, billing_month)
);

CREATE TABLE invoice_line (
    id             UUID           PRIMARY KEY,
    invoice_id     UUID           NOT NULL REFERENCES invoice (id),
    position       INT            NOT NULL,
    line_type      VARCHAR(16)    NOT NULL CHECK (line_type IN ('ENERGY', 'BASE')),
    description    VARCHAR(160)   NOT NULL,
    period_start   DATE           NOT NULL,
    period_end     DATE           NOT NULL,
    quantity       NUMERIC(12, 2) NOT NULL,
    unit           VARCHAR(16)    NOT NULL,
    unit_price_net NUMERIC(12, 6) NOT NULL,
    net_amount     NUMERIC(14, 2) NOT NULL,
    CONSTRAINT uq_invoice_line_position UNIQUE (invoice_id, position)
);

CREATE INDEX idx_invoice_line_invoice_id ON invoice_line (invoice_id);
