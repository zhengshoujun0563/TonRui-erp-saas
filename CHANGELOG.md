# Changelog

本项目变更日志遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 规范，版本号遵循 [Semantic Versioning 2.0.0](https://semver.org/lang/zh-CN/)。  
对租户可见的发版摘要同步作为系统「功能更新日志（`SYS-35`）」内容来源。

## [Unreleased]

### Added
- **「生意通（ShengYiTong）」品牌视觉重塑**：
  - 全新商业级浅云灰蓝设计系统（`frontend/src/styles/theme.css`）、专属 SVG Logo（`BrandLogo.vue`）与 3D 磨砂玻璃商业视觉插画；
  - 重塑登录大屏（三演示租户一键切换：`XCTR` / `DEMO_B` / `INIT_DEMO`）、云白可折叠侧边栏与经营工作台实时 KPI 视图。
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
  - 前端新增 S1 全套 7 个商业级页面（客户与供应商、仓库/账户/组织、期初建账向导、系统设置中心、角色与权限、回收站与审计日志、平台租户运营）；
  - 扩展 ArchUnit 模块边界门禁（覆盖 `system`/`finance`）并新增全链路 MySQL 8.4 Testcontainers 集成测试 `S1SystemAndOpeningInitIntegrationTest`。

## [v0.1.0-s0] - 2026-12-15

### Added
- **S0 步行骨架（Walking Skeleton）**工程落地：
  - 新增 `deploy/docker-compose.yml`（MySQL 8.4 + Redis 7.4）与 `.env.example`；
  - 搭建 `backend/` 模块化单体（Java 21 + Spring Boot 4.1.3 + MyBatis-Plus 3.5.19 + Spring Security 7 + Spring Session Redis + Flyway），落盘全部 6 份 S0+S1 Flyway 迁移脚本（45 张表）；
  - 实现服务端多租户双边界防线（`TenantContextHolder` + `TenantLineInnerInterceptor` + 显式 `book_id`）、`Idempotency-Key` 幂等防重、只追加操作日志、草稿回收站、双租户演示种子（`XCTR` / `DEMO_B`）、登录会话、商品档案 CRUD 与 S0 首张真实单据「其他入库单」（8 步原子过账 + 移动加权成本 + 反审核防后续出库拦截）；
  - 新增 ArchUnit 架构边界门禁、移动加权/精度单测与 Testcontainers MySQL 8.4 双租户红队隔离集成测试；
  - 搭建 `frontend/`（Vue 3 + TypeScript + Vite 6 + Element Plus + VXE-Table），完成双租户登录、商品档案管理、VXE-Table 其他入库单录单/过账/反审核及实时库存结存展示；
  - 新增 `.github/workflows/ci.yml` 自动化 L1~L3 门禁流水线。

## [v0.0.1-blueprint] - 2026-12-15

### Added
- 完成进销存 SaaS 项目全套蓝图文档（`docs/README.md`、`docs/00~04`、`docs/adr/ADR-001~005`），通过三道蓝图质量门禁。
- 完成 S0+S1 数据库 Flyway DDL 契约（`docs/05-data-model-s0-s1.md`，6 份迁移脚本 / 45 张表）与可执行 OpenAPI 3.1 契约（`docs/06-openapi-s0-s1.yaml`，42 路径 / 62 操作）。
- 完成 Git 代码管理、四层 CI 门禁与 SemVer 版本迭代规范（`docs/07-git-and-release-workflow.md`）。
- 初始化单仓库基线配置（`.gitattributes`、`.gitignore`、`CHANGELOG.md`）。
