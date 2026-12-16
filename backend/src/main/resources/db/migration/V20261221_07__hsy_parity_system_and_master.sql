-- ============================================================================
-- V20261221_07: 对齐畅捷通·好生意「系统管理 + 基础信息」1:1 全量业务字段与档案表
-- ============================================================================

-- 1) 仓库档案补充好生意列字段（仓库分类、仓库备注、车牌号码、载重量、车仓说明）
ALTER TABLE mst_warehouse
    ADD COLUMN category_name  VARCHAR(64)   NOT NULL DEFAULT '00 未分类' COMMENT '仓库分类' AFTER warehouse_name,
    ADD COLUMN remark         VARCHAR(500)  NULL COMMENT '仓库备注' AFTER address,
    ADD COLUMN plate_no       VARCHAR(32)   NULL COMMENT '车牌号码(车销仓)' AFTER remark,
    ADD COLUMN load_weight    DECIMAL(18,2) NULL COMMENT '载重量(吨)' AFTER plate_no,
    ADD COLUMN vehicle_remark VARCHAR(255)  NULL COMMENT '车仓说明' AFTER load_weight;

-- 2) 计量单位补充编码与匹配名称列表（如 02 千克 -> kg 千克 公斤）
ALTER TABLE mst_unit
    ADD COLUMN unit_code   VARCHAR(32)  NULL COMMENT '单位编码(如01/02)' AFTER book_id,
    ADD COLUMN match_names VARCHAR(255) NULL COMMENT '计量单位匹配的名称列表' AFTER decimal_scale;

-- 3) 商品档案补充品牌、计价方式、辅助单位、销售单位、会员价、参考成本
ALTER TABLE mst_sku
    ADD COLUMN brand_id       BIGINT        NULL COMMENT '品牌ID' AFTER category_id,
    ADD COLUMN costing_method VARCHAR(32)   NOT NULL DEFAULT 'MOVING_AVG' COMMENT '计价方式(MOVING_AVG/FIFO/MONTH_AVG)' AFTER sku_type,
    ADD COLUMN aux_unit_name  VARCHAR(32)   NULL COMMENT '辅助计量单位1' AFTER aux_convert_rate,
    ADD COLUMN sale_unit_name VARCHAR(32)   NULL COMMENT '销售单位' AFTER aux_unit_name,
    ADD COLUMN member_price   DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '会员价' AFTER wholesale_price,
    ADD COLUMN ref_cost       DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '参考成本' AFTER member_price;

-- 4) 往来单位补充简称、分类名、价格等级、商品折扣%、经纬度、默认发货仓库
ALTER TABLE mst_partner
    ADD COLUMN short_name           VARCHAR(64)   NULL COMMENT '往来单位简称' AFTER partner_name,
    ADD COLUMN category_name        VARCHAR(64)   NOT NULL DEFAULT '00 未分类' COMMENT '客户/供应商分类' AFTER category_id,
    ADD COLUMN price_level_enum     VARCHAR(64)   NULL COMMENT '客户价格等级' AFTER customer_level_enum,
    ADD COLUMN discount_rate        DECIMAL(6,2)  NOT NULL DEFAULT 100.00 COMMENT '商品折扣(%)' AFTER price_level_enum,
    ADD COLUMN longitude            VARCHAR(32)   NULL COMMENT '位置经度' AFTER address,
    ADD COLUMN latitude             VARCHAR(32)   NULL COMMENT '位置纬度' AFTER longitude,
    ADD COLUMN default_warehouse_id BIGINT        NULL COMMENT '商城/默认发货仓库' AFTER credit_limit;

-- 5) 员工补充职位、用户类型、是否授权
ALTER TABLE mst_employee
    ADD COLUMN position      VARCHAR(64) NULL COMMENT '职位' AFTER dept_id,
    ADD COLUMN user_type     VARCHAR(32) NOT NULL DEFAULT '标准用户' COMMENT '用户类型(标准用户/普通员工)' AFTER is_salesman,
    ADD COLUMN is_authorized TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '是否已授权登录' AFTER user_type;

-- 6) 结算方式补充默认账号与备注
ALTER TABLE mst_settlement_method
    ADD COLUMN default_account_id BIGINT       NULL COMMENT '默认结算账号ID' AFTER method_name,
    ADD COLUMN remark             VARCHAR(255) NULL COMMENT '备注' AFTER default_account_id;

-- 7) 结算账号补充使用部门、默认结算方式、联行号、备注
ALTER TABLE mst_account
    ADD COLUMN dept_id           BIGINT       NULL COMMENT '使用部门ID' AFTER bank_account_no,
    ADD COLUMN default_method_id BIGINT       NULL COMMENT '默认结算方式ID' AFTER dept_id,
    ADD COLUMN bank_line_no      VARCHAR(64)  NULL COMMENT '联行号' AFTER default_method_id,
    ADD COLUMN remark            VARCHAR(255) NULL COMMENT '备注' AFTER bank_line_no;

-- 8) 往来期初补充好生意完整列（单据日期、其他应收/付、预收/付、已核销、预收/付核销）
ALTER TABLE sys_init_partner
    ADD COLUMN doc_date               DATE          NULL COMMENT '期初单据日期' AFTER direction,
    ADD COLUMN other_amount           DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '其他应收/其他应付金额' AFTER init_amount,
    ADD COLUMN pre_amount             DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '预收/预付金额' AFTER other_amount,
    ADD COLUMN written_off_amount     DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '应收/应付核销金额' AFTER pre_amount,
    ADD COLUMN pre_written_off_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '预收/预付核销金额' AFTER written_off_amount;

-- 9) 现金银行期初补充期初日期与经手人
ALTER TABLE sys_init_cash
    ADD COLUMN init_date    DATE        NULL COMMENT '期初截止日期' AFTER account_id,
    ADD COLUMN handler_name VARCHAR(64) NULL COMMENT '经手人' AFTER init_date;

-- 10) 新增基础信息：项目档案
CREATE TABLE mst_project (
    id            BIGINT       NOT NULL,
    tenant_id     BIGINT       NOT NULL,
    book_id       BIGINT       NOT NULL,
    project_code  VARCHAR(32)  NOT NULL,
    project_name  VARCHAR(128) NOT NULL,
    category_name VARCHAR(64)  NOT NULL DEFAULT '00 未分类',
    remark        VARCHAR(500) NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    version       INT          NOT NULL DEFAULT 0,
    created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_project_code (tenant_id, book_id, project_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='项目档案';

-- 11) 新增基础信息：地区档案
CREATE TABLE mst_region (
    id          BIGINT      NOT NULL,
    tenant_id   BIGINT      NOT NULL,
    book_id     BIGINT      NOT NULL,
    parent_code VARCHAR(32) NULL COMMENT '上级地区编码',
    region_code VARCHAR(32) NOT NULL,
    region_name VARCHAR(64) NOT NULL,
    is_preset   TINYINT(1)  NOT NULL DEFAULT 0,
    status      VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    version     INT         NOT NULL DEFAULT 0,
    created_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_region_code (tenant_id, book_id, region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='地区档案';

-- 12) 新增基础信息：品牌档案
CREATE TABLE mst_brand (
    id         BIGINT      NOT NULL,
    tenant_id  BIGINT      NOT NULL,
    book_id    BIGINT      NOT NULL,
    brand_code VARCHAR(32) NOT NULL,
    brand_name VARCHAR(64) NOT NULL,
    sort_order INT         NOT NULL DEFAULT 1,
    status     VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    version    INT         NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_brand_code (tenant_id, book_id, brand_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='品牌档案';

-- 13) 新增基础信息：收入类型
CREATE TABLE mst_income_type (
    id            BIGINT       NOT NULL,
    tenant_id     BIGINT       NOT NULL,
    book_id       BIGINT       NOT NULL,
    income_code   VARCHAR(32)  NOT NULL,
    income_name   VARCHAR(64)  NOT NULL,
    category_name VARCHAR(64)  NOT NULL DEFAULT '00 未分类',
    remark        VARCHAR(255) NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    version       INT          NOT NULL DEFAULT 0,
    created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_income_code (tenant_id, book_id, income_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='收入类型档案';

-- 14) 新增基础信息：费用类型
CREATE TABLE mst_expense_type (
    id               BIGINT       NOT NULL,
    tenant_id        BIGINT       NOT NULL,
    book_id          BIGINT       NOT NULL,
    expense_code     VARCHAR(32)  NOT NULL,
    expense_name     VARCHAR(64)  NOT NULL,
    category_name    VARCHAR(64)  NOT NULL DEFAULT '00 未分类',
    tax_rate         DECIMAL(6,2) NOT NULL DEFAULT 0.00 COMMENT '税率(%)',
    is_apportion     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否参与采购费用分摊',
    apportion_method VARCHAR(32)  NULL COMMENT '分摊方式(BY_AMOUNT/BY_QTY)',
    normal_deduct    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '普票可抵扣',
    remark           VARCHAR(255) NULL,
    status           VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    version          INT          NOT NULL DEFAULT 0,
    created_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_expense_code (tenant_id, book_id, expense_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='费用类型档案';

-- 15) 新增基础信息：往来单位商品编码映射
CREATE TABLE mst_partner_sku_code (
    id               BIGINT       NOT NULL,
    tenant_id        BIGINT       NOT NULL,
    book_id          BIGINT       NOT NULL,
    mapping_mode     VARCHAR(32)  NOT NULL DEFAULT 'PARTNER' COMMENT 'PARTNER=按往来单位+商品, CATEGORY=按往来单位分类+商品',
    partner_id       BIGINT       NULL,
    partner_cat_name VARCHAR(64)  NULL,
    sku_id           BIGINT       NOT NULL,
    unit_name        VARCHAR(32)  NOT NULL,
    partner_sku_code VARCHAR(64)  NOT NULL,
    partner_sku_name VARCHAR(128) NULL,
    created_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at       DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_psc_book (tenant_id, book_id, mapping_mode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='往来单位商品编码对照';

-- 16) 新增基础信息：物流快递网点档案
CREATE TABLE mst_logistics_branch (
    id             BIGINT       NOT NULL,
    tenant_id      BIGINT       NOT NULL,
    book_id        BIGINT       NOT NULL,
    waybill_type   VARCHAR(32)  NOT NULL DEFAULT '菜鸟电子面单',
    template_name  VARCHAR(64)  NULL,
    branch_name    VARCHAR(128) NOT NULL COMMENT '快递网点',
    company_name   VARCHAR(64)  NOT NULL COMMENT '快递公司',
    company_code   VARCHAR(32)  NOT NULL COMMENT '快递公司代码',
    contact_name   VARCHAR(64)  NULL,
    contact_mobile VARCHAR(32)  NULL,
    address        VARCHAR(255) NULL,
    partner_name   VARCHAR(128) NULL COMMENT '对应往来单位',
    status         VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    version        INT          NOT NULL DEFAULT 0,
    created_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_logistics_book (tenant_id, book_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='物流快递网点档案';
