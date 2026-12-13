-- The retry flow must know which biller to ask about a payment, and the
-- payment module's biller key (ELECTRO/AQUA/TOPUPNET) is decided at inquiry
-- time. Nullable on purpose: rows created before this migration have no
-- value, and a null biller code simply makes a retry non-retryable.
alter table bill_inquiry
    add column biller_code varchar(20);
