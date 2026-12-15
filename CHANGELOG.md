# Changelog

本项目变更日志遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 规范，版本号遵循 [Semantic Versioning 2.0.0](https://semver.org/lang/zh-CN/)。  
对租户可见的发版摘要同步作为系统「功能更新日志（`SYS-35`）」内容来源。

## [Unreleased]

## [v0.0.1-blueprint] - 2026-12-15

### Added
- 完成进销存 SaaS 项目全套蓝图文档（`docs/README.md`、`docs/00~04`、`docs/adr/ADR-001~005`），通过三道蓝图质量门禁。
- 完成 S0+S1 数据库 Flyway DDL 契约（`docs/05-data-model-s0-s1.md`，6 份迁移脚本 / 45 张表）与可执行 OpenAPI 3.1 契约（`docs/06-openapi-s0-s1.yaml`，42 路径 / 62 操作）。
- 完成 Git 代码管理、四层 CI 门禁与 SemVer 版本迭代规范（`docs/07-git-and-release-workflow.md`）。
- 初始化单仓库基线配置（`.gitattributes`、`.gitignore`、`CHANGELOG.md`）。
