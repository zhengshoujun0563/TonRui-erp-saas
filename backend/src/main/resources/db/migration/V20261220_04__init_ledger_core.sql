-- 1) 库存余额表（按 账套×仓库×商品；过账行锁按 warehouse_id ASC, sku_id ASC）
CREATE TABLE inv_stock_balance (
    id                  BIGINT        NOT NULL,
    tenant_id           BIGINT        NOT NULL,
    book_id             BIGINT        NOT NULL,
    warehouse_id        BIGINT        NOT NULL,
    sku_id              BIGINT        NOT NULL,
    on_hand_qty         DECIMAL(18,4) NOT NULL DEFAULT 0.0000 COMMENT '现存量(禁负)',
    total_cost          DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '库存结存成本总额',
    avg_unit_cost       DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '移动加权单位成本',
    in_transit_qty      DECIMAL(18,4) NOT NULL DEFAULT 0.0000 COMMENT '采购在途量',
    reserved_qty        DECIMAL(18,4) NOT NULL DEFAULT 0.0000 COMMENT '销售订单占用量',
    last_in_unit_cost   DECIMAL(18,6) NOT NULL DEFAULT 0.000000 COMMENT '最近一次入库成本(零成本出库兜底)',
    cost_abnormal_flag  TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '1=存在qty=0成本!=0或负结存成本需调整',
    version             INT           NOT NULL DEFAULT 0,
    updated_at          DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock_wh_sku (tenant_id, book_id, warehouse_id, sku_id),
    KEY idx_stock_sku (tenant_id, book_id, sku_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='库存实时余额与移动加权成本';

-- 2) 库存不可变流水表（只追加，支撑收发存与反审核后续出库检查）
CREATE TABLE inv_stock_ledger (
    id                BIGINT        NOT NULL,
    tenant_id         BIGINT        NOT NULL,
    book_id           BIGINT        NOT NULL,
    biz_date          DATE          NOT NULL,
    warehouse_id      BIGINT        NOT NULL,
    sku_id            BIGINT        NOT NULL,
    doc_type          VARCHAR(32)   NOT NULL COMMENT 'INIT/PUR_RECEIPT/PUR_RETURN/SAL_DELIVERY/SAL_RETURN/INV_TRANSFER_OUT/INV_TRANSFER_IN/INV_OTHER_IN/INV_OTHER_OUT/INV_STOCKTAKE/INV_COST_ADJ',
    doc_id            BIGINT        NOT NULL,
    doc_no            VARCHAR(64)   NOT NULL,
    doc_line_id       BIGINT        NOT NULL DEFAULT 0,
    direction         VARCHAR(8)    NOT NULL COMMENT 'IN/OUT/ADJ',
    qty_delta         DECIMAL(18,4) NOT NULL COMMENT '入库正/出库负/成本调整0',
    unit_cost         DECIMAL(18,6) NOT NULL,
    cost_delta        DECIMAL(18,2) NOT NULL COMMENT '成本变动额(入正/出负)',
    after_qty         DECIMAL(18,4) NOT NULL,
    after_total_cost  DECIMAL(18,2) NOT NULL,
    after_avg_cost    DECIMAL(18,6) NOT NULL,
    created_by        BIGINT        NOT NULL,
    created_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_ledger_wh_sku_time (tenant_id, book_id, warehouse_id, sku_id, created_at),
    KEY idx_ledger_biz_date (tenant_id, book_id, biz_date, warehouse_id, sku_id),
    KEY idx_ledger_doc (tenant_id, book_id, doc_type, doc_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='不可变库存成本流水(Append-Only)';

-- 3) 往来单位汇总余额表（按 partner_id ASC 行锁）
CREATE TABLE fin_partner_balance (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    partner_id      BIGINT        NOT NULL,
    ar_balance      DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '应收余额',
    pre_ar_balance  DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '预收余额',
    ap_balance      DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '应付余额',
    pre_ap_balance  DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '预付余额',
    version         INT           NOT NULL DEFAULT 0,
    updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_partner_bal (tenant_id, book_id, partner_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='往来单位实时余额';

-- 4) 应收/应付立账单（含期初 INIT-AR / INIT-AP，供收付款按单部分核销）
CREATE TABLE fin_ar_ap_bill (
    id                BIGINT        NOT NULL,
    tenant_id         BIGINT        NOT NULL,
    book_id           BIGINT        NOT NULL,
    bill_no           VARCHAR(64)   NOT NULL,
    bill_type         VARCHAR(8)    NOT NULL COMMENT 'AR=应收, AP=应付',
    partner_id        BIGINT        NOT NULL,
    source_doc_type   VARCHAR(32)   NOT NULL COMMENT 'INIT/PUR_RECEIPT/SAL_DELIVERY/FIN_AR_AP_ADJ',
    source_doc_id     BIGINT        NOT NULL,
    source_doc_no     VARCHAR(64)   NOT NULL,
    biz_date          DATE          NOT NULL,
    due_date          DATE          NULL,
    original_amount   DECIMAL(18,2) NOT NULL COMMENT '原始立账额',
    return_adj_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '退货/折让冲减额(负或正按净额算)',
    net_amount        DECIMAL(18,2) NOT NULL COMMENT '单据净额(=original+return_adj)',
    written_off_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '已核销额(<=net_amount)',
    unsettled_amount  DECIMAL(18,2) NOT NULL COMMENT '未核销余额(=net-written_off)',
    status            VARCHAR(16)   NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/PARTIAL/SETTLED',
    version           INT           NOT NULL DEFAULT 0,
    created_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ar_ap_bill_no (tenant_id, book_id, bill_no),
    KEY idx_ar_ap_partner_open (tenant_id, book_id, partner_id, bill_type, status),
    KEY idx_ar_ap_source (tenant_id, book_id, source_doc_type, source_doc_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='应收应付明细立账单';

-- 5) 资金账户实时余额表（按 account_id ASC 行锁）
CREATE TABLE fin_account_balance (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    account_id      BIGINT        NOT NULL,
    balance         DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    version         INT           NOT NULL DEFAULT 0,
    updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_acct_bal (tenant_id, book_id, account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资金账户实时余额';

-- 6) 现金银行不可变资金流水（只追加）
CREATE TABLE fin_cash_ledger (
    id              BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    book_id         BIGINT        NOT NULL,
    biz_date        DATE          NOT NULL,
    account_id      BIGINT        NOT NULL,
    partner_id      BIGINT        NULL,
    doc_type        VARCHAR(32)   NOT NULL COMMENT 'INIT/FIN_RECEIPT/FIN_PAYMENT',
    doc_id          BIGINT        NOT NULL,
    doc_no          VARCHAR(64)   NOT NULL,
    direction       VARCHAR(8)    NOT NULL COMMENT 'IN/OUT',
    amount_delta    DECIMAL(18,2) NOT NULL COMMENT '流入正/流出负',
    after_balance   DECIMAL(18,2) NOT NULL,
    remark          VARCHAR(255)  NULL,
    created_by      BIGINT        NOT NULL,
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_cash_acct_date (tenant_id, book_id, account_id, biz_date, created_at),
    KEY idx_cash_doc (tenant_id, book_id, doc_type, doc_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='不可变现金银行流水(Append-Only)';
