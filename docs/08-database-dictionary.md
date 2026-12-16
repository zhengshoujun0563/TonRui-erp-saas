# 08. 生意通（ShengYiTong）数据库字典（实时现库版）

> **事实源说明**：本文档直接从 MySQL 8.4 `set_erp` 的 `information_schema` 提取生成，100% 同步当前已应用的全部 **9 份 Flyway 迁移脚本**（`V20261220_01` ~ `V20261221_09`）。  
> **统计概览**：共 **53 张物理业务表**（不含 `flyway_schema_history`），累计 **749 个字段**。  
> **配套导出**：同目录提供 [`08-database-dictionary.csv`](./08-database-dictionary.csv)（UTF-8 BOM，可直接用 Excel 打开按表/字段筛选）。

---

## 全局数据库设计约定

| 维度 | 强制规范 |
|---|---|
| 存储引擎与字符集 | 全库统一 `InnoDB` + `utf8mb4` / `utf8mb4_0900_ai_ci` |
| 主键策略 | 全部采用 `BIGINT` 应用层雪花 ID，**禁用自增主键** |
| 多租户双边界 | 业务表均携带 `(tenant_id, book_id)` 并作为唯一键及高频索引的最左前缀；平台表仅 `plt_tenant`、`plt_user` 忽略租户拦截 |
| 数值精度 | 数量 `DECIMAL(18,4)`；单价/加权成本 `DECIMAL(18,6)`；金额 `DECIMAL(18,2)`；税率/折扣 `DECIMAL(8,6)` |
| 日期与时间 | 业务日期 `DATE`（`YYYY-MM-DD`）；审计时间 `DATETIME(3)`（UTC） |
| 账本与审计红线 | `inv_stock_ledger`、`fin_ar_ap_bill`、`fin_cash_ledger`、`sys_audit_log`、`sys_period_lock` 只追加不删除 |

---

## 全库 53 张表总目录

### 一、平台租户与四维安全域（Platform & Security）（12 张）

> 多租户商业隔离、用户认证、RBAC 角色/功能/数据/字段四维权限、登录时段控制、幂等防重与只追加操作审计。

| 序号 | 表名 | 中文名称 / 用途 | 字段数 | 隔离级别 | 写入/删除策略 |
|---:|---|---|---:|---|---|
| 1 | [`plt_tenant`](#plt_tenant) | SaaS企业租户 | 13 | 平台全局（无 tenant_id） | 标准读写 |
| 2 | [`plt_user`](#plt_user) | 平台用户账号 | 11 | 平台全局（无 tenant_id） | 标准读写 |
| 3 | [`sys_audit_log`](#sys_audit_log) | 不可篡改操作审计日志 | 19 | 双边界（tenant_id + book_id） | 只追加（Append-Only，禁删改） |
| 4 | [`sys_book`](#sys_book) | 业务账套 | 16 | 租户级（tenant_id） | 标准读写 |
| 5 | [`sys_idempotency_key`](#sys_idempotency_key) | 接口幂等防重表 | 11 | 双边界（tenant_id + book_id） | 标准读写 |
| 6 | [`sys_login_time_rule`](#sys_login_time_rule) | 安全登录时间与会话策略 | 12 | 租户级（tenant_id） | 标准读写 |
| 7 | [`sys_member_data_scope`](#sys_member_data_scope) | 数据范围权限 | 11 | 双边界（tenant_id + book_id） | 标准读写 |
| 8 | [`sys_member_field_perm`](#sys_member_field_perm) | 敏感字段可见权限 | 9 | 双边界（tenant_id + book_id） | 标准读写 |
| 9 | [`sys_member_role`](#sys_member_role) | 成员角色绑定 | 6 | 双边界（tenant_id + book_id） | 标准读写 |
| 10 | [`sys_role`](#sys_role) | 账套角色 | 13 | 双边界（tenant_id + book_id） | 标准读写 |
| 11 | [`sys_role_permission`](#sys_role_permission) | 角色功能权限 | 6 | 双边界（tenant_id + book_id） | 标准读写 |
| 12 | [`sys_tenant_member`](#sys_tenant_member) | 企业租户成员 | 12 | 租户级（tenant_id） | 标准读写 |

### 二、系统管理与配置引擎域（System Configuration）（12 张）

> 租户/账套级选项参数、单据审核策略、单据/档案动态模板元数据（含布局/关联引用/自定义字段）、编码规则与行锁序列表、系统枚举档案、业务锁账。

| 序号 | 表名 | 中文名称 / 用途 | 字段数 | 隔离级别 | 写入/删除策略 |
|---:|---|---|---:|---|---|
| 1 | [`sys_audit_setting`](#sys_audit_setting) | 按单据审核开关设置 | 10 | 双边界（tenant_id + book_id） | 标准读写 |
| 2 | [`sys_book_option`](#sys_book_option) | 账套级业务选项 | 11 | 双边界（tenant_id + book_id） | 标准读写 |
| 3 | [`sys_code_rule`](#sys_code_rule) | 单据与档案编码规则 | 20 | 双边界（tenant_id + book_id） | 标准读写 |
| 4 | [`sys_code_sequence`](#sys_code_sequence) | 编码并发递增序列 | 7 | 双边界（tenant_id + book_id） | 标准读写 |
| 5 | [`sys_custom_field`](#sys_custom_field) | 档案自定义项元数据(每类<=60) | 21 | 双边界（tenant_id + book_id） | 标准读写 |
| 6 | [`sys_doc_template`](#sys_doc_template) | 单据模板主表(版本化) | 10 | 双边界（tenant_id + book_id） | 标准读写 |
| 7 | [`sys_doc_template_field`](#sys_doc_template_field) | 单据模板字段明细 | 26 | 双边界（tenant_id + book_id） | 标准读写 |
| 8 | [`sys_enum_type`](#sys_enum_type) | 枚举类型目录 | 7 | 双边界（tenant_id + book_id） | 标准读写 |
| 9 | [`sys_enum_value`](#sys_enum_value) | 枚举值字典 | 12 | 双边界（tenant_id + book_id） | 标准读写 |
| 10 | [`sys_period_lock`](#sys_period_lock) | 日结/月结锁账及解锁历史 | 11 | 双边界（tenant_id + book_id） | 只追加（Append-Only，禁删改） |
| 11 | [`sys_print_template`](#sys_print_template) | 单据打印模板配置 | 21 | 双边界（tenant_id + book_id） | 标准读写 |
| 12 | [`sys_tenant_option`](#sys_tenant_option) | 租户级系统选项 | 8 | 租户级（tenant_id） | 标准读写 |

### 三、基础档案主数据域（Master Data）（17 张）

> 部门/员工、仓库、计量单位、商品与分类/品牌、客户/供应商与分类/地区、往来单位商品编码、结算方式/资金账户、收入/费用类型、项目、物流网点。

| 序号 | 表名 | 中文名称 / 用途 | 字段数 | 隔离级别 | 写入/删除策略 |
|---:|---|---|---:|---|---|
| 1 | [`mst_account`](#mst_account) | 现金银行结算账户 | 18 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 2 | [`mst_brand`](#mst_brand) | 品牌档案 | 10 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 3 | [`mst_department`](#mst_department) | 部门档案 | 12 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 4 | [`mst_employee`](#mst_employee) | 员工档案 | 18 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 5 | [`mst_expense_type`](#mst_expense_type) | 费用类型档案 | 15 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 6 | [`mst_income_type`](#mst_income_type) | 收入类型档案 | 11 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 7 | [`mst_logistics_branch`](#mst_logistics_branch) | 物流快递网点档案 | 16 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 8 | [`mst_partner`](#mst_partner) | 客户/供应商往来单位 | 31 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 9 | [`mst_partner_category`](#mst_partner_category) | 往来单位分类 | 11 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 10 | [`mst_partner_sku_code`](#mst_partner_sku_code) | 往来单位商品编码对照 | 12 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 11 | [`mst_project`](#mst_project) | 项目档案 | 12 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 12 | [`mst_region`](#mst_region) | 地区档案 | 11 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 13 | [`mst_settlement_method`](#mst_settlement_method) | 结算方式 | 11 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 14 | [`mst_sku`](#mst_sku) | 商品主数据(SKU) | 34 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 15 | [`mst_sku_category`](#mst_sku_category) | 商品分类 | 11 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 16 | [`mst_unit`](#mst_unit) | 计量单位 | 13 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |
| 17 | [`mst_warehouse`](#mst_warehouse) | 仓库档案 | 20 | 双边界（tenant_id + book_id） | 停用代替删除（有引用禁删） |

### 四、期初建账初始化域（Opening Initialization）（3 张）

> 开账前库存期初、往来期初（应收/应付/预收/预付）、资金账户期初草稿明细，正式启用时单事务写入核心账本。

| 序号 | 表名 | 中文名称 / 用途 | 字段数 | 隔离级别 | 写入/删除策略 |
|---:|---|---|---:|---|---|
| 1 | [`sys_init_cash`](#sys_init_cash) | 现金银行期初录入表 | 13 | 双边界（tenant_id + book_id） | 标准读写 |
| 2 | [`sys_init_inventory`](#sys_init_inventory) | 库存期初录入表 | 14 | 双边界（tenant_id + book_id） | 标准读写 |
| 3 | [`sys_init_partner`](#sys_init_partner) | 往来期初录入表 | 17 | 双边界（tenant_id + book_id） | 标准读写 |

### 五、库存与往来资金核心账本域（Core Ledgers）（6 张）

> 仓库×商品实时结存与移动加权成本、只追加库存流水账、往来余额与只追加应收应付单、资金账户余额与只追加现金银行流水。

| 序号 | 表名 | 中文名称 / 用途 | 字段数 | 隔离级别 | 写入/删除策略 |
|---:|---|---|---:|---|---|
| 1 | [`fin_account_balance`](#fin_account_balance) | 资金账户实时余额 | 7 | 双边界（tenant_id + book_id） | 标准读写 |
| 2 | [`fin_ar_ap_bill`](#fin_ar_ap_bill) | 应收应付明细立账单 | 20 | 双边界（tenant_id + book_id） | 只追加（Append-Only，禁删改） |
| 3 | [`fin_cash_ledger`](#fin_cash_ledger) | 不可变现金银行流水(Append-Only) | 15 | 双边界（tenant_id + book_id） | 只追加（Append-Only，禁删改） |
| 4 | [`fin_partner_balance`](#fin_partner_balance) | 往来单位实时余额 | 10 | 双边界（tenant_id + book_id） | 标准读写 |
| 5 | [`inv_stock_balance`](#inv_stock_balance) | 库存实时余额与移动加权成本 | 14 | 双边界（tenant_id + book_id） | 标准读写 |
| 6 | [`inv_stock_ledger`](#inv_stock_ledger) | 不可变库存成本流水(Append-Only) | 19 | 双边界（tenant_id + book_id） | 只追加（Append-Only，禁删改） |

### 六、业务单据与草稿回收站域（Documents & Recycle Bin）（3 张）

> 跨单据统一草稿软删除索引（180天保留）及当前已落地的首张过账业务单据（其他入库单头与明细）。

| 序号 | 表名 | 中文名称 / 用途 | 字段数 | 隔离级别 | 写入/删除策略 |
|---:|---|---|---:|---|---|
| 1 | [`doc_recycle_index`](#doc_recycle_index) | 单据草稿回收站索引(仅DRAFT) | 14 | 双边界（tenant_id + book_id） | 标准读写 |
| 2 | [`inv_other_in`](#inv_other_in) | 其他入库单头 | 24 | 双边界（tenant_id + book_id） | 草稿可软删进回收站；过账禁删 |
| 3 | [`inv_other_in_line`](#inv_other_in_line) | 其他入库单明细 | 13 | 双边界（tenant_id + book_id） | 标准读写 |

---

## 分域逐表字段与索引明细

## 一、平台租户与四维安全域（Platform & Security）

<a id="plt_tenant"></a>
### `plt_tenant` — SaaS企业租户

- **隔离级别**：平台全局（无 tenant_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 租户ID(雪花) |
| 2 | `tenant_code` | `varchar(32)` | NO | UK | — | 租户唯一编码 |
| 3 | `tenant_name` | `varchar(128)` | NO |  | — | 企业名称 |
| 4 | `taxpayer_type` | `varchar(16)` | NO |  | `GENERAL` | GENERAL=一般纳税人, SMALL=小规模 |
| 5 | `plan_code` | `varchar(32)` | NO |  | `STANDARD` | 套餐编码 |
| 6 | `max_seats` | `int` | NO |  | `10` | 购买标准席位上限 |
| 7 | `expire_at` | `datetime(3)` | NO |  | — | 服务到期时间(UTC) |
| 8 | `status` | `varchar(16)` | NO |  | `ACTIVE` | ACTIVE/DISABLED/EXPIRED |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 11 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 12 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 13 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_plt_tenant_code` | UNIQUE KEY (BTREE) | `(tenant_code)` |

<a id="plt_user"></a>
### `plt_user` — 平台用户账号

- **隔离级别**：平台全局（无 tenant_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `username` | `varchar(64)` | NO | UK | — | 登录账号(手机号/邮箱) |
| 3 | `mobile` | `varchar(20)` | YES | IDX | `NULL` | 手机号 |
| 4 | `display_name` | `varchar(64)` | NO |  | — | 显示名称 |
| 5 | `password_hash` | `varchar(128)` | NO |  | — | BCrypt/Argon2哈希 |
| 6 | `failed_login_count` | `int` | NO |  | `0` | — |
| 7 | `locked_until` | `datetime(3)` | YES |  | `NULL` | 连续输错5次锁定15分钟 |
| 8 | `status` | `varchar(16)` | NO |  | `ACTIVE` | ACTIVE/DISABLED |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_plt_user_mobile` | INDEX (BTREE) | `(mobile)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_plt_user_username` | UNIQUE KEY (BTREE) | `(username)` |

<a id="sys_audit_log"></a>
### `sys_audit_log` — 不可篡改操作审计日志

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：只追加（Append-Only，禁删改） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | `0` | 租户级登录事件填0 |
| 4 | `trace_id` | `varchar(64)` | NO |  | — | — |
| 5 | `module_code` | `varchar(32)` | NO |  | — | AUTH/SYSTEM/MASTER/PURCHASE/SALES/INVENTORY/FINANCE |
| 6 | `action_code` | `varchar(64)` | NO |  | — | 如 DOC_POST/PERIOD_UNLOCK/ROLE_UPDATE/AUTH_403 |
| 7 | `resource_type` | `varchar(32)` | NO |  | — | — |
| 8 | `resource_id` | `bigint` | YES |  | `NULL` | — |
| 9 | `resource_no` | `varchar(64)` | YES |  | `NULL` | — |
| 10 | `biz_date` | `date` | YES |  | `NULL` | 业务日期（YYYY-MM-DD） |
| 11 | `operator_id` | `bigint` | NO |  | — | — |
| 12 | `operator_name` | `varchar(64)` | NO |  | — | — |
| 13 | `operator_mobile` | `varchar(20)` | YES |  | `NULL` | — |
| 14 | `client_ip` | `varchar(64)` | YES |  | `NULL` | — |
| 15 | `client_device` | `varchar(128)` | YES |  | `NULL` | — |
| 16 | `summary` | `varchar(255)` | NO |  | — | — |
| 17 | `before_snapshot_json` | `json` | YES |  | `NULL` | — |
| 18 | `after_snapshot_json` | `json` | YES |  | `NULL` | — |
| 19 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_audit_operator` | INDEX (BTREE) | `(tenant_id, book_id, operator_id, created_at)` |
| `idx_audit_resource` | INDEX (BTREE) | `(tenant_id, book_id, resource_type, resource_no)` |
| `idx_audit_time` | INDEX (BTREE) | `(tenant_id, book_id, created_at)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |

<a id="sys_book"></a>
### `sys_book` — 业务账套

- **隔离级别**：租户级（tenant_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 账套ID(book_id) |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_code` | `varchar(32)` | NO |  | — | — |
| 4 | `book_name` | `varchar(128)` | NO |  | — | — |
| 5 | `init_status` | `varchar(16)` | NO |  | `UNINITIALIZED` | UNINITIALIZED/DRAFT_INIT/ENABLED |
| 6 | `init_cutoff_date` | `date` | YES |  | `NULL` | 期初截止日(如2026-11-30, 次日起记账) |
| 7 | `book_start_date` | `date` | YES |  | `NULL` | 开账日(=init_cutoff_date+1天, 如2026-12-01) |
| 8 | `locked_until_date` | `date` | YES |  | `NULL` | 当前业务锁账水位线(启用期初默认=init_cutoff_date) |
| 9 | `enabled_at` | `datetime(3)` | YES |  | `NULL` | 正式启用时间 |
| 10 | `enabled_by` | `bigint` | YES |  | `NULL` | — |
| 11 | `status` | `varchar(16)` | NO |  | `ACTIVE` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 12 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 13 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 14 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 15 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 16 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_tenant_book_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_code)` |

<a id="sys_idempotency_key"></a>
### `sys_idempotency_key` — 接口幂等防重表

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `idempotency_key` | `varchar(64)` | NO |  | — | 请求头Idempotency-Key(UUID) |
| 5 | `endpoint` | `varchar(128)` | NO |  | — | — |
| 6 | `request_hash` | `char(64)` | NO |  | — | SHA-256请求体摘要 |
| 7 | `status` | `varchar(16)` | NO |  | — | PROCESSING/SUCCEEDED/FAILED |
| 8 | `http_status` | `int` | YES |  | `NULL` | — |
| 9 | `response_json` | `json` | YES |  | `NULL` | — |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `expire_at` | `datetime(3)` | NO | IDX | — | 默认保留7天 |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_idem_expire` | INDEX (BTREE) | `(expire_at)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_idem_key` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, idempotency_key)` |

<a id="sys_login_time_rule"></a>
### `sys_login_time_rule` — 安全登录时间与会话策略

- **隔离级别**：租户级（tenant_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | UK | — | 租户ID（多租户硬隔离边界） |
| 3 | `enabled` | `tinyint(1)` | NO |  | `0` | — |
| 4 | `weekdays_mask` | `varchar(32)` | NO |  | `1,2,3,4,5,6,7` | 允许星期 |
| 5 | `start_time` | `char(5)` | NO |  | `00:00` | HH:mm |
| 6 | `end_time` | `char(5)` | NO |  | `23:59` | HH:mm |
| 7 | `apply_mode` | `varchar(16)` | NO |  | `ALL` | ALL/SELECTED/EXCEPT |
| 8 | `member_ids_json` | `json` | YES |  | `NULL` | — |
| 9 | `session_timeout_min` | `int` | NO |  | `120` | — |
| 10 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 11 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 12 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_tenant_login_rule` | UNIQUE KEY (BTREE) | `(tenant_id)` |

<a id="sys_member_data_scope"></a>
### `sys_member_data_scope` — 数据范围权限

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `subject_type` | `varchar(16)` | NO |  | — | ROLE/MEMBER |
| 5 | `subject_id` | `bigint` | NO |  | — | role_id 或 member_id |
| 6 | `resource_type` | `varchar(32)` | NO |  | — | WAREHOUSE/DEPARTMENT/SALESMAN/PARTNER/DOCUMENT |
| 7 | `scope_mode` | `varchar(16)` | NO |  | — | ALL/SELF_ONLY/DEPT_ONLY/SPECIFIED |
| 8 | `target_ids_json` | `json` | YES |  | `NULL` | SPECIFIED时授权ID列表 |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_data_scope` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, subject_type, subject_id, resource_type)` |

<a id="sys_member_field_perm"></a>
### `sys_member_field_perm` — 敏感字段可见权限

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `subject_type` | `varchar(16)` | NO |  | — | ROLE/MEMBER |
| 5 | `subject_id` | `bigint` | NO |  | — | — |
| 6 | `field_group` | `varchar(32)` | NO |  | — | PURCHASE_PRICE/INVENTORY_COST/GROSS_PROFIT/CONTACT_MOBILE |
| 7 | `can_view` | `tinyint(1)` | NO |  | `0` | 0=脱敏显示*或null, 1=明文可见 |
| 8 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 9 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_field_perm` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, subject_type, subject_id, field_group)` |

<a id="sys_member_role"></a>
### `sys_member_role` — 成员角色绑定

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `member_id` | `bigint` | NO |  | — | 租户成员ID（关联 sys_tenant_member.id） |
| 5 | `role_id` | `bigint` | NO |  | — | 角色ID（关联 sys_role.id） |
| 6 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_role_member` | INDEX (BTREE) | `(tenant_id, book_id, role_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_member_role` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, member_id, role_id)` |

<a id="sys_role"></a>
### `sys_role` — 账套角色

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `role_code` | `varchar(32)` | NO |  | — | — |
| 5 | `role_name` | `varchar(64)` | NO |  | — | — |
| 6 | `is_preset` | `tinyint(1)` | NO |  | `0` | — |
| 7 | `is_immutable` | `tinyint(1)` | NO |  | `0` | 1=老板角色最高权限不可修改 |
| 8 | `status` | `varchar(16)` | NO |  | `ACTIVE` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 11 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 12 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 13 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_role_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, role_code)` |

<a id="sys_role_permission"></a>
### `sys_role_permission` — 角色功能权限

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `role_id` | `bigint` | NO |  | — | 角色ID（关联 sys_role.id） |
| 5 | `perm_code` | `varchar(64)` | NO |  | — | 格式 模块:资源:动作 如 purchase:receipt:post |
| 6 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_role_perm` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, role_id, perm_code)` |

<a id="sys_tenant_member"></a>
### `sys_tenant_member` — 企业租户成员

- **隔离级别**：租户级（tenant_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `user_id` | `bigint` | NO |  | — | 平台用户ID（关联 plt_user.id） |
| 4 | `employee_id` | `bigint` | YES |  | `NULL` | 关联部门员工档案 mst_employee.id |
| 5 | `seat_type` | `varchar(16)` | NO |  | `STANDARD` | STANDARD=标准用户 |
| 6 | `is_owner` | `tinyint(1)` | NO |  | `0` | 是否企业创始人/不可撤销最后老板 |
| 7 | `status` | `varchar(16)` | NO |  | `ACTIVE` | ACTIVE/DISABLED |
| 8 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 9 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 12 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_member_employee` | INDEX (BTREE) | `(tenant_id, employee_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_tenant_user` | UNIQUE KEY (BTREE) | `(tenant_id, user_id)` |

## 二、系统管理与配置引擎域（System Configuration）

<a id="sys_audit_setting"></a>
### `sys_audit_setting` — 按单据审核开关设置

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `module_code` | `varchar(32)` | NO |  | — | PURCHASE/SALES/INVENTORY/FINANCE |
| 5 | `doc_type` | `varchar(32)` | NO |  | — | PO/PUR_RECEIPT/PUR_RETURN/SO/SAL_DELIVERY/SAL_RETURN/INV_TRANSFER/INV_STOCKTAKE/INV_OTHER_IN/INV_OTHER_OUT/INV_COST_ADJ/FIN_RECEIPT/FIN_PAYMENT/FIN_WRITEOFF/FIN_AR_AP_ADJ |
| 6 | `audit_enabled` | `tinyint(1)` | NO |  | `1` | 1=开启审核, 0=提交即生效 |
| 7 | `is_system_locked` | `tinyint(1)` | NO |  | `0` | 1=系统强制审核不可取消 |
| 8 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 9 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 10 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_audit_doc_type` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, doc_type)` |

<a id="sys_book_option"></a>
### `sys_book_option` — 账套级业务选项

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `option_group` | `varchar(32)` | NO |  | — | MARKETING/PURCHASE/SALES/INVENTORY/FINANCE/GENERAL/SECURITY |
| 5 | `option_key` | `varchar(64)` | NO |  | — | 如 costing_method, allow_negative_stock, partial_detail_perm_mode |
| 6 | `option_value` | `varchar(512)` | NO |  | — | 标量或JSON字符串(如可用量因子数组) |
| 7 | `is_frozen` | `tinyint(1)` | NO |  | `0` | 1=账套启用/填单后锁定只读 |
| 8 | `freeze_trigger` | `varchar(32)` | NO |  | `NONE` | NONE/AFTER_INIT/AFTER_FIRST_DOC/ALWAYS_LOCKED |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_book_opt_group` | INDEX (BTREE) | `(tenant_id, book_id, option_group)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_book_opt` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, option_key)` |

<a id="sys_code_rule"></a>
### `sys_code_rule` — 单据与档案编码规则

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `target_category` | `varchar(16)` | NO |  | — | DOCUMENT/MASTER |
| 5 | `target_type` | `varchar(32)` | NO |  | — | 如 PUR_RECEIPT / SAL_DELIVERY / SKU / PARTNER / WAREHOUSE |
| 6 | `coding_mode` | `varchar(16)` | NO |  | `AUTO` | AUTO/MANUAL/MINIMAL(仅档案极简) |
| 7 | `prefix1_type` | `varchar(16)` | NO |  | `FIXED` | FIXED/DATE/DEPT/SALESMAN/EMPTY |
| 8 | `prefix1_val` | `varchar(16)` | YES |  | `NULL` | 如 PS/SA/ID/SKU |
| 9 | `prefix2_type` | `varchar(16)` | NO |  | `DATE` | — |
| 10 | `prefix2_val` | `varchar(16)` | YES |  | `NULL` | YYYYMMDD/YYYYMM |
| 11 | `prefix3_type` | `varchar(16)` | NO |  | `EMPTY` | — |
| 12 | `prefix3_val` | `varchar(16)` | YES |  | `NULL` | — |
| 13 | `seq_length` | `int` | NO |  | `4` | 流水位数(3~6) |
| 14 | `seq_start` | `int` | NO |  | `1` | — |
| 15 | `reset_cycle` | `varchar(16)` | NO |  | `DAY` | DAY/MONTH/NEVER |
| 16 | `sep_char` | `varchar(4)` | NO |  | `-` | 无/-/. |
| 17 | `auto_fill_gap` | `tinyint(1)` | NO |  | `0` | 首版固定0关闭补空号(防回收站恢复撞号) |
| 18 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 19 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 20 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_code_rule` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, target_category, target_type)` |

<a id="sys_code_sequence"></a>
### `sys_code_sequence` — 编码并发递增序列

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `rule_code` | `varchar(64)` | NO |  | — | {target_category}:{target_type} |
| 5 | `period_key` | `varchar(32)` | NO |  | — | 如 20261215 / 202612 / ALL |
| 6 | `current_val` | `bigint` | NO |  | `0` | — |
| 7 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_code_seq` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, rule_code, period_key)` |

<a id="sys_custom_field"></a>
### `sys_custom_field` — 档案自定义项元数据(每类<=60)

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `entity_type` | `varchar(32)` | NO |  | — | SKU/PARTNER/PROJECT/EMPLOYEE |
| 5 | `field_key` | `varchar(64)` | NO |  | — | — |
| 6 | `field_label` | `varchar(64)` | NO |  | — | — |
| 7 | `data_type` | `varchar(16)` | NO |  | — | TEXT/DECIMAL/DATE/ENUM |
| 8 | `enum_type_code` | `varchar(64)` | YES |  | `NULL` | 关联系统枚举类型编码（如 OTHER_IN_REASON） |
| 9 | `default_value` | `varchar(255)` | YES |  | `NULL` | 默认值(日期支持{TODAY}) |
| 10 | `required` | `tinyint(1)` | NO |  | `0` | — |
| 11 | `show_in_list` | `tinyint(1)` | NO |  | `1` | 是否在档案列表展示(1=是) |
| 12 | `searchable` | `tinyint(1)` | NO |  | `0` | 是否参与关键词/筛选查询(1=是) |
| 13 | `placeholder` | `varchar(128)` | YES |  | `NULL` | 输入提示文案 |
| 14 | `is_used` | `tinyint(1)` | NO |  | `0` | 1=已产生业务数据禁止删除 |
| 15 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 16 | `sort_order` | `int` | NO |  | `0` | 显示排序号（升序） |
| 17 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 18 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 19 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 20 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 21 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_custom_field` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, entity_type, field_key)` |

<a id="sys_doc_template"></a>
### `sys_doc_template` — 单据模板主表(版本化)

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `doc_type` | `varchar(32)` | NO |  | — | 单据类型编码 |
| 5 | `template_version` | `int` | NO |  | `1` | 每次保存递增，历史单据按版本/ext_json兼容 |
| 6 | `is_active` | `tinyint(1)` | NO |  | `1` | — |
| 7 | `memory_config_json` | `json` | YES |  | `NULL` | 表头字段记忆与表体汇总设置 |
| 8 | `layout_config_json` | `text` | YES |  | `NULL` | 布局配置JSON(表头列数/表尾列数/表格密度) |
| 9 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_tpl_active` | INDEX (BTREE) | `(tenant_id, book_id, doc_type, is_active)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_tpl_ver` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, doc_type, template_version)` |

<a id="sys_doc_template_field"></a>
### `sys_doc_template_field` — 单据模板字段明细

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `template_id` | `bigint` | NO |  | — | 单据模板ID（关联 sys_doc_template.id） |
| 5 | `section` | `varchar(16)` | NO |  | — | HEADER/BODY/FOOTER |
| 6 | `field_key` | `varchar(64)` | NO |  | — | 标准列名或 custom_xxx |
| 7 | `base_label` | `varchar(64)` | NO |  | — | 系统原始列名 |
| 8 | `display_name` | `varchar(64)` | NO |  | — | 显示名称 |
| 9 | `print_name` | `varchar(64)` | NO |  | — | 打印名称 |
| 10 | `default_value` | `varchar(255)` | YES |  | `NULL` | — |
| 11 | `data_type` | `varchar(16)` | NO |  | `TEXT` | TEXT/DECIMAL/DATE/ENUM/REF |
| 12 | `enum_type_code` | `varchar(64)` | YES |  | `NULL` | data_type=ENUM时绑定sys_enum_type |
| 13 | `ref_source` | `varchar(64)` | YES |  | `NULL` | 可展开引用属性的主数据对象(DEPT/EMP/PARTNER/WAREHOUSE/SKU/PROJECT/ACCOUNT) |
| 14 | `parent_field_key` | `varchar(64)` | YES |  | `NULL` | 由关联(+)展开时的父字段key |
| 15 | `help_tip` | `varchar(255)` | YES |  | `NULL` | 字段旁问号提示文案 |
| 16 | `is_custom` | `tinyint(1)` | NO |  | `0` | 每单每区<=10个自定义字段 |
| 17 | `is_core` | `tinyint(1)` | NO |  | `0` | 1=核心账务字段禁关显示/禁关必录 |
| 18 | `is_system_readonly` | `tinyint(1)` | NO |  | `0` | 1=系统回写字段禁关只读 |
| 19 | `visible` | `tinyint(1)` | NO |  | `1` | — |
| 20 | `required` | `tinyint(1)` | NO |  | `0` | — |
| 21 | `readonly` | `tinyint(1)` | NO |  | `0` | — |
| 22 | `col_width` | `int` | YES |  | `NULL` | 表体列宽(px) |
| 23 | `col_span` | `int` | NO |  | `1` | 表单区所占栏数(1-4) |
| 24 | `fixed_pos` | `varchar(16)` | YES |  | `NULL` | 表体列固定位置(LEFT/RIGHT/NONE) |
| 25 | `show_sum` | `tinyint(1)` | NO |  | `0` | 表体是否合计 |
| 26 | `sort_order` | `int` | NO |  | `0` | 显示排序号（升序） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_tpl_sort` | INDEX (BTREE) | `(tenant_id, book_id, template_id, section, sort_order)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_tpl_field` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, template_id, section, field_key)` |

<a id="sys_enum_type"></a>
### `sys_enum_type` — 枚举类型目录

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `type_code` | `varchar(64)` | NO |  | — | 如 PAYMENT_TERM/CUSTOMER_LEVEL/OTHER_IN_REASON/OTHER_OUT_REASON |
| 5 | `type_name` | `varchar(64)` | NO |  | — | — |
| 6 | `is_preset` | `tinyint(1)` | NO |  | `1` | — |
| 7 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_enum_type` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, type_code)` |

<a id="sys_enum_value"></a>
### `sys_enum_value` — 枚举值字典

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `type_code` | `varchar(64)` | NO |  | — | — |
| 5 | `item_code` | `varchar(64)` | NO |  | — | — |
| 6 | `item_name` | `varchar(64)` | NO |  | — | — |
| 7 | `sort_order` | `int` | NO |  | `0` | 显示排序号（升序） |
| 8 | `is_preset` | `tinyint(1)` | NO |  | `0` | — |
| 9 | `status` | `varchar(16)` | NO |  | `ENABLED` | ENABLED/DISABLED |
| 10 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 11 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 12 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_enum_sort` | INDEX (BTREE) | `(tenant_id, book_id, type_code, sort_order)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_enum_item` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, type_code, item_code)` |

<a id="sys_period_lock"></a>
### `sys_period_lock` — 日结/月结锁账及解锁历史

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：只追加（Append-Only，禁删改） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `action_type` | `varchar(16)` | NO |  | — | DAY_LOCK/MONTH_LOCK/UNLOCK/INIT_LOCK |
| 5 | `prev_locked_date` | `date` | YES |  | `NULL` | — |
| 6 | `new_locked_date` | `date` | YES |  | `NULL` | — |
| 7 | `auto_cost_adj_count` | `int` | NO |  | `0` | 结账自动生成的尾差成本调整单数 |
| 8 | `reason` | `varchar(255)` | YES |  | `NULL` | UNLOCK时必填>=10字 |
| 9 | `operator_id` | `bigint` | NO |  | — | — |
| 10 | `operator_name` | `varchar(64)` | NO |  | — | — |
| 11 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_period_lock_time` | INDEX (BTREE) | `(tenant_id, book_id, created_at)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |

<a id="sys_print_template"></a>
### `sys_print_template` — 单据打印模板配置

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 打印模板ID(雪花) |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID |
| 4 | `doc_type` | `varchar(32)` | NO |  | — | 单据类型编码(如 PR/PO/SO/INV_OTHER_IN) |
| 5 | `template_name` | `varchar(64)` | NO |  | — | 打印模板名称 |
| 6 | `paper_type` | `varchar(24)` | NO |  | `A4` | A4/A5/HALF_A4/THIRD_A4/RECEIPT_80/CUSTOM |
| 7 | `orientation` | `varchar(16)` | NO |  | `PORTRAIT` | PORTRAIT=纵向, LANDSCAPE=横向 |
| 8 | `paper_width_mm` | `decimal(8,2)` | NO |  | `210.00` | 纸张宽度(mm) |
| 9 | `paper_height_mm` | `decimal(8,2)` | NO |  | `297.00` | 纸张高度(mm) |
| 10 | `margin_top_mm` | `decimal(6,2)` | NO |  | `10.00` | 上边距(mm) |
| 11 | `margin_bottom_mm` | `decimal(6,2)` | NO |  | `10.00` | 下边距(mm) |
| 12 | `margin_left_mm` | `decimal(6,2)` | NO |  | `10.00` | 左边距(mm) |
| 13 | `margin_right_mm` | `decimal(6,2)` | NO |  | `10.00` | 右边距(mm) |
| 14 | `is_default` | `tinyint(1)` | NO |  | `0` | 是否该单据默认打印模板(1=默认) |
| 15 | `is_system` | `tinyint(1)` | NO |  | `0` | 是否系统预置模板 |
| 16 | `design_json` | `longtext` | NO |  | — | 打印排版JSON(标题/表头字段/表体列/页脚签字/水印) |
| 17 | `version` | `int` | NO |  | `1` | 模板版本号 |
| 18 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 19 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 20 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 21 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_print_tpl_doc` | INDEX (BTREE) | `(tenant_id, book_id, doc_type, is_default)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |

<a id="sys_tenant_option"></a>
### `sys_tenant_option` — 租户级系统选项

- **隔离级别**：租户级（tenant_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `option_group` | `varchar(32)` | NO |  | — | SECURITY/GENERAL |
| 4 | `option_key` | `varchar(64)` | NO |  | — | — |
| 5 | `option_value` | `varchar(255)` | NO |  | — | — |
| 6 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 7 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 8 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_tenant_opt` | UNIQUE KEY (BTREE) | `(tenant_id, option_key)` |

## 三、基础档案主数据域（Master Data）

<a id="mst_account"></a>
### `mst_account` — 现金银行结算账户

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `account_code` | `varchar(32)` | NO |  | — | — |
| 5 | `account_name` | `varchar(128)` | NO |  | — | 如 招行对公户/库存现金 |
| 6 | `account_type` | `varchar(16)` | NO |  | — | CASH/BANK/ALIPAY/WECHAT/OTHER |
| 7 | `bank_name` | `varchar(128)` | YES |  | `NULL` | — |
| 8 | `bank_account_no` | `varchar(64)` | YES |  | `NULL` | — |
| 9 | `dept_id` | `bigint` | YES |  | `NULL` | 使用部门ID |
| 10 | `default_method_id` | `bigint` | YES |  | `NULL` | 默认结算方式ID |
| 11 | `bank_line_no` | `varchar(64)` | YES |  | `NULL` | 联行号 |
| 12 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注 |
| 13 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 14 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 15 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 16 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 17 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 18 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_account_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, account_code)` |

<a id="mst_brand"></a>
### `mst_brand` — 品牌档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `brand_code` | `varchar(32)` | NO |  | — | — |
| 5 | `brand_name` | `varchar(64)` | NO |  | — | — |
| 6 | `sort_order` | `int` | NO |  | `1` | 显示排序号（升序） |
| 7 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 8 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 9 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 10 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_brand_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, brand_code)` |

<a id="mst_department"></a>
### `mst_department` — 部门档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `parent_id` | `bigint` | NO |  | `0` | 上级节点ID（0或NULL表示顶级） |
| 5 | `dept_code` | `varchar(32)` | NO |  | — | — |
| 6 | `dept_name` | `varchar(64)` | NO |  | — | — |
| 7 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 8 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 9 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 12 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_dept_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, dept_code)` |

<a id="mst_employee"></a>
### `mst_employee` — 员工档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `emp_code` | `varchar(32)` | NO |  | — | — |
| 5 | `emp_name` | `varchar(64)` | NO |  | — | — |
| 6 | `dept_id` | `bigint` | NO |  | — | 部门ID（关联 mst_department.id） |
| 7 | `position` | `varchar(64)` | YES |  | `NULL` | 职位 |
| 8 | `mobile` | `varchar(20)` | YES |  | `NULL` | 手机号 |
| 9 | `is_salesman` | `tinyint(1)` | NO |  | `1` | — |
| 10 | `user_type` | `varchar(32)` | NO |  | `标准用户` | 用户类型(标准用户/普通员工) |
| 11 | `is_authorized` | `tinyint(1)` | NO |  | `0` | 是否已授权登录 |
| 12 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 13 | `ext_json` | `json` | YES |  | `NULL` | 模板自定义字段扩展数据（JSON） |
| 14 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 15 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 16 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 17 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 18 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_emp_dept` | INDEX (BTREE) | `(tenant_id, book_id, dept_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_emp_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, emp_code)` |

<a id="mst_expense_type"></a>
### `mst_expense_type` — 费用类型档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `expense_code` | `varchar(32)` | NO |  | — | — |
| 5 | `expense_name` | `varchar(64)` | NO |  | — | — |
| 6 | `category_name` | `varchar(64)` | NO |  | `00 未分类` | — |
| 7 | `tax_rate` | `decimal(6,2)` | NO |  | `0.00` | 税率(%) |
| 8 | `is_apportion` | `tinyint(1)` | NO |  | `0` | 是否参与采购费用分摊 |
| 9 | `apportion_method` | `varchar(32)` | YES |  | `NULL` | 分摊方式(BY_AMOUNT/BY_QTY) |
| 10 | `normal_deduct` | `tinyint(1)` | NO |  | `0` | 普票可抵扣 |
| 11 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注说明 |
| 12 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 13 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 14 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 15 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_expense_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, expense_code)` |

<a id="mst_income_type"></a>
### `mst_income_type` — 收入类型档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `income_code` | `varchar(32)` | NO |  | — | — |
| 5 | `income_name` | `varchar(64)` | NO |  | — | — |
| 6 | `category_name` | `varchar(64)` | NO |  | `00 未分类` | — |
| 7 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注说明 |
| 8 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_income_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, income_code)` |

<a id="mst_logistics_branch"></a>
### `mst_logistics_branch` — 物流快递网点档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `waybill_type` | `varchar(32)` | NO |  | `菜鸟电子面单` | — |
| 5 | `template_name` | `varchar(64)` | YES |  | `NULL` | — |
| 6 | `branch_name` | `varchar(128)` | NO |  | — | 快递网点 |
| 7 | `company_name` | `varchar(64)` | NO |  | — | 快递公司 |
| 8 | `company_code` | `varchar(32)` | NO |  | — | 快递公司代码 |
| 9 | `contact_name` | `varchar(64)` | YES |  | `NULL` | 联系人 |
| 10 | `contact_mobile` | `varchar(32)` | YES |  | `NULL` | — |
| 11 | `address` | `varchar(255)` | YES |  | `NULL` | 详细地址 |
| 12 | `partner_name` | `varchar(128)` | YES |  | `NULL` | 对应往来单位 |
| 13 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 14 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 15 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 16 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_logistics_book` | INDEX (BTREE) | `(tenant_id, book_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |

<a id="mst_partner"></a>
### `mst_partner` — 客户/供应商往来单位

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `partner_code` | `varchar(64)` | NO |  | — | — |
| 5 | `partner_name` | `varchar(128)` | NO |  | — | — |
| 6 | `short_name` | `varchar(64)` | YES |  | `NULL` | 往来单位简称 |
| 7 | `partner_role` | `varchar(16)` | NO |  | — | CUSTOMER/SUPPLIER/BOTH |
| 8 | `category_id` | `bigint` | YES |  | `NULL` | 分类ID |
| 9 | `category_name` | `varchar(64)` | NO |  | `00 未分类` | 客户/供应商分类 |
| 10 | `contact_name` | `varchar(64)` | YES |  | `NULL` | 联系人 |
| 11 | `contact_mobile` | `varchar(20)` | YES |  | `NULL` | 受敏感字段权限脱敏控制 |
| 12 | `address` | `varchar(255)` | YES |  | `NULL` | 详细地址 |
| 13 | `longitude` | `varchar(32)` | YES |  | `NULL` | 位置经度 |
| 14 | `latitude` | `varchar(32)` | YES |  | `NULL` | 位置纬度 |
| 15 | `dept_id` | `bigint` | YES |  | `NULL` | 分管部门(数据权限) |
| 16 | `salesman_id` | `bigint` | YES |  | `NULL` | 分管业务员(数据权限) |
| 17 | `customer_level_enum` | `varchar(64)` | YES |  | `NULL` | 关联枚举 CUSTOMER_LEVEL |
| 18 | `price_level_enum` | `varchar(64)` | YES |  | `NULL` | 客户价格等级 |
| 19 | `discount_rate` | `decimal(6,2)` | NO |  | `100.00` | 商品折扣(%) |
| 20 | `payment_term_enum` | `varchar(64)` | YES |  | `NULL` | 关联枚举 PAYMENT_TERM 如 现结/月结 |
| 21 | `credit_limit` | `decimal(18,2)` | NO |  | `0.00` | 信用额度(Should预留) |
| 22 | `default_warehouse_id` | `bigint` | YES |  | `NULL` | 商城/默认发货仓库 |
| 23 | `tax_no` | `varchar(32)` | YES |  | `NULL` | 纳税人识别号 |
| 24 | `remark` | `varchar(500)` | YES |  | `NULL` | 备注说明 |
| 25 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 26 | `ext_json` | `json` | YES |  | `NULL` | 模板自定义字段扩展数据（JSON） |
| 27 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 28 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 29 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 30 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 31 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_partner_role_scope` | INDEX (BTREE) | `(tenant_id, book_id, partner_role, dept_id, salesman_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_partner_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, partner_code)` |
| `uk_partner_name` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, partner_name)` |

<a id="mst_partner_category"></a>
### `mst_partner_category` — 往来单位分类

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `partner_role` | `varchar(16)` | NO |  | — | CUSTOMER/SUPPLIER |
| 5 | `parent_id` | `bigint` | NO |  | `0` | 上级节点ID（0或NULL表示顶级） |
| 6 | `category_code` | `varchar(32)` | NO |  | — | — |
| 7 | `category_name` | `varchar(64)` | NO |  | — | — |
| 8 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_partner_cat` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, partner_role, category_code)` |

<a id="mst_partner_sku_code"></a>
### `mst_partner_sku_code` — 往来单位商品编码对照

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `mapping_mode` | `varchar(32)` | NO |  | `PARTNER` | PARTNER=按往来单位+商品, CATEGORY=按往来单位分类+商品 |
| 5 | `partner_id` | `bigint` | YES |  | `NULL` | 往来单位ID（关联 mst_partner.id） |
| 6 | `partner_cat_name` | `varchar(64)` | YES |  | `NULL` | — |
| 7 | `sku_id` | `bigint` | NO |  | — | 商品ID（关联 mst_sku.id） |
| 8 | `unit_name` | `varchar(32)` | NO |  | — | — |
| 9 | `partner_sku_code` | `varchar(64)` | NO |  | — | — |
| 10 | `partner_sku_name` | `varchar(128)` | YES |  | `NULL` | — |
| 11 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 12 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_psc_book` | INDEX (BTREE) | `(tenant_id, book_id, mapping_mode)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |

<a id="mst_project"></a>
### `mst_project` — 项目档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `project_code` | `varchar(32)` | NO |  | — | — |
| 5 | `project_name` | `varchar(128)` | NO |  | — | — |
| 6 | `category_name` | `varchar(64)` | NO |  | `00 未分类` | — |
| 7 | `remark` | `varchar(500)` | YES |  | `NULL` | 备注说明 |
| 8 | `ext_json` | `json` | YES |  | `NULL` | 档案自定义项扩展数据 |
| 9 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 10 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 11 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 12 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_project_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, project_code)` |

<a id="mst_region"></a>
### `mst_region` — 地区档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `parent_code` | `varchar(32)` | YES |  | `NULL` | 上级地区编码 |
| 5 | `region_code` | `varchar(32)` | NO |  | — | — |
| 6 | `region_name` | `varchar(64)` | NO |  | — | — |
| 7 | `is_preset` | `tinyint(1)` | NO |  | `0` | — |
| 8 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_region_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, region_code)` |

<a id="mst_settlement_method"></a>
### `mst_settlement_method` — 结算方式

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `method_code` | `varchar(32)` | NO |  | — | — |
| 5 | `method_name` | `varchar(64)` | NO |  | — | 现金/银行转账/微信/支付宝 |
| 6 | `default_account_id` | `bigint` | YES |  | `NULL` | 默认结算账号ID |
| 7 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注 |
| 8 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_settle_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, method_code)` |

<a id="mst_sku"></a>
### `mst_sku` — 商品主数据(SKU)

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `sku_code` | `varchar(64)` | NO |  | — | — |
| 5 | `sku_name` | `varchar(128)` | NO |  | — | — |
| 6 | `spec` | `varchar(128)` | NO |  | — | 规格型号 |
| 7 | `alias_name` | `varchar(128)` | YES |  | `NULL` | — |
| 8 | `barcode` | `varchar(64)` | YES |  | `NULL` | 主条码(一码多物默认不允许) |
| 9 | `category_id` | `bigint` | NO |  | — | 分类ID |
| 10 | `brand_id` | `bigint` | YES |  | `NULL` | 品牌ID |
| 11 | `sku_type` | `varchar(16)` | NO |  | `GOODS` | GOODS=实物, SERVICE=劳务 |
| 12 | `costing_method` | `varchar(32)` | NO |  | `MOVING_AVG` | 计价方式(MOVING_AVG/FIFO/MONTH_AVG) |
| 13 | `base_unit_id` | `bigint` | NO |  | — | — |
| 14 | `aux_unit_id` | `bigint` | YES |  | `NULL` | 二期多单位预留 |
| 15 | `aux_convert_rate` | `decimal(18,6)` | YES |  | `NULL` | 二期多单位换算率预留 |
| 16 | `aux_unit_name` | `varchar(32)` | YES |  | `NULL` | 辅助计量单位1 |
| 17 | `sale_unit_name` | `varchar(32)` | YES |  | `NULL` | 销售单位 |
| 18 | `ref_purchase_price` | `decimal(18,6)` | NO |  | `0.000000` | 参考进价 |
| 19 | `ref_sale_price` | `decimal(18,6)` | NO |  | `0.000000` | 参考零售价 |
| 20 | `wholesale_price` | `decimal(18,6)` | NO |  | `0.000000` | 参考批发价 |
| 21 | `member_price` | `decimal(18,6)` | NO |  | `0.000000` | 会员价 |
| 22 | `ref_cost` | `decimal(18,6)` | NO |  | `0.000000` | 参考成本 |
| 23 | `tax_rate` | `decimal(8,6)` | NO |  | `0.000000` | 默认税率(小数) |
| 24 | `default_wh_id` | `bigint` | YES |  | `NULL` | — |
| 25 | `min_stock_qty` | `decimal(18,4)` | YES |  | `NULL` | 安全库存下限(Should预警预留) |
| 26 | `max_stock_qty` | `decimal(18,4)` | YES |  | `NULL` | 安全库存上限(Should预警预留) |
| 27 | `remark` | `varchar(500)` | YES |  | `NULL` | 备注说明 |
| 28 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 29 | `ext_json` | `json` | YES |  | `NULL` | 档案自定义项JSON |
| 30 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 31 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 32 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 33 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 34 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_sku_category` | INDEX (BTREE) | `(tenant_id, book_id, category_id)` |
| `idx_sku_name_spec` | INDEX (BTREE) | `(tenant_id, book_id, sku_name, spec)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_sku_barcode` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, barcode)` |
| `uk_sku_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, sku_code)` |

<a id="mst_sku_category"></a>
### `mst_sku_category` — 商品分类

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `parent_id` | `bigint` | NO |  | `0` | 上级节点ID（0或NULL表示顶级） |
| 5 | `category_code` | `varchar(32)` | NO |  | — | — |
| 6 | `category_name` | `varchar(64)` | NO |  | — | — |
| 7 | `sort_order` | `int` | NO |  | `0` | 显示排序号（升序） |
| 8 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 11 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_sku_cat_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, category_code)` |

<a id="mst_unit"></a>
### `mst_unit` — 计量单位

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `unit_code` | `varchar(32)` | YES |  | `NULL` | 单位编码(如01/02) |
| 5 | `unit_name` | `varchar(32)` | NO |  | — | 如 件/袋/箱/公斤 |
| 6 | `decimal_scale` | `tinyint` | NO |  | `4` | 数量允许小数位0~4 |
| 7 | `match_names` | `varchar(255)` | YES |  | `NULL` | 计量单位匹配的名称列表 |
| 8 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 11 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 12 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 13 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_unit_name` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, unit_name)` |

<a id="mst_warehouse"></a>
### `mst_warehouse` — 仓库档案

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：停用代替删除（有引用禁删） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `warehouse_code` | `varchar(32)` | NO |  | — | — |
| 5 | `warehouse_name` | `varchar(64)` | NO |  | — | — |
| 6 | `category_name` | `varchar(64)` | NO |  | `00 未分类` | 仓库分类 |
| 7 | `manager_id` | `bigint` | YES |  | `NULL` | — |
| 8 | `address` | `varchar(255)` | YES |  | `NULL` | 详细地址 |
| 9 | `remark` | `varchar(500)` | YES |  | `NULL` | 仓库备注 |
| 10 | `plate_no` | `varchar(32)` | YES |  | `NULL` | 车牌号码(车销仓) |
| 11 | `load_weight` | `decimal(18,2)` | YES |  | `NULL` | 载重量(吨) |
| 12 | `vehicle_remark` | `varchar(255)` | YES |  | `NULL` | 车仓说明 |
| 13 | `ext_json` | `json` | YES |  | `NULL` | 档案自定义项扩展数据 |
| 14 | `is_default` | `tinyint(1)` | NO |  | `0` | 是否默认项（1=是） |
| 15 | `status` | `varchar(16)` | NO |  | `ENABLED` | 记录状态（ENABLED/DISABLED 或 ACTIVE/DISABLED 等） |
| 16 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 17 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 18 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 19 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 20 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_wh_code` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, warehouse_code)` |

## 四、期初建账初始化域（Opening Initialization）

<a id="sys_init_cash"></a>
### `sys_init_cash` — 现金银行期初录入表

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `account_id` | `bigint` | NO |  | — | 结算账户ID（关联 mst_account.id） |
| 5 | `init_date` | `date` | YES |  | `NULL` | 期初截止日期 |
| 6 | `handler_name` | `varchar(64)` | YES |  | `NULL` | 经手人 |
| 7 | `init_balance` | `decimal(18,2)` | NO |  | — | 必须>=0 |
| 8 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注说明 |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 11 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 12 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 13 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_init_cash_acct` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, account_id)` |

<a id="sys_init_inventory"></a>
### `sys_init_inventory` — 库存期初录入表

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `warehouse_id` | `bigint` | NO |  | — | 仓库ID（关联 mst_warehouse.id） |
| 5 | `sku_id` | `bigint` | NO |  | — | 商品ID（关联 mst_sku.id） |
| 6 | `init_qty` | `decimal(18,4)` | NO |  | — | 必须>0 |
| 7 | `unit_cost` | `decimal(18,6)` | NO |  | — | 必须>=0 |
| 8 | `total_cost` | `decimal(18,2)` | NO |  | — | =round2(init_qty*unit_cost) |
| 9 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注说明 |
| 10 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 11 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 12 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 13 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 14 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_init_inv_wh_sku` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, warehouse_id, sku_id)` |

<a id="sys_init_partner"></a>
### `sys_init_partner` — 往来期初录入表

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `partner_id` | `bigint` | NO |  | — | 往来单位ID（关联 mst_partner.id） |
| 5 | `direction` | `varchar(16)` | NO |  | — | AR=应收/PRE_AR=预收/AP=应付/PRE_AP=预付 |
| 6 | `doc_date` | `date` | YES |  | `NULL` | 期初单据日期 |
| 7 | `init_amount` | `decimal(18,2)` | NO |  | — | 必须>0 |
| 8 | `other_amount` | `decimal(18,2)` | NO |  | `0.00` | 其他应收/其他应付金额 |
| 9 | `pre_amount` | `decimal(18,2)` | NO |  | `0.00` | 预收/预付金额 |
| 10 | `written_off_amount` | `decimal(18,2)` | NO |  | `0.00` | 应收/应付核销金额 |
| 11 | `pre_written_off_amount` | `decimal(18,2)` | NO |  | `0.00` | 预收/预付核销金额 |
| 12 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注说明 |
| 13 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 14 | `created_by` | `bigint` | YES |  | `NULL` | 创建人用户ID |
| 15 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 16 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 17 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_init_partner_dir` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, partner_id, direction)` |

## 五、库存与往来资金核心账本域（Core Ledgers）

<a id="fin_account_balance"></a>
### `fin_account_balance` — 资金账户实时余额

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `account_id` | `bigint` | NO |  | — | 结算账户ID（关联 mst_account.id） |
| 5 | `balance` | `decimal(18,2)` | NO |  | `0.00` | — |
| 6 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 7 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_acct_bal` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, account_id)` |

<a id="fin_ar_ap_bill"></a>
### `fin_ar_ap_bill` — 应收应付明细立账单

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：只追加（Append-Only，禁删改） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `bill_no` | `varchar(64)` | NO |  | — | — |
| 5 | `bill_type` | `varchar(8)` | NO |  | — | AR=应收, AP=应付 |
| 6 | `partner_id` | `bigint` | NO |  | — | 往来单位ID（关联 mst_partner.id） |
| 7 | `source_doc_type` | `varchar(32)` | NO |  | — | INIT/PUR_RECEIPT/SAL_DELIVERY/FIN_AR_AP_ADJ |
| 8 | `source_doc_id` | `bigint` | NO |  | — | — |
| 9 | `source_doc_no` | `varchar(64)` | NO |  | — | — |
| 10 | `biz_date` | `date` | NO |  | — | 业务日期（YYYY-MM-DD） |
| 11 | `due_date` | `date` | YES |  | `NULL` | — |
| 12 | `original_amount` | `decimal(18,2)` | NO |  | — | 原始立账额 |
| 13 | `return_adj_amount` | `decimal(18,2)` | NO |  | `0.00` | 退货/折让冲减额(负或正按净额算) |
| 14 | `net_amount` | `decimal(18,2)` | NO |  | — | 单据净额(=original+return_adj) |
| 15 | `written_off_amount` | `decimal(18,2)` | NO |  | `0.00` | 已核销额(<=net_amount) |
| 16 | `unsettled_amount` | `decimal(18,2)` | NO |  | — | 未核销余额(=net-written_off) |
| 17 | `status` | `varchar(16)` | NO |  | `OPEN` | OPEN/PARTIAL/SETTLED |
| 18 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 19 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 20 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_ar_ap_partner_open` | INDEX (BTREE) | `(tenant_id, book_id, partner_id, bill_type, status)` |
| `idx_ar_ap_source` | INDEX (BTREE) | `(tenant_id, book_id, source_doc_type, source_doc_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_ar_ap_bill_no` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, bill_no)` |

<a id="fin_cash_ledger"></a>
### `fin_cash_ledger` — 不可变现金银行流水(Append-Only)

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：只追加（Append-Only，禁删改） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `biz_date` | `date` | NO |  | — | 业务日期（YYYY-MM-DD） |
| 5 | `account_id` | `bigint` | NO |  | — | 结算账户ID（关联 mst_account.id） |
| 6 | `partner_id` | `bigint` | YES |  | `NULL` | 往来单位ID（关联 mst_partner.id） |
| 7 | `doc_type` | `varchar(32)` | NO |  | — | INIT/FIN_RECEIPT/FIN_PAYMENT |
| 8 | `doc_id` | `bigint` | NO |  | — | — |
| 9 | `doc_no` | `varchar(64)` | NO |  | — | 单据编号 |
| 10 | `direction` | `varchar(8)` | NO |  | — | IN/OUT |
| 11 | `amount_delta` | `decimal(18,2)` | NO |  | — | 流入正/流出负 |
| 12 | `after_balance` | `decimal(18,2)` | NO |  | — | — |
| 13 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注说明 |
| 14 | `created_by` | `bigint` | NO |  | — | 创建人用户ID |
| 15 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_cash_acct_date` | INDEX (BTREE) | `(tenant_id, book_id, account_id, biz_date, created_at)` |
| `idx_cash_doc` | INDEX (BTREE) | `(tenant_id, book_id, doc_type, doc_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |

<a id="fin_partner_balance"></a>
### `fin_partner_balance` — 往来单位实时余额

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `partner_id` | `bigint` | NO |  | — | 往来单位ID（关联 mst_partner.id） |
| 5 | `ar_balance` | `decimal(18,2)` | NO |  | `0.00` | 应收余额 |
| 6 | `pre_ar_balance` | `decimal(18,2)` | NO |  | `0.00` | 预收余额 |
| 7 | `ap_balance` | `decimal(18,2)` | NO |  | `0.00` | 应付余额 |
| 8 | `pre_ap_balance` | `decimal(18,2)` | NO |  | `0.00` | 预付余额 |
| 9 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 10 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_partner_bal` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, partner_id)` |

<a id="inv_stock_balance"></a>
### `inv_stock_balance` — 库存实时余额与移动加权成本

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `warehouse_id` | `bigint` | NO |  | — | 仓库ID（关联 mst_warehouse.id） |
| 5 | `sku_id` | `bigint` | NO |  | — | 商品ID（关联 mst_sku.id） |
| 6 | `on_hand_qty` | `decimal(18,4)` | NO |  | `0.0000` | 现存量(禁负) |
| 7 | `total_cost` | `decimal(18,2)` | NO |  | `0.00` | 库存结存成本总额 |
| 8 | `avg_unit_cost` | `decimal(18,6)` | NO |  | `0.000000` | 移动加权单位成本 |
| 9 | `in_transit_qty` | `decimal(18,4)` | NO |  | `0.0000` | 采购在途量 |
| 10 | `reserved_qty` | `decimal(18,4)` | NO |  | `0.0000` | 销售订单占用量 |
| 11 | `last_in_unit_cost` | `decimal(18,6)` | NO |  | `0.000000` | 最近一次入库成本(零成本出库兜底) |
| 12 | `cost_abnormal_flag` | `tinyint(1)` | NO |  | `0` | 1=存在qty=0成本!=0或负结存成本需调整 |
| 13 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 14 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_stock_sku` | INDEX (BTREE) | `(tenant_id, book_id, sku_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_stock_wh_sku` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, warehouse_id, sku_id)` |

<a id="inv_stock_ledger"></a>
### `inv_stock_ledger` — 不可变库存成本流水(Append-Only)

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：只追加（Append-Only，禁删改） ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `biz_date` | `date` | NO |  | — | 业务日期（YYYY-MM-DD） |
| 5 | `warehouse_id` | `bigint` | NO |  | — | 仓库ID（关联 mst_warehouse.id） |
| 6 | `sku_id` | `bigint` | NO |  | — | 商品ID（关联 mst_sku.id） |
| 7 | `doc_type` | `varchar(32)` | NO |  | — | INIT/PUR_RECEIPT/PUR_RETURN/SAL_DELIVERY/SAL_RETURN/INV_TRANSFER_OUT/INV_TRANSFER_IN/INV_OTHER_IN/INV_OTHER_OUT/INV_STOCKTAKE/INV_COST_ADJ |
| 8 | `doc_id` | `bigint` | NO |  | — | — |
| 9 | `doc_no` | `varchar(64)` | NO |  | — | 单据编号 |
| 10 | `doc_line_id` | `bigint` | NO |  | `0` | — |
| 11 | `direction` | `varchar(8)` | NO |  | — | IN/OUT/ADJ |
| 12 | `qty_delta` | `decimal(18,4)` | NO |  | — | 入库正/出库负/成本调整0 |
| 13 | `unit_cost` | `decimal(18,6)` | NO |  | — | 单位成本 |
| 14 | `cost_delta` | `decimal(18,2)` | NO |  | — | 成本变动额(入正/出负) |
| 15 | `after_qty` | `decimal(18,4)` | NO |  | — | — |
| 16 | `after_total_cost` | `decimal(18,2)` | NO |  | — | — |
| 17 | `after_avg_cost` | `decimal(18,6)` | NO |  | — | — |
| 18 | `created_by` | `bigint` | NO |  | — | 创建人用户ID |
| 19 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_ledger_biz_date` | INDEX (BTREE) | `(tenant_id, book_id, biz_date, warehouse_id, sku_id)` |
| `idx_ledger_doc` | INDEX (BTREE) | `(tenant_id, book_id, doc_type, doc_id)` |
| `idx_ledger_wh_sku_time` | INDEX (BTREE) | `(tenant_id, book_id, warehouse_id, sku_id, created_at)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |

## 六、业务单据与草稿回收站域（Documents & Recycle Bin）

<a id="doc_recycle_index"></a>
### `doc_recycle_index` — 单据草稿回收站索引(仅DRAFT)

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `module_code` | `varchar(32)` | NO |  | — | PURCHASE/SALES/INVENTORY/FINANCE |
| 5 | `doc_type` | `varchar(32)` | NO |  | — | 单据类型编码 |
| 6 | `doc_id` | `bigint` | NO |  | — | — |
| 7 | `doc_no` | `varchar(64)` | NO |  | — | 单据编号 |
| 8 | `biz_date` | `date` | NO |  | — | 业务日期（YYYY-MM-DD） |
| 9 | `total_amount` | `decimal(18,2)` | NO |  | `0.00` | 单据总金额 |
| 10 | `created_by_name` | `varchar(64)` | NO |  | — | 原制单人 |
| 11 | `deleted_by` | `bigint` | NO |  | — | — |
| 12 | `deleted_by_name` | `varchar(64)` | NO |  | — | — |
| 13 | `deleted_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 逻辑删除时间（仅草稿单软删使用） |
| 14 | `expire_at` | `datetime(3)` | NO | IDX | — | deleted_at + 180天(对齐好生意6个月) |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_recycle_expire` | INDEX (BTREE) | `(expire_at)` |
| `idx_recycle_list` | INDEX (BTREE) | `(tenant_id, book_id, module_code, doc_type, deleted_at)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_recycle_doc` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, doc_type, doc_id)` |

<a id="inv_other_in"></a>
### `inv_other_in` — 其他入库单头

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：草稿可软删进回收站；过账禁删 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `doc_no` | `varchar(64)` | NO |  | — | 单据编号 |
| 5 | `biz_date` | `date` | NO |  | — | 业务日期（YYYY-MM-DD） |
| 6 | `warehouse_id` | `bigint` | NO |  | — | 仓库ID（关联 mst_warehouse.id） |
| 7 | `reason_enum_code` | `varchar(64)` | NO |  | — | 枚举 OTHER_IN_REASON 如 赠品/盘盈 |
| 8 | `handler_id` | `bigint` | YES |  | `NULL` | 经手人 |
| 9 | `total_qty` | `decimal(18,4)` | NO |  | `0.0000` | 单据总数量 |
| 10 | `total_amount` | `decimal(18,2)` | NO |  | `0.00` | 单据总金额 |
| 11 | `status` | `varchar(16)` | NO |  | `DRAFT` | DRAFT/PENDING_AUDIT/POSTED/REVERSED |
| 12 | `template_version` | `int` | NO |  | `1` | 录单时命中的模板版本号 |
| 13 | `remark` | `varchar(500)` | YES |  | `NULL` | 备注说明 |
| 14 | `ext_json` | `json` | YES |  | `NULL` | 单据表头自定义字段快照 |
| 15 | `submitted_by` | `bigint` | YES |  | `NULL` | 提交人用户ID |
| 16 | `submitted_at` | `datetime(3)` | YES |  | `NULL` | 提交时间（UTC） |
| 17 | `posted_by` | `bigint` | YES |  | `NULL` | 过账/审核人用户ID |
| 18 | `posted_at` | `datetime(3)` | YES |  | `NULL` | 过账/审核时间（UTC） |
| 19 | `deleted_at` | `datetime(3)` | YES |  | `NULL` | 仅DRAFT进回收站非空; POSTED强制为NULL |
| 20 | `version` | `int` | NO |  | `0` | 乐观锁版本号 |
| 21 | `created_by` | `bigint` | NO |  | — | 创建人用户ID |
| 22 | `created_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 创建时间（UTC DATETIME(3)） |
| 23 | `updated_by` | `bigint` | YES |  | `NULL` | 最后修改人用户ID |
| 24 | `updated_at` | `datetime(3)` | NO |  | `CURRENT_TIMESTAMP(3)` | 最后修改时间（UTC DATETIME(3)） |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_other_in_date_status` | INDEX (BTREE) | `(tenant_id, book_id, biz_date, status, deleted_at)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_other_in_no` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, doc_no)` |

<a id="inv_other_in_line"></a>
### `inv_other_in_line` — 其他入库单明细

- **隔离级别**：双边界（tenant_id + book_id） ｜ **写入策略**：标准读写 ｜ **引擎**：`InnoDB`（`utf8mb4_0900_ai_ci`）

| # | 字段名 | 类型 | 空 | 键 | 默认值 | 说明 |
|---:|---|---|:---:|:---:|---|---|
| 1 | `id` | `bigint` | NO | PK | — | 主键ID（应用层雪花算法生成） |
| 2 | `tenant_id` | `bigint` | NO | IDX | — | 租户ID（多租户硬隔离边界） |
| 3 | `book_id` | `bigint` | NO |  | — | 账套ID（多账套业务核算边界） |
| 4 | `doc_id` | `bigint` | NO |  | — | — |
| 5 | `line_no` | `int` | NO |  | — | 表体行号（从1递增） |
| 6 | `warehouse_id` | `bigint` | NO |  | — | 支持单仓继承表头或明细仓 |
| 7 | `sku_id` | `bigint` | NO |  | — | 商品ID（关联 mst_sku.id） |
| 8 | `unit_id` | `bigint` | NO |  | — | 计量单位ID（关联 mst_unit.id） |
| 9 | `qty` | `decimal(18,4)` | NO |  | — | 数量 |
| 10 | `unit_cost` | `decimal(18,6)` | NO |  | — | 单位成本 |
| 11 | `amount` | `decimal(18,2)` | NO |  | — | =round2(qty*unit_cost) |
| 12 | `remark` | `varchar(255)` | YES |  | `NULL` | 备注说明 |
| 13 | `ext_json` | `json` | YES |  | `NULL` | 表体自定义字段快照 |

**索引与约束：**

| 索引名 | 类型 | 包含列（按最左前缀顺序） |
|---|---|---|
| `idx_other_in_sku` | INDEX (BTREE) | `(tenant_id, book_id, sku_id)` |
| `PRIMARY` | PRIMARY KEY (BTREE) | `(id)` |
| `uk_other_in_line` | UNIQUE KEY (BTREE) | `(tenant_id, book_id, doc_id, line_no)` |
