# 架构决策记录（Architecture Decision Records, ADR）

本目录按时间顺序沉淀本项目的核心架构与业务核算决策。所有 AI 角色在设计或编写代码前必须检索本目录；**未经产品负责人（PO）批准，不得私自违背已采纳（Accepted）的 ADR**。

如需推翻既有决策，禁止删除原文件，必须新建后续编号 ADR 并将旧文档状态更新为 `Superseded by ADR-xxx`。

## ADR 索引

| 编号 | 决策主题 | 状态 | 关联文档 |
|---|---|---|---|
| [ADR-001](./ADR-001-modular-monolith.md) | 后端采用模块化单体部署而非微服务 | Accepted | `01-technical-standards.md` |
| [ADR-002](./ADR-002-shared-schema-multitenancy.md) | 共享库共享表多租户与 `tenant_id` / `book_id` 双边界 | Accepted | `01-technical-standards.md`, `03-system-management.md` |
| [ADR-003](./ADR-003-db-transaction-and-row-lock.md) | 以 MySQL 事务、行锁与唯一幂等键保障账务强一致，不以 Redis 锁兜底 | Accepted | `01-technical-standards.md`, `04-trade-workflows.md` |
| [ADR-004](./ADR-004-inventory-costing-and-negative-stock.md) | 首版默认按仓库×商品移动加权平均计价，默认严格禁止负库存 | Accepted | `04-trade-workflows.md`, `03-system-management.md` |
| [ADR-005](./ADR-005-no-general-ledger-in-v1.md) | 首版聚焦业务进销存与往来对账，不含会计凭证与会计总账 | Accepted | `README.md`, `02-feature-map.md`, `04-trade-workflows.md` |
