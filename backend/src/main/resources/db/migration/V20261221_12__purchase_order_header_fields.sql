-- 采购订单表头对齐好生意录单页：预计到货日期、收货客户、物流公司、客户地址
ALTER TABLE pur_order
    ADD COLUMN expected_date DATE NULL AFTER handler_id,
    ADD COLUMN receive_customer VARCHAR(128) NULL AFTER expected_date,
    ADD COLUMN logistics_name VARCHAR(128) NULL AFTER receive_customer,
    ADD COLUMN customer_address VARCHAR(255) NULL AFTER logistics_name;
