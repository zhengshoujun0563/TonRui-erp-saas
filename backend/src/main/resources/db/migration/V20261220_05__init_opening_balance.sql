-- 1) 库存期初草稿（SYS-27）
CREATE TABLE sys_init_inventory (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    warehouse_id    BIGINT        NOT NULL,
    sku_id          BIGINT        NOT NULL,
    init_qty        DECIMAL(18,4) NOT NULL COMMENT '必须>0',
    unit_cost       DECIMAL(18,6) NOT NULL COMMENT '必须>=0',
    total_cost      DECIMAL(18,2) NOT NULL COMMENT '=round2(init_qty*unit_cost)',
    remark          VARCHAR(255)  NULL,
    version         INT           NOT NULL DEFAULT 0,
    created_by      BIGINT        NULL,
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT        NULL,
    updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_init_inv_wh_sku (tenant_id, book_id, warehouse_id, sku_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存期初录入表';

-- 2) 往来期初草稿（SYS-26）
CREATE TABLE sys_init_partner (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    partner_id      BIGINT        NOT NULL,
    direction       VARCHAR(16)   NOT NULL COMMENT 'AR=应收/PRE_AR=预收/AP=应付/PRE_AP=预付',
    init_amount     DECIMAL(18,2) NOT NULL COMMENT '必须>0',
    remark          VARCHAR(255)  NULL,
    version         INT           NOT NULL DEFAULT 0,
    created_by      BIGINT        NULL,
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT        NULL,
    updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_init_partner_dir (tenant_id, book_id, partner_id, direction)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='往来期初录入表';

-- 3) 现金银行期初草稿（SYS-28）
CREATE TABLE sys_init_cash (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    account_id      BIGINT        NOT NULL,
    init_balance    DECIMAL(18,2) NOT NULL COMMENT '必须>=0',
    remark          VARCHAR(255)  NULL,
    version         INT           NOT NULL DEFAULT 0,
    created_by      BIGINT        NULL,
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT        NULL,
    updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_init_cash_acct (tenant_id, book_id, account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='现金银行期初录入表';
