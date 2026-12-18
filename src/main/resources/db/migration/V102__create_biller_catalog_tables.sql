CREATE TABLE biller (
    id UUID PRIMARY KEY,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    protocol VARCHAR(15) NOT NULL,
    status VARCHAR(10) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,

    CONSTRAINT uk_biller_code UNIQUE (code),
    CONSTRAINT chk_biller_protocol
        CHECK (protocol IN ('REST_JSON', 'SOAP_XML', 'ASYNC_REST', 'BATCH_CSV')),
    CONSTRAINT chk_biller_status
        CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE TABLE biller_service (
    id UUID PRIMARY KEY,
    biller_id UUID NOT NULL,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    min_amount NUMERIC(19, 2) NOT NULL,
    max_amount NUMERIC(19, 2) NOT NULL,
    is_active BOOLEAN NOT NULL,

    CONSTRAINT fk_biller_service_biller
        FOREIGN KEY (biller_id) REFERENCES biller(id),
    CONSTRAINT uk_biller_service_biller_code
        UNIQUE (biller_id, code),
    CONSTRAINT chk_biller_service_amount_range
        CHECK (min_amount >= 0 AND max_amount >= min_amount)
);

CREATE TABLE biller_input_field (
    id UUID PRIMARY KEY,
    service_id UUID NOT NULL,
    field_name VARCHAR(50) NOT NULL,
    label VARCHAR(100) NOT NULL,
    data_type VARCHAR(15) NOT NULL,
    is_required BOOLEAN NOT NULL,
    validation_regex VARCHAR(255),

    CONSTRAINT fk_biller_input_field_service
        FOREIGN KEY (service_id) REFERENCES biller_service(id),
    CONSTRAINT uk_biller_input_field_service_name
        UNIQUE (service_id, field_name)
);

CREATE INDEX idx_biller_service_biller_id
    ON biller_service(biller_id);

CREATE INDEX idx_biller_input_field_service_id
    ON biller_input_field(service_id);