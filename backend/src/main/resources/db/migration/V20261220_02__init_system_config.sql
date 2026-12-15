-- 1) 租户级选项（安全脱敏等）
CREATE TABLE sys_tenant_option (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    option_group    VARCHAR(32)  NOT NULL COMMENT 'SECURITY/GENERAL',
    option_key      VARCHAR(64)  NOT NULL,
    option_value    VARCHAR(255) NOT NULL,
    version         INT          NOT NULL DEFAULT 0,
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_opt (tenant_id, option_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户级系统选项';

-- 2) 账套级选项（SYS-01 七大分组；带冻结锁保护）
CREATE TABLE sys_book_option (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    option_group    VARCHAR(32)  NOT NULL COMMENT 'MARKETING/PURCHASE/SALES/INVENTORY/FINANCE/GENERAL/SECURITY',
    option_key      VARCHAR(64)  NOT NULL COMMENT '如 costing_method, allow_negative_stock, partial_detail_perm_mode',
    option_value    VARCHAR(512) NOT NULL COMMENT '标量或JSON字符串(如可用量因子数组)',
    is_frozen       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1=账套启用/填单后锁定只读',
    freeze_trigger  VARCHAR(32)  NOT NULL DEFAULT 'NONE' COMMENT 'NONE/AFTER_INIT/AFTER_FIRST_DOC/ALWAYS_LOCKED',
    version         INT          NOT NULL DEFAULT 0,
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_book_opt (tenant_id, book_id, option_key),
    KEY idx_book_opt_group (tenant_id, book_id, option_group)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账套级业务选项';

-- 3) 审核设置（SYS-02：按单据类型独立开关；关审须校验无 PENDING_AUDIT）
CREATE TABLE sys_audit_setting (
    id                BIGINT      NOT NULL,
    tenant_id         BIGINT      NOT NULL,
    book_id           BIGINT      NOT NULL,
    module_code       VARCHAR(32) NOT NULL COMMENT 'PURCHASE/SALES/INVENTORY/FINANCE',
    doc_type          VARCHAR(32) NOT NULL COMMENT 'PO/PUR_RECEIPT/PUR_RETURN/SO/SAL_DELIVERY/SAL_RETURN/INV_TRANSFER/INV_STOCKTAKE/INV_OTHER_IN/INV_OTHER_OUT/INV_COST_ADJ/FIN_RECEIPT/FIN_PAYMENT/FIN_WRITEOFF/FIN_AR_AP_ADJ',
    audit_enabled     TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '1=开启审核, 0=提交即生效',
    is_system_locked  TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '1=系统强制审核不可取消',
    version           INT         NOT NULL DEFAULT 0,
    updated_by        BIGINT      NULL,
    updated_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_audit_doc_type (tenant_id, book_id, doc_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='按单据审核开关设置';

-- 4) 单据模板版本头（SYS-10｜链路L1）
CREATE TABLE sys_doc_template (
    id                BIGINT      NOT NULL,
    tenant_id         BIGINT      NOT NULL,
    book_id           BIGINT      NOT NULL,
    doc_type          VARCHAR(32) NOT NULL,
    template_version  INT         NOT NULL DEFAULT 1 COMMENT '每次保存递增，历史单据按版本/ext_json兼容',
    is_active         TINYINT(1)  NOT NULL DEFAULT 1,
    memory_config_json JSON       NULL COMMENT '表头字段记忆与表体汇总设置',
    created_by        BIGINT      NULL,
    created_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tpl_ver (tenant_id, book_id, doc_type, template_version),
    KEY idx_tpl_active (tenant_id, book_id, doc_type, is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='单据模板主表(版本化)';

-- 5) 单据模板字段配置明细（对齐好生意表头/表体/表尾列）
CREATE TABLE sys_doc_template_field (
    id                  BIGINT       NOT NULL,
    tenant_id           BIGINT       NOT NULL,
    book_id             BIGINT       NOT NULL,
    template_id         BIGINT       NOT NULL,
    section             VARCHAR(16)  NOT NULL COMMENT 'HEADER/BODY/FOOTER',
    field_key           VARCHAR(64)  NOT NULL COMMENT '标准列名或 custom_xxx',
    base_label          VARCHAR(64)  NOT NULL COMMENT '系统原始列名',
    display_name        VARCHAR(64)  NOT NULL COMMENT '显示名称',
    print_name          VARCHAR(64)  NOT NULL COMMENT '打印名称',
    default_value       VARCHAR(255) NULL,
    data_type           VARCHAR(16)  NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT/DECIMAL/DATE/ENUM/REF',
    enum_type_code      VARCHAR(64)  NULL COMMENT 'data_type=ENUM时绑定sys_enum_type',
    is_custom           TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '每单每区<=10个自定义字段',
    is_core             TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1=核心账务字段禁关显示/禁关必录',
    is_system_readonly  TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1=系统回写字段禁关只读',
    visible             TINYINT(1)   NOT NULL DEFAULT 1,
    required            TINYINT(1)   NOT NULL DEFAULT 0,
    readonly            TINYINT(1)   NOT NULL DEFAULT 0,
    col_width           INT          NULL COMMENT '表体列宽(px)',
    show_sum            TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '表体是否合计',
    sort_order          INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tpl_field (tenant_id, book_id, template_id, section, field_key),
    KEY idx_tpl_sort (tenant_id, book_id, template_id, section, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='单据模板字段明细';

-- 6) 编码规则表（SYS-19 单据编码 + SYS-20 档案编码｜链路L2/L3）
CREATE TABLE sys_code_rule (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    target_category VARCHAR(16) NOT NULL COMMENT 'DOCUMENT/MASTER',
    target_type     VARCHAR(32) NOT NULL COMMENT '如 PUR_RECEIPT / SAL_DELIVERY / SKU / PARTNER / WAREHOUSE',
    coding_mode     VARCHAR(16) NOT NULL DEFAULT 'AUTO' COMMENT 'AUTO/MANUAL/MINIMAL(仅档案极简)',
    prefix1_type    VARCHAR(16) NOT NULL DEFAULT 'FIXED' COMMENT 'FIXED/DATE/DEPT/SALESMAN/EMPTY',
    prefix1_val     VARCHAR(16) NULL COMMENT '如 PS/SA/ID/SKU',
    prefix2_type    VARCHAR(16) NOT NULL DEFAULT 'DATE',
    prefix2_val     VARCHAR(16) NULL COMMENT 'YYYYMMDD/YYYYMM',
    prefix3_type    VARCHAR(16) NOT NULL DEFAULT 'EMPTY',
    prefix3_val     VARCHAR(16) NULL,
    seq_length      INT         NOT NULL DEFAULT 4 COMMENT '流水位数(3~6)',
    seq_start       INT         NOT NULL DEFAULT 1,
    reset_cycle     VARCHAR(16) NOT NULL DEFAULT 'DAY' COMMENT 'DAY/MONTH/NEVER',
    sep_char        VARCHAR(4)  NOT NULL DEFAULT '-' COMMENT '无/-/.' ,
    auto_fill_gap   TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '首版固定0关闭补空号(防回收站恢复撞号)',
    version         INT         NOT NULL DEFAULT 0,
    updated_by      BIGINT      NULL,
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_code_rule (tenant_id, book_id, target_category, target_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='单据与档案编码规则';

-- 7) 编码序列表（行锁 SELECT ... FOR UPDATE 并发防重）
CREATE TABLE sys_code_sequence (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    rule_code       VARCHAR(64) NOT NULL COMMENT '{target_category}:{target_type}',
    period_key      VARCHAR(32) NOT NULL COMMENT '如 20261215 / 202612 / ALL',
    current_val     BIGINT      NOT NULL DEFAULT 0,
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_code_seq (tenant_id, book_id, rule_code, period_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='编码并发递增序列';

-- 8) 枚举类型定义（SYS-22｜链路L4）
CREATE TABLE sys_enum_type (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    type_code       VARCHAR(64)  NOT NULL COMMENT '如 PAYMENT_TERM/CUSTOMER_LEVEL/OTHER_IN_REASON/OTHER_OUT_REASON',
    type_name       VARCHAR(64)  NOT NULL,
    is_preset       TINYINT(1)   NOT NULL DEFAULT 1,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_enum_type (tenant_id, book_id, type_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='枚举类型目录';

-- 9) 枚举值明细（已被引用仅可停用，禁物理删）
CREATE TABLE sys_enum_value (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    type_code       VARCHAR(64)  NOT NULL,
    item_code       VARCHAR(64)  NOT NULL,
    item_name       VARCHAR(64)  NOT NULL,
    sort_order      INT          NOT NULL DEFAULT 0,
    is_preset       TINYINT(1)   NOT NULL DEFAULT 0,
    status          VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
    version         INT          NOT NULL DEFAULT 0,
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_enum_item (tenant_id, book_id, type_code, item_code),
    KEY idx_enum_sort (tenant_id, book_id, type_code, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='枚举值字典';

-- 10) 档案自定义项元数据（SYS-21｜链路L5｜Should预留表）
CREATE TABLE sys_custom_field (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    entity_type     VARCHAR(32)  NOT NULL COMMENT 'SKU/PARTNER/PROJECT/EMPLOYEE',
    field_key       VARCHAR(64)  NOT NULL,
    field_label     VARCHAR(64)  NOT NULL,
    data_type       VARCHAR(16)  NOT NULL COMMENT 'TEXT/DECIMAL/DATE/ENUM',
    enum_type_code  VARCHAR(64)  NULL,
    required        TINYINT(1)   NOT NULL DEFAULT 0,
    is_used         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1=已产生业务数据禁止删除',
    status          VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
    sort_order      INT          NOT NULL DEFAULT 0,
    version         INT          NOT NULL DEFAULT 0,
    created_by      BIGINT       NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_custom_field (tenant_id, book_id, entity_type, field_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='档案自定义项元数据(每类<=60)';

-- 11) 期末锁账与反锁账历史（SYS-24/SYS-25｜只追加）
CREATE TABLE sys_period_lock (
    id                   BIGINT       NOT NULL,
    tenant_id            BIGINT       NOT NULL,
    book_id              BIGINT       NOT NULL,
    action_type          VARCHAR(16)  NOT NULL COMMENT 'DAY_LOCK/MONTH_LOCK/UNLOCK/INIT_LOCK',
    prev_locked_date     DATE         NULL,
    new_locked_date      DATE         NULL,
    auto_cost_adj_count  INT          NOT NULL DEFAULT 0 COMMENT '结账自动生成的尾差成本调整单数',
    reason               VARCHAR(255) NULL COMMENT 'UNLOCK时必填>=10字',
    operator_id          BIGINT       NOT NULL,
    operator_name        VARCHAR(64)  NOT NULL,
    created_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_period_lock_time (tenant_id, book_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='日结/月结锁账及解锁历史';
