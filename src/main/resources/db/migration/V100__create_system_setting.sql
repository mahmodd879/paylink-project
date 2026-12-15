CREATE TABLE system_setting (
    setting_key   VARCHAR(100) PRIMARY KEY,
    setting_value VARCHAR(100) NOT NULL,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO system_setting (setting_key, setting_value) VALUES
    ('fee.fixed.amount',              '2.50'),
    ('fee.percentage.rate',           '0.015'),
    ('fee.percentage.min',            '1.00'),
    ('fee.tiered.threshold',          '200'),
    ('fee.tiered.low',                '2.00'),
    ('fee.tiered.high',               '4.00'),
    ('fee.commission.rate',           '0.40'),
    ('fraud.daily-limit.basic',       '5000'),
    ('fraud.daily-limit.verified',    '30000'),
    ('fraud.single.min',              '5'),
    ('fraud.single.max',              '10000'),
    ('fraud.velocity.max-payments',   '5'),
    ('fraud.velocity.window-seconds', '60'),
    ('fraud.velocity.block-minutes',  '10');