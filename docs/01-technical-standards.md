# 01. 技术栈规范与架构约束

> **定位**：本文件是项目所有 AI 角色共同遵守的**工程宪法**，固化 Java + Vue 企业级多租户进销存 SaaS 的架构视图、版本基线、多租户防线、账务一致性策略与工程规范。  
> **阶段边界**：本阶段仅定稿技术规范与 ADR，**不初始化工程骨架、不安装依赖、不写业务代码**。

---

## 1. 架构红线 vs 可替换选型

为了既保证账务与隔离不出错，又不把系统写死在单一工具上，所有技术约束分为两级：

| 级别 | 约束内容 | 变更流程 |
|---|---|---|
| **红线约束（不可违背）** | 1. 服务端解析 `tenant_id` 与 `book_id`，绝不信任前端传入租户标识<br>2. 金额/数量/单价/成本全程使用 `BigDecimal` + MySQL `DECIMAL`，禁浮点<br>3. 单据过账（库存+成本+往来+单据状态）必须在**同一 MySQL ACID 事务**内原子提交<br>4. 并发库存/往来正确性由数据库行锁与唯一约束兜底，不依赖 Redis 分布式锁<br>5. 已生效单据禁止物理删除与进草稿回收站，只能反审核（符合条件）或红字冲销<br>6. 跨限界上下文禁止直接 SQL 写对方业务表，必须调用领域服务接口<br>7. 首版不含会计凭证、科目与会计总账 | 必须起草新 ADR 并经产品负责人（PO）签字批准 |
| **可替换选型（允许演进）** | 前端组件库补丁版本、Excel 导出实现细节、浏览器打印样式模板、对象存储供应商、CI 运行器、日志采集后端 | 经 AI 技术架构评估兼容性后登记变更 |

---

## 2. 技术栈版本基线与开工锁定清单

| 层级 | 技术选型 | 版本策略与开工前核对项 | 用途与边界 |
|---|---|---|---|
| **后端语言与框架** | Java 21 LTS + Spring Boot 4.x 稳定版 + Maven | Spring Boot 4.x 要求 Java 17+，本项目锁定 **Java 21 LTS**；开工前锁定具体补丁版本并执行一次空骨架编译验证 | 模块化单体后端；统一承载认证、业务规则、单据状态机与事务 |
| **认证与授权** | Spring Security + Spring Session (`spring-boot-starter-session-data-redis`) | 随 Spring Boot 4.x BOM 管理版本 | 登录会话存 Redis；服务端鉴权（RBAC 功能权限 + 数据权限），不以隐藏菜单代替鉴权 |
| **数据访问与迁移** | MyBatis-Plus 3.5.13+（`mybatis-plus-spring-boot4-starter`）+ Flyway | **严禁混用** Boot 2/3 starter；自 3.5.9+ 起插件为可选依赖，开工前按 BOM 锁定多租户与乐观锁插件模块；所有表变更必须经 Flyway | MyBatis-Plus 负责常规 CRUD、租户防漏拦截器与乐观锁；复杂报表与对账允许手写规范 SQL（必须显式表别名 + 租户/账套条件） |
| **关系型数据库** | MySQL 8.4 LTS（InnoDB，UTF8MB4） | 锁定 MySQL 8.4 LTS 轨道；事务隔离级别默认 `REPEATABLE READ`（或按需 `READ COMMITTED` 配合显式行锁，见 ADR-003） | 唯一业务事实源（库存、往来、单据、日志、元数据） |
| **缓存与会话** | Redis 7.x | 仅存登录会话（Spring Session）及可随时重建的低风险读缓存（如枚举字典、模板元数据） | **禁止**作为库存/往来账务的唯一数据源或锁正确性前提 |
| **桌面 Web 前端** | Vue 3.4+ + TypeScript + Vite + Pinia + Vue Router | 启用严格 TypeScript (`strict: true`)；接口类型优先由 OpenAPI 契约生成 | 桌面浏览器端 SaaS 主应用 |
| **前端 UI 组件** | Element Plus + VXE-Table | Element Plus 承担普通表单、布局、弹窗、树菜单；**VXE-Table 仅用于高频键盘录入、行内编辑、合并表头与表尾汇总的单据明细**。开工前须核对 VXE-Table 所需特性（如虚拟滚动、键盘回车跳转、汇总行）对应的版本及免费/商业授权边界；不同时维护两套通用组件库 | 兼顾普通后台研发效率与 ERP 录单手感 |
| **导入导出与打印** | Apache POI（XSSF + SXSSF/SAX 流式）+ 浏览器 HTML/CSS `@media print` | EasyExcel 官方已进入维护模式，故采用 Apache POI；大批量导入导出按需开启 SXSSF 写入（并显式 `dispose()` 清理临时文件）与 SAX 读取 | 首版满足期初/档案/报表 Excel 读写与常规单据浏览器套打 |
| **暂不引入（延后）** | Uni-app 移动端、Lodop 打印控件、Aviator/QLExpress 规则引擎、微服务拆分、独立消息队列（Kafka/RabbitMQ）、会计总账 | 已在 ADR 与功能地图留扩展位，待实际客户验证后再按 ADR 引入 | 控制单人维护复杂度，保证首版按期交付 |

---

## 3. C4 架构分层视图

### 3.1 C4 Level 1：系统上下文（System Context）
```mermaid
flowchart TB
    TenantAdmin["企业管理员\n(系统配置/权限/初始化/锁账)"] --> System["多租户进销存 SaaS\n(桌面 Web + 单体 API)"]
    BizStaff["业务人员\n(采购/销售/库管/出纳)"] --> System
    PlatformOps["平台运营(产品负责人)\n(租户开通/套餐/运维备份)"] --> System
    System -->|"Excel导入导出"| LocalOffice["本地办公软件\n(Excel/浏览器打印)"]
```

### 3.2 C4 Level 2：容器架构（Container）
```mermaid
flowchart LR
    Browser["桌面浏览器\nVue 3 + Element Plus + VXE-Table"] -->|"HTTPS 同域 /api/v1/*"| Nginx["反向代理 / 静态托管\n(Nginx / Gateway)"]
    Nginx -->|"静态资源"| StaticDist["Vue 3 构建产物"]
    Nginx -->|"反向代理"| Backend["Spring Boot 4.x 模块化单体\n(Java 21 LTS)"]
    Backend -->|"ACID 事务 / 主数据与账本"| MySQL["MySQL 8.4 LTS (InnoDB)\n共享库共享表 + 定时备份"]
    Backend -->|"Spring Session / 低风险缓存"| Redis["Redis 7.x"]
```

### 3.3 C4 Level 3：单体内部领域模块组件与依赖方向（Component）
后端按 DDD 限界上下文拆分为清晰的 Java 包/Maven 子模块，**严格禁止循环依赖，禁止跨模块直接操作对方数据库表**：

```mermaid
flowchart TB
    subgraph SharedKernel [共享内核与基础设施]
        Common["common-core\n(统一响应/错误码/BigDecimal工具/上下文)"]
        TenantSec["platform-security\n(租户解析/RBAC/数据权限/幂等/审计)"]
    end

    subgraph Foundation [支撑域]
        SysCfg["module-system\n(选项/审核/模板/编码/锁账/期初/审计)"]
        MasterData["module-master\n(商品/客户/供应商/仓库/单位/账户)"]
    end

    subgraph CoreTrade [核心业务域]
        DocEngine["module-document\n(统一单据状态机/来源追溯/冲销骨架/草稿回收站)"]
        Purchase["module-purchase\n(采购订单/进货/进货退货)"]
        Sales["module-sales\n(销售订单/销货/销货退货)"]
        Inventory["module-inventory\n(库存流水/现存量/移动加权成本/调拨/盘点)"]
        Finance["module-finance\n(应收应付/收付款/往来核销/资金流水)"]
    end

    Purchase --> DocEngine
    Sales --> DocEngine
    Inventory --> DocEngine
    Finance --> DocEngine
    Purchase --> Inventory
    Purchase --> Finance
    Sales --> Inventory
    Sales --> Finance
    Inventory --> MasterData
    Finance --> MasterData
    Purchase --> MasterData
    Sales --> MasterData
    DocEngine --> SysCfg
    CoreTrade --> TenantSec
    Foundation --> TenantSec
    TenantSec --> Common
```

**模块通信铁律**：
- `module-purchase` / `module-sales` 生效时，**不能直接 `UPDATE inv_stock_balance`**，必须调用 `InventoryPostingFacade`（同一 Spring `@Transactional` 事务内执行）。
- `module-inventory` 与 `module-finance` 互不直接依赖，由单据应用服务（如 `PurchaseReceiptPostingService`）在同一事务边界内编排调用。
- 跨菜单复用的底层能力（如「客户价格设置」同时出现在销售管理与客户中心）只归属一个上下文（如 `module-sales` 价格域或 `module-master` 价格子域），前端路由可多入口挂载，后端只保留一套接口与表。

---

## 4. 多租户与双边界数据隔离防线（对应 ADR-002）

本项目采用**共享数据库、共享表结构**多租户模式，并从第一天起严格区分两层隔离边界：
- **`tenant_id`（企业租户边界）**：SaaS 商业与安全硬隔离边界，绝不允许任何业务数据跨租户可见或关联。
- **`book_id`（账套业务边界）**：企业内部的独立业务核算单元（期初、单据、库存、往来、锁账日期均归属账套）。首版每家企业默认创建 1 个主账套，不开放租户自助增建/切换账套界面，但全库表结构与服务上下文完整保留 `book_id`。

### 四道纵深隔离防线
1. **防线一：服务端可信上下文解析**
   - 用户登录后，后端校验其与目标企业的有效成员关系（`sys_tenant_member`），将 `(userId, tenantId, bookId, roleIds, dataScope)` 写入服务端 Spring Session（Redis）。
   - 每个请求经 Filter 绑定到 `TenantBookContext`（`ThreadLocal` 或 Java 21 `ScopedValue`，请求结束必清理）。
   - **禁止**从请求参数、Query 或 JSON Body 直接信任 `tenant_id` / `book_id`；若未来开放多账套切换，也必须经服务端二次校验成员对该账套的授权。
2. **防线二：MyBatis-Plus 租户插件兜底**
   - 配置 `TenantLineInnerInterceptor` 自动追加 `tenant_id = ?`，仅对平台级元表（如 `plt_tenant`、`plt_user`、`sys_idempotency_key` 按需配置）显式声明 `ignoreTable`。
   - **已知边界（已核对官方文档）**：插入需配合 `MetaObjectHandler` 自动填充 `tenant_id` 与 `book_id`；自定义多表 SQL 必须给每张表写明确别名且使用标准 `INNER JOIN / LEFT JOIN`。
3. **防线三：数据库结构级复合约束**
   - 所有业务表同时含 `tenant_id BIGINT NOT NULL` 与 `book_id BIGINT NOT NULL`。
   - 所有业务唯一键必须是复合键，例如 `UNIQUE KEY uk_sku_code (tenant_id, book_id, sku_code)`、`UNIQUE KEY uk_doc_no (tenant_id, book_id, doc_type, doc_no)`。
   - 关键父子引用（如单据头与明细行、核销单与应收应付单）建复合索引并按需施加复合外键或服务端同账套归属断言，防止跨租户拼装外键 ID。
4. **防线四：复杂查询、报表与导出强制隔离测试**
   - 凡绕过单表 Mapper 的复杂统计 SQL、Excel 导入导出、异步任务，必须显式传入 `tenant_id` 与 `book_id`，并在 Testcontainers 集成测试中执行「租户 A / 租户 B 同库双租户交叉越权用例」。

---

## 5. 数据精度、事务边界与并发一致性防线（对应 ADR-003 / ADR-004）

### 5.1 数值精度与舍入规范
| 业务维度 | MySQL 字段类型 | Java 类型 | 舍入模式与规则 |
|---|---|---|---|
| 业务数量（基本单位） | `DECIMAL(18, 4)` | `BigDecimal` | `RoundingMode.HALF_UP`，允许小数计量商品（如公斤、米） |
| 单价 / 单位成本 | `DECIMAL(18, 6)` | `BigDecimal` | 移动加权平均成本保留 6 位小数，减少连续出库累计误差 |
| 金额（含税/未税/往来/资金） | `DECIMAL(18, 2)` | `BigDecimal` | 财务对账金额统一 2 位小数；**明细行先按 2 位舍入，单据头总金额严格等于明细行金额之和**；全量清仓出库时，最后一次出库成本强制取「当前剩余库存成本总额」以消除尾差（保证数量归零时成本余额同步归零） |
| 税率 / 折扣率 | `DECIMAL(8, 6)` | `BigDecimal` | 以小数存储（如 `0.130000` 表示 13%） |

### 5.2 单据生效原子事务与防死锁协议
以「单据审核/生效（Post）」为例，服务端执行严格 8 步顺序：
1. **幂等拦截**：检查请求头 `Idempotency-Key`（必传 UUID），向 `sys_idempotency_key (tenant_id, book_id, idempotency_key)` 插入或命中已处理记录（唯一键冲突则直接返回首次结果或 `409 Conflict`）。
2. **锁账校验**：读取账套当前锁账日期（`book_lock_date`），校验 `doc.biz_date > book_lock_date`，否则抛出 `ERR_PERIOD_LOCKED`。
3. **锁定单据头**：`SELECT ... FROM <doc_header> WHERE tenant_id=? AND book_id=? AND id=? FOR UPDATE`，校验当前状态允许流转至 `POSTED` 且版本一致。
4. **锁定上游来源明细（若有）**：按 `(source_doc_id, source_line_id)` 升序加行锁，校验 `fulfilled_qty + current_qty <= source_qty`，防分批超量履约。
5. **固定顺序锁定库存余额行（若有库存变动）**：将本次涉及的 `(warehouse_id, sku_id)` 去重并按 `warehouse_id ASC, sku_id ASC` **全局升序排序**，逐行 `SELECT ... FOR UPDATE`（不存在则通过 `INSERT ... ON DUPLICATE KEY` 先初始化余额行再锁），杜绝交叉锁死锁。
6. **核算与落账**：
   - 出库类校验 `on_hand_qty - out_qty >= 0`（首版默认禁止负库存，详见 ADR-004）；
   - 重算或结转移动加权成本，更新 `inv_stock_balance`，追加不可变流水 `inv_stock_ledger`；
   - 涉及往来或资金时，按 `partner_id ASC` / `account_id ASC` 锁定往来或资金余额行，更新余额并写入不可变明细流水（`fin_ar_ap_bill` / `fin_cash_ledger`）。
7. **写状态与审计**：更新单据头为 `POSTED`、`posted_by`、`posted_at`，记录不可篡改操作日志 `sys_audit_log`。
8. **提交事务**：任一步骤失败全部回滚，确保不存在“库存扣了但应收没生成”的半截账。

> **关于 Redis 与分布式锁的红线**：不引入 Redisson 锁作为账务正确性的前置依赖。单库 MySQL 行锁 + 固定加锁顺序 + 幂等唯一键已能在单体部署下提供更强、更简单且无“锁过期脑裂”风险的 ACID 一致性。

---

## 6. 核心实体关系蓝图（ERD 轮廓）

```mermaid
erDiagram
    PLT_TENANT ||--o{ SYS_BOOK : owns
    PLT_TENANT ||--o{ SYS_TENANT_MEMBER : has
    SYS_BOOK ||--o{ SYS_BOOK_OPTION : configures
    SYS_BOOK ||--o{ SYS_PERIOD_LOCK : locks
    SYS_BOOK ||--o{ SYS_DOC_TEMPLATE : customizes
    SYS_BOOK ||--o{ MST_SKU : defines
    SYS_BOOK ||--o{ MST_WAREHOUSE : defines
    SYS_BOOK ||--o{ MST_PARTNER : defines
    SYS_BOOK ||--o{ MST_ACCOUNT : defines

    DOC_PURCHASE_ORDER ||--o{ DOC_PURCHASE_RECEIPT : fulfills
    DOC_PURCHASE_RECEIPT ||--o{ INV_STOCK_LEDGER : generates
    DOC_PURCHASE_RECEIPT ||--o{ FIN_AR_AP_BILL : generates

    DOC_SALES_ORDER ||--o{ DOC_SALES_DELIVERY : fulfills
    DOC_SALES_DELIVERY ||--o{ INV_STOCK_LEDGER : generates
    DOC_SALES_DELIVERY ||--o{ FIN_AR_AP_BILL : generates

    INV_STOCK_BALANCE ||--o{ INV_STOCK_LEDGER : tracks
    FIN_PAYMENT_RECEIPT ||--o{ FIN_WRITEOFF_DETAIL : allocates
    FIN_AR_AP_BILL ||--o{ FIN_WRITEOFF_DETAIL : settled_by
    FIN_PAYMENT_RECEIPT ||--o{ FIN_CASH_LEDGER : changes
```

### 通用表结构规范
- **主键**：全局唯一雪花 ID（`BIGINT`），禁用自增 ID 暴露业务单量。
- **双边界字段**：除平台元表外，每张表强制包含 `tenant_id BIGINT NOT NULL`、`book_id BIGINT NOT NULL`。
- **审计与并发字段**：`version INT NOT NULL DEFAULT 0`（乐观锁）、`created_by BIGINT`、`created_at DATETIME(3)`、`updated_by BIGINT`、`updated_at DATETIME(3)`。
- **删除策略分离**：
  - **基础档案**：仅允许「停用（`status = DISABLED`）」；无任何历史引用时方可标记软删。
  - **草稿单据**：允许进入「单据回收站」（`deleted_at` 非空），支持恢复或彻底清除。
  - **已生效单据与所有账本流水（库存流水、往来单、核销明细、资金流水、操作日志）**：**严禁物理删除与逻辑删除**，属于只追加（Append-Only）或状态机驱动（`POSTED → REVERSED`）记录。

---

## 7. OpenAPI 3.x 契约与工程编码规范

### 7.1 REST API 路径与响应约定
- **版本前缀**：`/api/v1/{domain-plural}`，如 `/api/v1/skus`、`/api/v1/purchase-receipts`。
- **动作端点**：状态机流转采用明确动词子资源：`POST /api/v1/purchase-receipts/{id}/submit`、`.../post`、`.../unpost`、`.../reverse`。
- **统一响应体**：
  ```json
  {
    "code": "OK",
    "message": "success",
    "data": {},
    "traceId": "0194f3a8c91d7b2a"
  }
  ```
- **统一分页参数与返回**：`?page=1&size=20&sort=bizDate,desc`（`size` 服务端硬上限 `200`）；返回 `{ items, total, page, size }`。
- **标准错误码前缀**：
  - `401 AUTH_UNAUTHENTICATED` / `403 AUTH_FORBIDDEN`（含跨租户与数据权限拦截）
  - `409 ERR_IDEMPOTENCY_CONFLICT` / `ERR_OPTIMISTIC_LOCK`
  - `422 ERR_PERIOD_LOCKED`、`ERR_OVER_RECEIPT`、`ERR_OVER_DELIVERY`、`ERR_NEGATIVE_STOCK`、`ERR_OVER_WRITEOFF`、`ERR_POSTED_DOC_DELETE_FORBIDDEN`、`ERR_DOC_HAS_DOWNSTREAM`、`ERR_UNPOST_SUBSEQUENT_OUTBOUND`、`ERR_DOC_PARTIAL_PERM_READONLY`
- **日期与时区**：业务日期（`bizDate`）使用 ISO `YYYY-MM-DD`（不带时区偏移，避免跨时区漂移到前一天导致锁账误判）；时间戳（`createdAt`/`postedAt`）统一 UTC 毫秒存储、API 输出 ISO-8601。

### 7.2 命名与 Flyway 迁移规范
- **数据库**：小写蛇形 `snake_case`，按上下文加前缀：`plt_`（平台）、`sys_`（系统管理）、`mst_`（基础档案）、`pur_`（采购）、`sal_`（销售）、`inv_`（库存）、`fin_`（资金往来）。
- **Flyway 脚本**：`V{YYYYMMDD}_{序号}__{简短英文描述}.sql`，例如 `V20261220_01__init_tenant_and_book.sql`。已发布迁移文件禁止事后修改，只能追加新迁移。
- **结构化日志**：JSON 格式输出，每条请求日志 MDC 必带 `traceId`、`tenantId`、`bookId`、`userId`、`endpoint`；严禁打印明文密码、Session Token 或银行卡完整敏感信息。

### 7.3 推荐项目目录结构（供后续 S0 步行骨架创建时引用）
```text
E:\SET\
├── docs/                           # 蓝图与规格（唯一事实源）
│   ├── README.md                   # 项目总览、统一语言、限界上下文、RAID、切片路线
│   ├── 00-ai-collaboration.md      # AI 协作与研发治理手册
│   ├── 01-technical-standards.md   # 本文件
│   ├── 02-feature-map.md           # 八大模块功能地图与截图对照
│   ├── 03-system-management.md     # 系统管理详细规格
│   ├── 04-trade-workflows.md       # 进销存采销库资闭环规格
│   └── adr/                        # 架构决策记录（ADR-001 ~ ADR-xxx）
├── backend/                        # [后续 S0 创建] Java 21 + Spring Boot 4.x 模块化单体
│   ├── pom.xml
│   └── src/main/java/com/set/erp/
│       ├── common/                 # 共享内核
│       ├── platform/               # 租户/认证/RBAC/数据权限/幂等
│       ├── system/                 # 选项/模板/编码/锁账/期初/审计
│       ├── master/                 # 商品/仓库/客户/供应商/单位/账户
│       ├── document/               # 统一单据骨架、状态机与草稿回收站
│       ├── purchase/               # 采购域
│       ├── sales/                  # 销售域
│       ├── inventory/              # 库存与成本核算域
│       └── finance/                # 应收应付/收付款/核销/资金域
├── frontend/                       # [后续 S0 创建] Vue 3 + TypeScript + Vite
│   └── src/
│       ├── api/                    # OpenAPI 生成的类型与请求客户端
│       ├── components/             # 通用表单、动态单据渲染器、VXE-Table 录单封装
│       ├── views/                  # 按业务域组织的页面（多菜单路由可复用同一视图）
│       └── stores/                 # Pinia 会话/权限/菜单状态
└── deploy/                         # [后续 S0 创建] docker-compose.yml（本地 MySQL+Redis）、Nginx、备份脚本
```

---

## 8. 测试金字塔、部署基线与上线前核对清单

### 8.1 测试金字塔（质量左移）
1. **单元测试（JUnit 5）**：覆盖移动加权平均算法、清仓尾差归零、税额计算、状态机合法转换、编码规则生成、BDD 数值公式断言。
2. **集成测试（Spring Boot Test + Testcontainers 真实 MySQL 8.4 & Redis）**：
   - **必测多租户隔离**：双租户同表数据交叉读取/修改/删除/导出全部被拒；
   - **必测事务与并发**：多线程并发扣减同一仓库同一商品不产生负库存、不死锁；同 `Idempotency-Key` 并发重放只记一次账；单据生效中途抛异常全回滚。
3. **端到端测试（Playwright）**：覆盖登录 → 录采购单 → VXE-Table 键盘录进货单明细生效 → 销货 → 核销 → 月结锁账拦截的真实浏览器流程。

### 8.2 本地与生产部署基线
- **Windows 本地开发**：Docker Compose 一键起 MySQL 8.4 LTS + Redis 7.x；前后端本地热启动（Vite 代理 `/api` 至 Spring Boot，保持同域 Cookie 行为与生产一致）。
- **生产部署（首版）**：同域部署（Nginx 托管 Vue 静态资源 + 反向代理后端单体容器）+ 托管 MySQL 8.4 + 托管 Redis。
- **备份与恢复演练（平台级）**：首版不开放租户自助备份恢复，由平台执行「每日全量快照 + MySQL Binlog 实时归档（支持 PITR 按时间点恢复）」，并在正式接收付费客户前完成至少 1 次异地/新实例恢复演练并记录 RTO/RPO。

### 8.3 开工与上线前兼容性及隔离检查清单
- [ ] Java 21 + Spring Boot 4.x + `mybatis-plus-spring-boot4-starter` + Flyway + Spring Session Redis 空骨架启动通过。
- [ ] VXE-Table 目标版本已核对虚拟滚动、键盘回车跳转、表尾汇总行及授权许可，不引入商业未授权模块。
- [ ] MyBatis-Plus 租户拦截器 + `MetaObjectHandler` + 复杂 JOIN 别名 SQL 经双租户 Testcontainers 用例验证通过。
- [ ] 所有金额/数量/成本列为 `DECIMAL`，无任何 `DOUBLE`/`FLOAT` 列。
- [ ] 已生效单据与流水表无物理/软删除 API，且所有 `post/unpost/reverse` 接口强制校验 `Idempotency-Key` 与锁账日期。
