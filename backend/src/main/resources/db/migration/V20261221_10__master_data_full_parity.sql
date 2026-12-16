-- ============================================================================
-- V20261221_10: 全量补齐「基础信息」16大基础档案标准业务字段
-- ============================================================================

-- 1) 部门档案
ALTER TABLE mst_department
    ADD COLUMN manager_emp_id BIGINT       NULL COMMENT '部门负责人ID' AFTER dept_name,
    ADD COLUMN remark         VARCHAR(255) NULL COMMENT '部门备注' AFTER manager_emp_id;

-- 2) 员工档案
ALTER TABLE mst_employee
    ADD COLUMN gender               VARCHAR(16)  NOT NULL DEFAULT 'UNKNOWN' COMMENT '性别(MALE/FEMALE/UNKNOWN)' AFTER emp_name,
    ADD COLUMN phone                VARCHAR(32)  NULL COMMENT '固定电话' AFTER mobile,
    ADD COLUMN email                VARCHAR(128) NULL COMMENT '电子邮箱' AFTER phone,
    ADD COLUMN id_card_no           VARCHAR(32)  NULL COMMENT '身份证号' AFTER email,
    ADD COLUMN wechat_no            VARCHAR(64)  NULL COMMENT '微信号' AFTER id_card_no,
    ADD COLUMN hire_date            DATE         NULL COMMENT '入职日期' AFTER wechat_no,
    ADD COLUMN leave_date           DATE         NULL COMMENT '离职日期' AFTER hire_date,
    ADD COLUMN default_warehouse_id BIGINT       NULL COMMENT '默认仓库ID' AFTER leave_date,
    ADD COLUMN remark               VARCHAR(500) NULL COMMENT '备注' AFTER is_authorized;

-- 3) 仓库档案
ALTER TABLE mst_warehouse
    ADD COLUMN warehouse_type       VARCHAR(32) NOT NULL DEFAULT 'NORMAL' COMMENT '仓库类型(NORMAL/VEHICLE/STORE/OUTSOURCE/RETURN)' AFTER category_name,
    ADD COLUMN contact_phone        VARCHAR(32) NULL COMMENT '联系电话' AFTER manager_id,
    ADD COLUMN region_code          VARCHAR(32) NULL COMMENT '所属地区编码' AFTER contact_phone,
    ADD COLUMN allow_negative_stock TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '允许负库存(1=允许)' AFTER is_default,
    ADD COLUMN include_in_available TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '参与可用量核算(1=是)' AFTER allow_negative_stock;

-- 4) 计量单位
ALTER TABLE mst_unit
    ADD COLUMN unit_type  VARCHAR(16)  NOT NULL DEFAULT 'SINGLE' COMMENT '单位类型(SINGLE/MULTI)' AFTER decimal_scale,
    ADD COLUMN is_default TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否默认单位(1=是)' AFTER unit_type,
    ADD COLUMN remark     VARCHAR(255) NULL COMMENT '备注' AFTER match_names;

-- 5) 商品档案 (SKU)
ALTER TABLE mst_sku
    ADD COLUMN mnemonic_code       VARCHAR(64)   NULL COMMENT '助记码/拼音码' AFTER alias_name,
    ADD COLUMN origin_place        VARCHAR(128)  NULL COMMENT '产地' AFTER costing_method,
    ADD COLUMN default_supplier_id BIGINT        NULL COMMENT '默认供应商ID' AFTER origin_place,
    ADD COLUMN tax_category_code   VARCHAR(64)   NULL COMMENT '税收分类编码' AFTER tax_rate,
    ADD COLUMN multi_unit_enabled  TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否启用多计量单位' AFTER base_unit_id,
    ADD COLUMN purchase_unit_name  VARCHAR(32)   NULL COMMENT '采购单位' AFTER aux_unit_name,
    ADD COLUMN stock_unit_name     VARCHAR(32)   NULL COMMENT '库存单位' AFTER sale_unit_name,
    ADD COLUMN aux_barcode         VARCHAR(64)   NULL COMMENT '辅助条码' AFTER barcode,
    ADD COLUMN barcode_type        VARCHAR(24)   NOT NULL DEFAULT 'EAN13' COMMENT '条码类型(EAN13/EAN8/CODE128/CUSTOM)' AFTER aux_barcode,
    ADD COLUMN weight              DECIMAL(18,4) NULL COMMENT '单品重量(kg)' AFTER stock_unit_name,
    ADD COLUMN volume              DECIMAL(18,4) NULL COMMENT '单品体积(m³)' AFTER weight,
    ADD COLUMN last_purchase_price DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '最近进价' AFTER ref_purchase_price,
    ADD COLUMN tier1_price         DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '一级代理价' AFTER wholesale_price,
    ADD COLUMN tier2_price         DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '二级代理价' AFTER tier1_price,
    ADD COLUMN min_sale_price      DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '最低售价' AFTER ref_cost,
    ADD COLUMN bin_location        VARCHAR(64)   NULL COMMENT '默认货位' AFTER default_wh_id,
    ADD COLUMN batch_managed       TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '启用批次管理' AFTER max_stock_qty,
    ADD COLUMN shelf_life_managed  TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '启用保质期管理' AFTER batch_managed,
    ADD COLUMN shelf_life_days     INT           NULL COMMENT '保质期(天)' AFTER shelf_life_managed,
    ADD COLUMN warning_days        INT           NULL COMMENT '临期预警(天)' AFTER shelf_life_days,
    ADD COLUMN serial_managed      TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '启用序列号管理' AFTER warning_days;

-- 6) 往来单位（客户 / 供应商）
ALTER TABLE mst_partner
    ADD COLUMN mnemonic_code                VARCHAR(64)   NULL COMMENT '助记码/拼音码' AFTER short_name,
    ADD COLUMN region_code                  VARCHAR(32)   NULL COMMENT '所属地区编码' AFTER category_name,
    ADD COLUMN contact_phone                VARCHAR(32)   NULL COMMENT '固定电话' AFTER contact_mobile,
    ADD COLUMN email                        VARCHAR(128)  NULL COMMENT '电子邮箱' AFTER contact_phone,
    ADD COLUMN wechat_no                    VARCHAR(64)   NULL COMMENT '微信/QQ' AFTER email,
    ADD COLUMN receiver_name                VARCHAR(64)   NULL COMMENT '默认收货人' AFTER wechat_no,
    ADD COLUMN receiver_mobile              VARCHAR(32)   NULL COMMENT '收货人电话' AFTER receiver_name,
    ADD COLUMN delivery_method              VARCHAR(32)   NULL COMMENT '默认送货方式' AFTER latitude,
    ADD COLUMN tax_rate                     DECIMAL(6,2)  NOT NULL DEFAULT 0.00 COMMENT '默认税率(%)' AFTER discount_rate,
    ADD COLUMN credit_days                  INT           NOT NULL DEFAULT 0 COMMENT '账期天数' AFTER payment_term_enum,
    ADD COLUMN default_settlement_method_id BIGINT        NULL COMMENT '默认结算方式ID' AFTER default_warehouse_id,
    ADD COLUMN default_account_id           BIGINT        NULL COMMENT '默认结算账号ID' AFTER default_settlement_method_id,
    ADD COLUMN invoice_title                VARCHAR(128)  NULL COMMENT '开票抬头' AFTER tax_no,
    ADD COLUMN invoice_type                 VARCHAR(32)   NULL DEFAULT 'NONE' COMMENT '发票类型(NONE/NORMAL/SPECIAL)' AFTER invoice_title,
    ADD COLUMN bank_name                    VARCHAR(128)  NULL COMMENT '开户银行' AFTER invoice_type,
    ADD COLUMN bank_account_no              VARCHAR(64)   NULL COMMENT '银行账号' AFTER bank_name,
    ADD COLUMN invoice_phone                VARCHAR(32)   NULL COMMENT '开票电话' AFTER bank_account_no,
    ADD COLUMN invoice_address              VARCHAR(255)  NULL COMMENT '开票地址' AFTER invoice_phone;

-- 7) 结算方式
ALTER TABLE mst_settlement_method
    ADD COLUMN fee_rate        DECIMAL(6,3) NOT NULL DEFAULT 0.000 COMMENT '手续费率(%)' AFTER default_account_id,
    ADD COLUMN support_receipt TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '支持收款(1=是)' AFTER fee_rate,
    ADD COLUMN support_payment TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '支持付款(1=是)' AFTER support_receipt,
    ADD COLUMN is_preset       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '系统预置(1=是)' AFTER support_payment,
    ADD COLUMN sort_order      INT          NOT NULL DEFAULT 10 COMMENT '显示排序' AFTER is_preset;

-- 8) 结算账号
ALTER TABLE mst_account
    ADD COLUMN bank_branch    VARCHAR(128) NULL COMMENT '开户支行' AFTER bank_name,
    ADD COLUMN account_holder VARCHAR(128) NULL COMMENT '户名' AFTER bank_branch,
    ADD COLUMN currency       VARCHAR(16)  NOT NULL DEFAULT 'CNY' COMMENT '币种' AFTER bank_line_no,
    ADD COLUMN is_default     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否默认账户(1=是)' AFTER currency;

-- 9) 项目档案
ALTER TABLE mst_project
    ADD COLUMN manager_id      BIGINT        NULL COMMENT '项目负责人ID' AFTER category_name,
    ADD COLUMN dept_id         BIGINT        NULL COMMENT '所属部门ID' AFTER manager_id,
    ADD COLUMN partner_id      BIGINT        NULL COMMENT '关联客户ID' AFTER dept_id,
    ADD COLUMN start_date      DATE          NULL COMMENT '开始日期' AFTER partner_id,
    ADD COLUMN end_date        DATE          NULL COMMENT '预计结束日期' AFTER start_date,
    ADD COLUMN budget_amount   DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '项目预算金额' AFTER end_date,
    ADD COLUMN progress_status VARCHAR(24)   NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '项目状态(PLANNING/IN_PROGRESS/COMPLETED/PAUSED)' AFTER budget_amount;

-- 10) 地区档案
ALTER TABLE mst_region
    ADD COLUMN region_level  VARCHAR(24)  NOT NULL DEFAULT 'PROVINCE' COMMENT '级别(AREA/PROVINCE/CITY/DISTRICT)' AFTER region_name,
    ADD COLUMN mnemonic_code VARCHAR(64)  NULL COMMENT '助记码' AFTER region_level,
    ADD COLUMN sort_order    INT          NOT NULL DEFAULT 10 COMMENT '排序号' AFTER mnemonic_code,
    ADD COLUMN remark        VARCHAR(255) NULL COMMENT '备注' AFTER sort_order;

-- 11) 品牌档案
ALTER TABLE mst_brand
    ADD COLUMN english_name VARCHAR(64)  NULL COMMENT '英文名/简称' AFTER brand_name,
    ADD COLUMN remark       VARCHAR(255) NULL COMMENT '备注' AFTER sort_order;

-- 12) 收入类型
ALTER TABLE mst_income_type
    ADD COLUMN tax_rate     DECIMAL(6,2) NOT NULL DEFAULT 0.00 COMMENT '默认税率(%)' AFTER category_name,
    ADD COLUMN subject_code VARCHAR(64)  NULL COMMENT '财务科目编码' AFTER tax_rate;

-- 13) 费用类型
ALTER TABLE mst_expense_type
    ADD COLUMN subject_code    VARCHAR(64) NULL COMMENT '财务科目编码' AFTER normal_deduct,
    ADD COLUMN default_dept_id BIGINT      NULL COMMENT '默认归属部门ID' AFTER subject_code;

-- 14) 往来单位商品编码
ALTER TABLE mst_partner_sku_code
    ADD COLUMN partner_sku_spec VARCHAR(128)  NULL COMMENT '对方规格型号' AFTER partner_sku_name,
    ADD COLUMN partner_barcode  VARCHAR(64)   NULL COMMENT '对方条形码' AFTER partner_sku_spec,
    ADD COLUMN agreed_price     DECIMAL(18,6) NULL COMMENT '协议单价' AFTER partner_barcode,
    ADD COLUMN remark           VARCHAR(255)  NULL COMMENT '备注' AFTER agreed_price;

-- 15) 物流快递网点
ALTER TABLE mst_logistics_branch
    ADD COLUMN branch_code     VARCHAR(64)  NULL COMMENT '网点编码' AFTER branch_name,
    ADD COLUMN monthly_account VARCHAR(64)  NULL COMMENT '月结账号/客户编码' AFTER company_code,
    ADD COLUMN is_default      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否默认网点(1=是)' AFTER partner_name,
    ADD COLUMN remark          VARCHAR(255) NULL COMMENT '备注' AFTER is_default;
