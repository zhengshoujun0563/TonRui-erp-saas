# 05. S0 + S1 详细数据模型与 Flyway DDL 蓝图（MySQL 8.4）

> **定位**：作为 S0（步行骨架）与 S1（基础档案、系统管理核心、三类期初正式启用、草稿回收站）的**数据库唯一事实源（SSOT）**，严格遵循 `01-technical-standards.md`、`03-system-management.md`、`04-trade-workflows.md` 与 `ADR-001 ~ ADR-005`。  
> **阶段边界**：本文件为 Flyway DDL 设计契约，待 PO 确认后直接拆分为 `backend/src/main/resources/db/migration/V*.sql` 执行。

---

## 1. 全局建表硬约束（逐表核验基线）

1. **存储引擎与字符集**：全部 `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci`。
2. **主键策略**：全部 `id BIGINT NOT NULL`（应用层雪花 ID），**禁用 `AUTO_INCREMENT`**。
3. **双边界多租户隔离（ADR-002）**：
   - 平台元表（`plt_tenant`、`plt_user`）：不挂 `book_id`；在 MyBatis-Plus `TenantLineInnerInterceptor` 显式配置 `ignoreTable`。
   - 租户级表（`sys_tenant_member`、`sys_tenant_option`、`sys_login_time_rule`）：含 `tenant_id BIGINT NOT NULL`，不挂 `book_id`。
   - 账套业务表（其余全部 `sys_*` / `mst_*` / `doc_*` / `inv_*` / `fin_*`）：**强制含 `tenant_id BIGINT NOT NULL` 与 `book_id BIGINT NOT NULL`**，所有唯一键与高频查询索引**以 `(tenant_id, book_id, ...)` 为最左前缀**。
4. **数值精度（禁止 `FLOAT` / `DOUBLE`）**：
   - 数量：`DECIMAL(18,4)`
   - 单价 / 移动加权单位成本：`DECIMAL(18,6)`
   - 金额（成本/往来/资金）：`DECIMAL(18,2)`
   - 税率 / 折扣率：`DECIMAL(8,6)`（如 `0.130000` 表示 13%）
5. **日期与时间戳**：
   - 业务日期 `biz_date`：`DATE`（ISO `YYYY-MM-DD`，无时区偏移）
   - 审计时间：`DATETIME(3)`（统一 UTC 存储）
6. **删除红线**：
   - **账本与日志表**（`inv_stock_ledger`、`fin_ar_ap_bill`、`fin_cash_ledger`、`sys_audit_log`、`sys_period_lock`）：**只追加（Append-Only），无 `deleted_at` 列，禁止 `DELETE`**。
   - **基础档案表**（`mst_*`、`sys_enum_value`）：通过 `status`（`ENABLED` / `DISABLED`）停用，已有引用禁物理删。
   - **单据头表**：仅 `DRAFT` 允许置 `deleted_at` 进入草稿回收站（保留 180 天）；`POSTED` / `REVERSED` 严禁置 `deleted_at`。

---

## 2. Flyway 迁移脚本拆分路线（S0 → S1）

| 迁移版本 | 所属切片 | 包含表 | 验收目标 |
|---|---|---|---|
| `V20261220_01__init_platform_and_security.sql` | **S0** | `plt_tenant`, `plt_user`, `sys_tenant_member`, `sys_book`, `sys_role`, `sys_role_permission`, `sys_member_role`, `sys_member_data_scope`, `sys_member_field_perm`, `sys_login_time_rule`, `sys_idempotency_key`, `sys_audit_log` | 双租户登录、RBAC + 四维权限、幂等与只追加审计 |
| `V20261220_02__init_system_config.sql` | **S0 / S1** | `sys_tenant_option`, `sys_book_option`, `sys_audit_setting`, `sys_doc_template`, `sys_doc_template_field`, `sys_code_rule`, `sys_code_sequence`, `sys_enum_type`, `sys_enum_value`, `sys_custom_field`, `sys_period_lock` | §1.5 六条配置驱动链路元数据全落库 |
| `V20261220_03__init_master_data.sql` | **S0 / S1** | `mst_department`, `mst_employee`, `mst_warehouse`, `mst_unit`, `mst_sku_category`, `mst_sku`, `mst_partner_category`, `mst_partner`, `mst_settlement_method`, `mst_account` | S0 跑通 `mst_sku`，S1 全量档案就绪 |
| `V20261220_04__init_ledger_core.sql` | **S1** | `inv_stock_balance`, `inv_stock_ledger`, `fin_partner_balance`, `fin_ar_ap_bill`, `fin_account_balance`, `fin_cash_ledger` | 支撑 S1 期初「正式启用」直接落真实账本（T0 平账） |
| `V20261220_05__init_opening_balance.sql` | **S1** | `sys_init_inventory`, `sys_init_partner`, `sys_init_cash` | 三类期初草稿录入、Excel 导入预校验与试算汇总 |
| `V20261220_06__init_doc_skeleton_and_recycle.sql` | **S0 / S1** | `doc_recycle_index`, `inv_other_in`, `inv_other_in_line` | S0 零浪费首张真实单据（其他入库单）+ 统一草稿回收站索引 |

> **MyBatis-Plus `TenantLineInnerInterceptor` 显式忽略表清单**：仅 `plt_tenant`、`plt_user`、`flyway_schema_history`。其余所有表均强制拦截注入 `tenant_id`；`book_id` 由服务层 + `MetaObjectHandler` + SQL 显式条件保证。

---

## 3. DDL 详细定义

### 3.1 平台、租户与四维权限（`V20261220_01`｜S0）

```sql
-- 1) 平台租户表（SaaS 平台运营层）
CREATE TABLE plt_tenant (
    id              BIGINT       NOT NULL COMMENT '租户ID(雪花)',
    tenant_code     VARCHAR(32)  NOT NULL COMMENT '租户唯一编码',
    tenant_name     VARCHAR(128) NOT NULL COMMENT '企业名称',
    taxpayer_type   VARCHAR(16)  NOT NULL DEFAULT 'GENERAL' COMMENT 'GENERAL=一般纳税人, SMALL=小规模',
    plan_code       VARCHAR(32)  NOT NULL DEFAULT 'STANDARD' COMMENT '套餐编码',
    max_seats       INT          NOT NULL DEFAULT 10 COMMENT '购买标准席位上限',
    expire_at       DATETIME(3)  NOT NULL COMMENT '服务到期时间(UTC)',
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED/EXPIRED',
    version         INT          NOT NULL DEFAULT 0,
    created_by      BIGINT       NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_plt_tenant_code (tenant_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SaaS企业租户';

-- 2) 平台账号表（支持跨租户归属，由 sys_tenant_member 隔离授权）
CREATE TABLE plt_user (
    id                  BIGINT       NOT NULL,
    username            VARCHAR(64)  NOT NULL COMMENT '登录账号(手机号/邮箱)',
    mobile              VARCHAR(20)  NULL,
    display_name        VARCHAR(64)  NOT NULL,
    password_hash       VARCHAR(128) NOT NULL COMMENT 'BCrypt/Argon2哈希',
    failed_login_count  INT          NOT NULL DEFAULT 0,
    locked_until        DATETIME(3)  NULL COMMENT '连续输错5次锁定15分钟',
    status              VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    version             INT          NOT NULL DEFAULT 0,
    created_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_plt_user_username (username),
    KEY idx_plt_user_mobile (mobile)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='平台用户账号';

-- 3) 企业成员关系表（租户级边界）
CREATE TABLE sys_tenant_member (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    user_id         BIGINT      NOT NULL,
    employee_id     BIGINT      NULL COMMENT '关联部门员工档案 mst_employee.id',
    seat_type       VARCHAR(16) NOT NULL DEFAULT 'STANDARD' COMMENT 'STANDARD=标准用户',
    is_owner        TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '是否企业创始人/不可撤销最后老板',
    status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/DISABLED',
    version         INT         NOT NULL DEFAULT 0,
    created_by      BIGINT      NULL,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT      NULL,
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_user (tenant_id, user_id),
    KEY idx_member_employee (tenant_id, employee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='企业租户成员';

-- 4) 业务账套表（首版1租户1默认账套，全库保留 book_id）
CREATE TABLE sys_book (
    id                BIGINT       NOT NULL COMMENT '账套ID(book_id)',
    tenant_id         BIGINT       NOT NULL,
    book_code         VARCHAR(32)  NOT NULL,
    book_name         VARCHAR(128) NOT NULL,
    init_status       VARCHAR(16)  NOT NULL DEFAULT 'UNINITIALIZED' COMMENT 'UNINITIALIZED/DRAFT_INIT/ENABLED',
    init_cutoff_date  DATE         NULL COMMENT '期初截止日(如2026-11-30, 次日起记账)',
    book_start_date   DATE         NULL COMMENT '开账日(=init_cutoff_date+1天, 如2026-12-01)',
    locked_until_date DATE         NULL COMMENT '当前业务锁账水位线(启用期初默认=init_cutoff_date)',
    enabled_at        DATETIME(3)  NULL COMMENT '正式启用时间',
    enabled_by        BIGINT       NULL,
    status            VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    version           INT          NOT NULL DEFAULT 0,
    created_by        BIGINT       NULL,
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by        BIGINT       NULL,
    updated_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_book_code (tenant_id, book_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务账套';

-- 5) 角色表（预置：BOSS老板[不可改]/SALES销售/WAREHOUSE库管/FINANCE财务/PURCHASE采购/AUDITOR只读审计）
CREATE TABLE sys_role (
    id              BIGINT       NOT NULL,
    tenant_id       BIGINT       NOT NULL,
    book_id         BIGINT       NOT NULL,
    role_code       VARCHAR(32)  NOT NULL,
    role_name       VARCHAR(64)  NOT NULL,
    is_preset       TINYINT(1)   NOT NULL DEFAULT 0,
    is_immutable    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '1=老板角色最高权限不可修改',
    status          VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    version         INT          NOT NULL DEFAULT 0,
    created_by      BIGINT       NULL,
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_by      BIGINT       NULL,
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (tenant_id, book_id, role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账套角色';

-- 6) 角色-功能权限码（维度一：功能权限）
CREATE TABLE sys_role_permission (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    role_id         BIGINT      NOT NULL,
    perm_code       VARCHAR(64) NOT NULL COMMENT '格式 模块:资源:动作 如 purchase:receipt:post',
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (tenant_id, book_id, role_id, perm_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色功能权限';

-- 7) 成员-角色关联
CREATE TABLE sys_member_role (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    member_id       BIGINT      NOT NULL,
    role_id         BIGINT      NOT NULL,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_role (tenant_id, book_id, member_id, role_id),
    KEY idx_role_member (tenant_id, book_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='成员角色绑定';

-- 8) 数据权限范围（维度二+三：基础数据范围 & 业务单据范围，支持按角色或按用户覆盖）
CREATE TABLE sys_member_data_scope (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    subject_type    VARCHAR(16) NOT NULL COMMENT 'ROLE/MEMBER',
    subject_id      BIGINT      NOT NULL COMMENT 'role_id 或 member_id',
    resource_type   VARCHAR(32) NOT NULL COMMENT 'WAREHOUSE/DEPARTMENT/SALESMAN/PARTNER/DOCUMENT',
    scope_mode      VARCHAR(16) NOT NULL COMMENT 'ALL/SELF_ONLY/DEPT_ONLY/SPECIFIED',
    target_ids_json JSON        NULL COMMENT 'SPECIFIED时授权ID列表',
    version         INT         NOT NULL DEFAULT 0,
    updated_by      BIGINT      NULL,
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_data_scope (tenant_id, book_id, subject_type, subject_id, resource_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据范围权限';

-- 9) 敏感字段权限（维度四：字段脱敏，优先级绝对高于单据模板显示）
CREATE TABLE sys_member_field_perm (
    id              BIGINT      NOT NULL,
    tenant_id       BIGINT      NOT NULL,
    book_id         BIGINT      NOT NULL,
    subject_type    VARCHAR(16) NOT NULL COMMENT 'ROLE/MEMBER',
    subject_id      BIGINT      NOT NULL,
    field_group     VARCHAR(32) NOT NULL COMMENT 'PURCHASE_PRICE/INVENTORY_COST/GROSS_PROFIT/CONTACT_MOBILE',
    can_view        TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '0=脱敏显示*或null, 1=明文可见',
    updated_by      BIGINT      NULL,
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_field_perm (tenant_id, book_id, subject_type, subject_id, field_group)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='敏感字段可见权限';

-- 10) 安全登录时间窗策略（SYS-09）
CREATE TABLE sys_login_time_rule (
    id                  BIGINT      NOT NULL,
    tenant_id           BIGINT      NOT NULL,
    enabled             TINYINT(1)  NOT NULL DEFAULT 0,
    weekdays_mask       VARCHAR(32) NOT NULL DEFAULT '1,2,3,4,5,6,7' COMMENT '允许星期',
    start_time          CHAR(5)     NOT NULL DEFAULT '00:00' COMMENT 'HH:mm',
    end_time            CHAR(5)     NOT NULL DEFAULT '23:59' COMMENT 'HH:mm',
    apply_mode          VARCHAR(16) NOT NULL DEFAULT 'ALL' COMMENT 'ALL/SELECTED/EXCEPT',
    member_ids_json     JSON        NULL,
    session_timeout_min INT         NOT NULL DEFAULT 120,
    version             INT         NOT NULL DEFAULT 0,
    updated_by          BIGINT      NULL,
    updated_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_login_rule (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='安全登录时间与会话策略';

-- 11) 接口幂等防重记录表（单据过账/反审核/冲销/期初启用强制使用）
CREATE TABLE sys_idempotency_key (
    id                BIGINT       NOT NULL,
    tenant_id         BIGINT       NOT NULL,
    book_id           BIGINT       NOT NULL,
    idempotency_key   VARCHAR(64)  NOT NULL COMMENT '请求头Idempotency-Key(UUID)',
    endpoint          VARCHAR(128) NOT NULL,
    request_hash      CHAR(64)     NOT NULL COMMENT 'SHA-256请求体摘要',
    status            VARCHAR(16)  NOT NULL COMMENT 'PROCESSING/SUCCEEDED/FAILED',
    http_status       INT          NULL,
    response_json     JSON         NULL,
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    expire_at         DATETIME(3)  NOT NULL COMMENT '默认保留7天',
    PRIMARY KEY (id),
    UNIQUE KEY uk_idem_key (tenant_id, book_id, idempotency_key),
    KEY idx_idem_expire (expire_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='接口幂等防重表';

-- 12) 系统操作审计日志（SYS-32｜严格只追加，无删除接口）
CREATE TABLE sys_audit_log (
    id                    BIGINT       NOT NULL,
    tenant_id             BIGINT       NOT NULL,
    book_id               BIGINT       NOT NULL DEFAULT 0 COMMENT '租户级登录事件填0',
    trace_id              VARCHAR(64)  NOT NULL,
    module_code           VARCHAR(32)  NOT NULL COMMENT 'AUTH/SYSTEM/MASTER/PURCHASE/SALES/INVENTORY/FINANCE',
    action_code           VARCHAR(64)  NOT NULL COMMENT '如 DOC_POST/PERIOD_UNLOCK/ROLE_UPDATE/AUTH_403',
    resource_type         VARCHAR(32)  NOT NULL,
    resource_id           BIGINT       NULL,
    resource_no           VARCHAR(64)  NULL,
    biz_date              DATE         NULL,
    operator_id           BIGINT       NOT NULL,
    operator_name         VARCHAR(64)  NOT NULL,
    operator_mobile       VARCHAR(20)  NULL,
    client_ip             VARCHAR(64)  NULL,
    client_device         VARCHAR(128) NULL,
    summary               VARCHAR(255) NOT NULL,
    before_snapshot_json  JSON         NULL,
    after_snapshot_json   JSON         NULL,
    created_at            DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_audit_time (tenant_id, book_id, created_at),
    KEY idx_audit_resource (tenant_id, book_id, resource_type, resource_no),
    KEY idx_audit_operator (tenant_id, book_id, operator_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='不可篡改操作审计日志';
```

---

### 3.2 系统配置驱动元数据（`V20261220_02`｜对应 `03` §1.5 L1~L6）

```sql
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
```

---

### 3.3 基础主数据档案（`V20261220_03`｜`Master` 上下文）

```sql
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
```

---

### 3.4 核心账本目标表（`V20261220_04`｜S1 期初正式启用原子落账）

```sql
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
```

---

### 3.5 三类期初初始化草稿表（`V20261220_05`｜`SYS-26/27/28`）

> 启用前自由增删改与 Excel 导入；账套状态变为 `ENABLED` 后，所有写接口返回 `422 ERR_BOOK_ALREADY_ENABLED`。

```sql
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
```

---

### 3.6 统一单据骨架、草稿回收站与 S0 首张真实单据（`V20261220_06`）

> **零浪费设计**：S0 步行骨架不写一次性假单据，直接落地真实的「其他入库单（`INV-02`）」与「统一草稿回收站索引（`SYS-34`）」，后续 S2~S4 的采购/销售/调拨/收付款单完全复用同一状态机列族与回收站机制。

```sql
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
```

---

## 4. 新租户开通默认初始化种子清单（Tenant Provisioning Seed）

平台调用 `POST /api/v1/platform/tenants` 开通企业租户时，在单个事务内自动生成：
1. 1 条 `sys_book`（`init_status = 'UNINITIALIZED'`）；
2. 6 个预置角色：`BOSS`（`is_immutable=1`）、`SALES`、`WAREHOUSE`、`FINANCE`、`PURCHASE`、`AUDITOR`，并将创始账号绑定 `BOSS`；
3. `sys_book_option` 默认选项（完整对齐 `03` §2.2(1) 首版默认值，包含 `costing_method=MOVING_AVG`、`allow_negative_stock=false`、`partial_detail_perm_mode=DENY_DETAIL`、`tax_enabled=true`）；
4. `sys_audit_setting` 默认审核矩阵（进货/销货/退货/调拨/盘点/其他出入库/成本调整/收付款默认 `audit_enabled=1`）；
5. `sys_code_rule` 默认编码规则（如 `GRN/PS`、`SD/SA`、`OI`、`SKU`、`CUS`、`SUP`、`WH`，`auto_fill_gap=0`）；
6. `sys_enum_type` & `sys_enum_value` 预置枚举（`PAYMENT_TERM`：现结/月结30天；`CUSTOMER_LEVEL`：A/B/C；`OTHER_IN_REASON`：赠品/盘盈/其他；`OTHER_OUT_REASON`：报损/样品/领用/盘亏）；
7. 1 条默认商品分类（`00 未分类`）、1 条默认往来分类、常用计量单位（件/袋/箱/公斤）与默认结算方式（现金/银行转账/微信/支付宝）。
