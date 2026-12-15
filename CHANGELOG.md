# Changelog

本项目变更日志遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 规范，版本号遵循 [Semantic Versioning 2.0.0](https://semver.org/lang/zh-CN/)。  
对租户可见的发版摘要同步作为系统「功能更新日志（`SYS-35`）」内容来源。

## [Unreleased]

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
