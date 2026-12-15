-- 1) 部门
CREATE TABLE mst_department (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    parent_id       BIGINT       NOT NULL DEFAULT 0,
    dept_code       VARCHAR(32)  NOT NULL,
    dept_name       VARCHAR(64)  NOT NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    version         INT          NOT NULL DEFAULT 0,
    created_by      BIGINT       NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dept_code (tenant_id, book_id, dept_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='部门档案';

-- 2) 员工（BAS-01）
CREATE TABLE mst_employee (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    emp_code        VARCHAR(32)  NOT NULL,
    emp_name        VARCHAR(64)  NOT NULL,
    dept_id         BIGINT       NOT NULL,
    mobile          VARCHAR(20)  NULL,
    is_salesman     TINYINT(1)   NOT NULL DEFAULT 1,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    ext_json        JSON         NULL,
    version         INT          NOT NULL DEFAULT 0,
    created_by      BIGINT       NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_emp_code (tenant_id, book_id, emp_code),
    KEY idx_emp_dept (tenant_id, book_id, dept_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='员工档案';

-- 3) 仓库（BAS-04）
CREATE TABLE mst_warehouse (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    warehouse_code  VARCHAR(32)  NOT NULL,
    warehouse_name  VARCHAR(64)  NOT NULL,
    manager_id      BIGINT       NULL,
    address         VARCHAR(255) NULL,
    is_default      TINYINT(1)   NOT NULL DEFAULT 0,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    version         INT          NOT NULL DEFAULT 0,
    created_by      BIGINT       NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_wh_code (tenant_id, book_id, warehouse_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='仓库档案';

-- 4) 计量单位（BAS-08）
CREATE TABLE mst_unit (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    unit_name       VARCHAR(32) NOT NULL COMMENT '如 件/袋/箱/公斤',
    decimal_scale   TINYINT     NOT NULL DEFAULT 4 COMMENT '数量允许小数位0~4',
    status          VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    version         INT         NOT NULL DEFAULT 0,
    created_by      BIGINT      NULL,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT      NULL,
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_unit_name (tenant_id, book_id, unit_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='计量单位';

-- 5) 商品分类
CREATE TABLE mst_sku_category (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    parent_id       BIGINT      NOT NULL DEFAULT 0,
    category_code   VARCHAR(32) NOT NULL,
    category_name   VARCHAR(64) NOT NULL,
    sort_order      INT         NOT NULL DEFAULT 0,
    status          VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    version         INT         NOT NULL DEFAULT 0,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sku_cat_code (tenant_id, book_id, category_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类';

-- 6) 商品档案（BAS-07｜S0首个业务CRUD实体）
CREATE TABLE mst_sku (
    id                  BIGINT        NOT NULL,
    tenant_id           BIGINT        NOT NULL,
    book_id             BIGINT        NOT NULL,
    sku_code            VARCHAR(64)   NOT NULL,
    sku_name            VARCHAR(128)  NOT NULL,
    spec                VARCHAR(128)  NOT NULL DEFAULT '' COMMENT '规格型号',
    alias_name          VARCHAR(128)  NULL,
    barcode             VARCHAR(64)   NULL COMMENT '主条码(一码多物默认不允许)',
    category_id         BIGINT        NOT NULL,
    sku_type            VARCHAR(16)   NOT NULL DEFAULT 'GOODS' COMMENT 'GOODS=实物, SERVICE=劳务',
    base_unit_id        BIGINT        NOT NULL,
    aux_unit_id         BIGINT        NULL COMMENT '二期多单位预留',
    aux_convert_rate    DECIMAL(18,6) NULL COMMENT '二期多单位换算率预留',
    ref_purchase_price  DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '参考进价',
    ref_sale_price      DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '参考零售价',
    wholesale_price     DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '参考批发价',
    tax_rate            DECIMAL(8,6)  NOT NULL DEFAULT 0.000000 COMMENT '默认税率(小数)',
    default_wh_id       BIGINT        NULL,
    min_stock_qty       DECIMAL(18,4) NULL COMMENT '安全库存下限(Should预警预留)',
    max_stock_qty       DECIMAL(18,4) NULL COMMENT '安全库存上限(Should预警预留)',
    remark              VARCHAR(500)  NULL,
    status              VARCHAR(16)   NOT NULL DEFAULT 'ENABLED',
    ext_json            JSON          NULL COMMENT '档案自定义项JSON',
    version             INT           NOT NULL DEFAULT 0,
    created_by          BIGINT        NULL,
    created_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT        NULL,
    updated_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sku_code (tenant_id, book_id, sku_code),
    UNIQUE KEY uk_sku_barcode (tenant_id, book_id, barcode),
    KEY idx_sku_name_spec (tenant_id, book_id, sku_name, spec),
    KEY idx_sku_category (tenant_id, book_id, category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品主数据(SKU)';

-- 7) 往来单位分类
CREATE TABLE mst_partner_category (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    partner_role    VARCHAR(16) NOT NULL COMMENT 'CUSTOMER/SUPPLIER',
    parent_id       BIGINT      NOT NULL DEFAULT 0,
    category_code   VARCHAR(32) NOT NULL,
    category_name   VARCHAR(64) NOT NULL,
    status          VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    version         INT         NOT NULL DEFAULT 0,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_partner_cat (tenant_id, book_id, partner_role, category_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='往来单位分类';

-- 8) 往来单位（BAS-02 客户 + BAS-03 供应商，支持兼任）
CREATE TABLE mst_partner (
    id                  BIGINT        NOT NULL,
    tenant_id           BIGINT        NOT NULL,
    book_id             BIGINT        NOT NULL,
    partner_code        VARCHAR(64)   NOT NULL,
    partner_name        VARCHAR(128)  NOT NULL,
    partner_role        VARCHAR(16)   NOT NULL COMMENT 'CUSTOMER/SUPPLIER/BOTH',
    category_id         BIGINT        NULL,
    contact_name        VARCHAR(64)   NULL,
    contact_mobile      VARCHAR(20)   NULL COMMENT '受敏感字段权限脱敏控制',
    address             VARCHAR(255)  NULL,
    dept_id             BIGINT        NULL COMMENT '分管部门(数据权限)',
    salesman_id         BIGINT        NULL COMMENT '分管业务员(数据权限)',
    customer_level_enum VARCHAR(64)   NULL COMMENT '关联枚举 CUSTOMER_LEVEL',
    payment_term_enum   VARCHAR(64)   NULL COMMENT '关联枚举 PAYMENT_TERM 如 现结/月结',
    credit_limit        DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '信用额度(Should预留)',
    tax_no              VARCHAR(32)   NULL COMMENT '纳税人识别号',
    remark              VARCHAR(500)  NULL,
    status              VARCHAR(16)   NOT NULL DEFAULT 'ENABLED',
    ext_json            JSON          NULL,
    version             INT           NOT NULL DEFAULT 0,
    created_by          BIGINT        NULL,
    created_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by          BIGINT        NULL,
    updated_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_partner_code (tenant_id, book_id, partner_code),
    UNIQUE KEY uk_partner_name (tenant_id, book_id, partner_name),
    KEY idx_partner_role_scope (tenant_id, book_id, partner_role, dept_id, salesman_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='客户/供应商往来单位';

-- 9) 结算方式（BAS-13）
CREATE TABLE mst_settlement_method (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    method_code     VARCHAR(32) NOT NULL,
    method_name     VARCHAR(64) NOT NULL COMMENT '现金/银行转账/微信/支付宝',
    status          VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    version         INT         NOT NULL DEFAULT 0,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_settle_code (tenant_id, book_id, method_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='结算方式';

-- 10) 结算账户（BAS-14）
CREATE TABLE mst_account (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    account_code    VARCHAR(32)  NOT NULL,
    account_name    VARCHAR(128) NOT NULL COMMENT '如 招行对公户/库存现金',
    account_type    VARCHAR(16)  NOT NULL COMMENT 'CASH/BANK/ALIPAY/WECHAT/OTHER',
    bank_name       VARCHAR(128) NULL,
    bank_account_no VARCHAR(64)  NULL,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    version         INT          NOT NULL DEFAULT 0,
    created_by      BIGINT       NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_account_code (tenant_id, book_id, account_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='现金银行结算账户';
