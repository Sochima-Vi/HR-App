CREATE TABLE payment_transactions (
    id            UUID         PRIMARY KEY,
    merchant_id   VARCHAR(128) NOT NULL,
    amount        NUMERIC(19, 4) NOT NULL,
    currency      VARCHAR(3)   NOT NULL,
    state         VARCHAR(16)  NOT NULL,
    description   VARCHAR(512) NOT NULL,
    retry_count   INT          NOT NULL DEFAULT 0,
    failure_reason VARCHAR(1024),
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_pt_state       ON payment_transactions (state);
CREATE INDEX idx_pt_merchant_id ON payment_transactions (merchant_id);
