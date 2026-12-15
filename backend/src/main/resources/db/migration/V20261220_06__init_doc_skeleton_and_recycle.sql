-- 1) 统一草稿回收站索引（SYS-34｜仅限 DRAFT，保留180天；POSTED严禁写入）
CREATE TABLE doc_recycle_index (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    module_code     VARCHAR(32)   NOT NULL COMMENT 'PURCHASE/SALES/INVENTORY/FINANCE',
    doc_type        VARCHAR(32)   NOT NULL,
    doc_id          BIGINT        NOT NULL,
    doc_no          VARCHAR(64)   NOT NULL,
    biz_date        DATE          NOT NULL,
    total_amount    DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    created_by_name VARCHAR(64)   NOT NULL COMMENT '原制单人',
    deleted_by      BIGINT        NOT NULL,
    deleted_by_name VARCHAR(64)   NOT NULL,
    deleted_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    expire_at       DATETIME(3)   NOT NULL COMMENT 'deleted_at + 180天(对齐好生意6个月)',
    PRIMARY KEY (id),
    UNIQUE KEY uk_recycle_doc (tenant_id, book_id, doc_type, doc_id),
    KEY idx_recycle_list (tenant_id, book_id, module_code, doc_type, deleted_at),
    KEY idx_recycle_expire (expire_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='单据草稿回收站索引(仅DRAFT)';

-- 2) 其他入库单头（S0最小单据骨架 + S4正式业务单，示范全套统一单据头列族）
CREATE TABLE inv_other_in (
    id                BIGINT        NOT NULL,
    tenant_id         BIGINT        NOT NULL,
    book_id           BIGINT        NOT NULL,
    doc_no            VARCHAR(64)   NOT NULL,
    biz_date          DATE          NOT NULL,
    warehouse_id      BIGINT        NOT NULL,
    reason_enum_code  VARCHAR(64)   NOT NULL COMMENT '枚举 OTHER_IN_REASON 如 赠品/盘盈',
    handler_id        BIGINT        NULL COMMENT '经手人',
    total_qty         DECIMAL(18,4) NOT NULL DEFAULT 0.0000,
    total_amount      DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    status            VARCHAR(16)   NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PENDING_AUDIT/POSTED/REVERSED',
    template_version  INT           NOT NULL DEFAULT 1,
    remark            VARCHAR(500)  NULL,
    ext_json          JSON          NULL COMMENT '单据表头自定义字段快照',
    submitted_by      BIGINT        NULL,
    submitted_at      DATETIME(3)   NULL,
    posted_by         BIGINT        NULL,
    posted_at         DATETIME(3)   NULL,
    deleted_at        DATETIME(3)   NULL COMMENT '仅DRAFT进回收站非空; POSTED强制为NULL',
    version           INT           NOT NULL DEFAULT 0,
    created_by        BIGINT        NOT NULL,
    created_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by        BIGINT        NULL,
    updated_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_other_in_no (tenant_id, book_id, doc_no),
    KEY idx_other_in_date_status (tenant_id, book_id, biz_date, status, deleted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='其他入库单头';

-- 3) 其他入库单明细行
CREATE TABLE inv_other_in_line (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    doc_id          BIGINT        NOT NULL,
    line_no         INT           NOT NULL,
    warehouse_id    BIGINT        NOT NULL COMMENT '支持单仓继承表头或明细仓',
    sku_id          BIGINT        NOT NULL,
    unit_id         BIGINT        NOT NULL,
    qty             DECIMAL(18,4) NOT NULL,
    unit_cost       DECIMAL(18,6) NOT NULL,
    amount          DECIMAL(18,2) NOT NULL COMMENT '=round2(qty*unit_cost)',
    remark          VARCHAR(255)  NULL,
    ext_json        JSON          NULL COMMENT '表体自定义字段快照',
    PRIMARY KEY (id),
    UNIQUE KEY uk_other_in_line (tenant_id, book_id, doc_id, line_no),
    KEY idx_other_in_sku (tenant_id, book_id, sku_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='其他入库单明细';
