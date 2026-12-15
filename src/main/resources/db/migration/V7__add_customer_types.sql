CREATE TABLE customer_types (
    code               VARCHAR(20)   NOT NULL,
    name               VARCHAR(100)  NOT NULL,
    transaction_limit  NUMERIC(19,2) NOT NULL,
    CONSTRAINT pk_customer_types PRIMARY KEY (code),
    CONSTRAINT ck_customer_types_limit CHECK (transaction_limit > 0)
);

INSERT INTO customer_types (code, name, transaction_limit) VALUES
    ('INDIVIDUAL', 'Khách hàng Cá nhân',      500000000),
    ('BUSINESS',   'Khách hàng Doanh nghiệp', 5000000000),
    ('VIP',        'Khách hàng VIP',          2000000000);

ALTER TABLE customers ADD COLUMN customer_type_code VARCHAR(20) DEFAULT 'INDIVIDUAL' NOT NULL;
ALTER TABLE customers ADD CONSTRAINT fk_customers_customer_type
    FOREIGN KEY (customer_type_code) REFERENCES customer_types (code);
