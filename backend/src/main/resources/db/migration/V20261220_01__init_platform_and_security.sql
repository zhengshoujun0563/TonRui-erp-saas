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
