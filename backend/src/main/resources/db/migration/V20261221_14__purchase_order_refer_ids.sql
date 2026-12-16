ALTER TABLE pur_order
    ADD COLUMN receive_partner_id BIGINT NULL COMMENT '收货客户档案' AFTER receive_customer,
    ADD COLUMN logistics_id BIGINT NULL COMMENT '物流网点档案' AFTER logistics_name;
