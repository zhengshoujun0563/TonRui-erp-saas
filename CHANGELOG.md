# Changelog

本项目变更日志遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 规范，版本号遵循 [Semantic Versioning 2.0.0](https://semver.org/lang/zh-CN/)。  
对租户可见的发版摘要同步作为系统「功能更新日志（`SYS-35`）」内容来源。

## [Unreleased]

### Security
- **平台权限与租户老板解耦**：`platform:tenant:manage` 不再进入租户角色；仅 `PLATFORM:platform_admin`（可配置 `PLATFORM_OPERATORS`）登录后注入。
- **账套启用原子抢占**：`sys_book` 以 `init_status <> 'ENABLED'` 条件更新，并发第二次启用直接失败，避免期初双过账。
- **敏感字段服务端脱敏**：无库存成本权时成本/进价相关金额不返回；无联系方式权时手机号、身份证、银行账号脱敏。
- **数据权限闭环**：仓库、部门、业务员、往来单位、单据按个人覆盖优先、多角色取并集生效。列表、详情、新建、修改、过账、反审核、回收站和期初保存都会校验；范围外期初行保留不删；部分明细默认整单不可见，选项为过滤明细时只读且不能改单；账套启用要求数据范围为全部。

### Changed
- **全局字号对齐「好生意」默认 14px**：正文/表格/侧栏菜单/页签/表单控件统一上调；默认表格字号 `13→14`，较大/特大档位同步上移。
- **基础信息 16 大档案字段对齐「好生意」**：
  - Flyway `V20261221_10` 补齐部门/员工/仓库/单位/商品/往来单位/结算方式/账号/项目/地区/品牌/收入费用类型/往来商品编码/物流网点标准业务字段；
  - 后端实体与 CRUD 全量透传；前端各基础档案列表/表单同步露出（含条码辅码与类型、费用默认部门、物流月结账号等）。

### Added
- **档案参照与草稿单号**：单据上的档案选择改为可搜索、可新增并回写档案。采购订单、进货单、进货退货、付款单、其他入库单打开草稿即显示单据编号，保存沿用该号。
- **档案编码**：商品、客户、供应商、仓库、员工、账号、项目、商品分类新建时即显示编码；自动编码只读，保存沿用该号。
- **采购订单业务类型**：普通采购过账增加在途，进货入库；直运采购只在启用直运业务后可选，不进库存，仓库不可用，商品只允许劳务。
- **枚举档案「单据类型」**：系统预置与用户创建分开。单据类型使用好生意现网编码（蓝单 / 红单），挂住编码规则、审核和已开放单据的新建、过账。停用后不能再做新单，反审核不受影响；用户新增的枚举值不会变成新单据。
- **S2 采购闭环**：采购订单过账只增加在途；进货单分批入库并拦截超订单（可关），按含税金额立应付，专票且处理税金时库存成本取无税；进货退货按退货成本出库并先冲未核销应付、超出转预付；付款单部分核销含期初应付，余额转预付，预付冲应付不产生资金流水。附采购执行表、进货商品汇总和供应商对账单。过账带幂等键。
- **「生意通（ShengYiTong）」品牌视觉重塑**：
  - 全新商业级浅云灰蓝设计系统（`frontend/src/styles/theme.css`）、专属 SVG Logo（`BrandLogo.vue`）与 3D 磨砂玻璃商业视觉插画；
  - 重塑登录大屏（三演示租户一键切换：`DEMO_A` / `DEMO_B` / `INIT_DEMO`）、云白可折叠侧边栏与经营工作台实时 KPI 视图。
- **S1 平台层 + RBAC 四维权限 + 安全登录治理**：
  - 新增平台租户运营服务与接口（`/api/v1/platform/tenants`）：单事务一键开通租户/主账套/老板账号/预置角色/默认系统配置与基础档案，支持席位扩容与租户启停；
  - 实现 6 套预置角色与自定义角色授权、敏感字段脱敏控制、老板角色不可改（`ERR_IMMUTABLE_ROLE`）、禁撤最后老板（`ERR_LAST_OWNER_PROTECTED`）、成员席位管控、权限反查与 Redis/内存双模即时会话吊销强踢（`POST /api/v1/auth/sessions/{memberId}/kick`）；
  - 实现安全登录时间窗策略校验（`AUTH_LOGIN_TIME_DENIED`）。
- **S1 账套配置引擎 + 并发防重取号 + 回收站完整闭环**：
  - 完整实现业务选项（含 `AFTER_INIT` 启用后冻结）、审核流程开关（含待审单据拦截）、单据模板版本化与核心字段保护（`ERR_CORE_FIELD_PROTECTED`）、数据字典枚举管理、不可变审计日志分页检索；
  - 基于 MySQL 原子 `INSERT ... ON DUPLICATE KEY UPDATE + LAST_INSERT_ID()` 与 `REQUIRES_NEW` 独立事务实现并发零死锁零重号编码引擎；
  - 完整实现草稿回收站恢复回草稿与彻底清理闭环，以及「其他入库单」提交审核开关联动。
- **S1 全量基础档案 + 三类期初与单事务幂等正式启用**：
  - 补齐客户/供应商/兼任往来单位（含手机号脱敏、同名拦截、自动编码）、仓库、计量单位、商品分类、结算方式、现金银行账户、部门与员工全套 CRUD；
  - 新增 `finance` 核心台账（`fin_partner_balance` / `fin_ar_ap_bill` / `fin_account_balance` / `fin_cash_ledger`）与 `OpeningInitService`：支持三类期初录入、Apache POI `.xlsx` 模板导出与整批原子预校验导入、试算汇总及单事务幂等正式启用（落账 + 冻结核心选项 + 锁账至期初截止日）；
  - 前端全面对齐「畅捷通·好生意」原版布局、菜单命名与多页签交互：左侧一级窄导航 + 悬停多列分栏菜单（Mega-Menu）+ 顶部多页签工作区（Multi-Tab Bar，`keep-alive` 保活），拆分为 26 个原版命名独立页面（基础信息 8 页、库存核算 2 页、系统管理 15 页、平台租户管理 1 页）；
  - 扩展 ArchUnit 模块边界门禁（覆盖 `system`/`finance`）并新增全链路 MySQL 8.4 Testcontainers 集成测试 `S1SystemAndOpeningInitIntegrationTest`。

## [v0.1.0-s0] - 2026-12-15

### Added
- **S0 步行骨架（Walking Skeleton）**工程落地：
  - 新增 `deploy/docker-compose.yml`（MySQL 8.4 + Redis 7.4）与 `.env.example`；
  - 搭建 `backend/` 模块化单体（Java 21 + Spring Boot 4.1.3 + MyBatis-Plus 3.5.19 + Spring Security 7 + Spring Session Redis + Flyway），落盘全部 6 份 S0+S1 Flyway 迁移脚本（45 张表）；
  - 实现服务端多租户双边界防线（`TenantContextHolder` + `TenantLineInnerInterceptor` + 显式 `book_id`）、`Idempotency-Key` 幂等防重、只追加操作日志、草稿回收站、双租户演示种子（`DEMO_A` / `DEMO_B`）、登录会话、商品档案 CRUD 与 S0 首张真实单据「其他入库单」（8 步原子过账 + 移动加权成本 + 反审核防后续出库拦截）；
  - 新增 ArchUnit 架构边界门禁、移动加权/精度单测与 Testcontainers MySQL 8.4 双租户红队隔离集成测试；
  - 搭建 `frontend/`（Vue 3 + TypeScript + Vite 6 + Element Plus + VXE-Table），完成双租户登录、商品档案管理、VXE-Table 其他入库单录单/过账/反审核及实时库存结存展示；
  - 新增 `.github/workflows/ci.yml` 自动化 L1~L3 门禁流水线。

## [v0.0.1-blueprint] - 2026-12-15

### Added
- 完成进销存 SaaS 项目全套蓝图文档（`docs/README.md`、`docs/00~04`、`docs/adr/ADR-001~005`），通过三道蓝图质量门禁。
- 完成 S0+S1 数据库 Flyway DDL 契约（`docs/05-data-model-s0-s1.md`，6 份迁移脚本 / 45 张表）与可执行 OpenAPI 3.1 契约（`docs/06-openapi-s0-s1.yaml`，42 路径 / 62 操作）。
- 完成 Git 代码管理、四层 CI 门禁与 SemVer 版本迭代规范（`docs/07-git-and-release-workflow.md`）。
- 初始化单仓库基线配置（`.gitattributes`、`.gitignore`、`CHANGELOG.md`）。
