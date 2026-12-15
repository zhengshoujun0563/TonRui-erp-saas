# 07. 代码管理、CI 门禁与版本迭代规范

> **定位**：为「1 位人类 PO + 多角色 AI 协作」的多租户进销存 SaaS 建立轻量化、零歧义、强可回溯的 **Git 代码管理、自动化质量门禁、数据库演进与版本发布规范**。  
> **适用范围**：`E:\SET` 单仓库（Monorepo）下的全部文档（`docs/`）、契约、后端（`backend/`）、前端（`frontend/`）与部署配置（`deploy/`）。

---

## 1. 仓库形态与工程基线（Monorepo）

### 1.1 单仓库目录治理
本项目采用 **单一 Git 仓库（Monorepo）** 同步管理架构文档、接口契约、数据库迁移与前后端代码，确保「一次功能迭代 = 文档/契约 + DDL + 后端 + 前端 + 测试」处于同一原子变更边界内，杜绝前后端跨仓版本错配：

```text
E:\SET/
├── docs/                  # 蓝图、ADR、DDL 契约、OpenAPI 契约（唯一事实源）
├── backend/               # Java 21 + Spring Boot 4 模块化单体（含 Flyway SQL）
├── frontend/              # Vue 3 + TypeScript + Vite + Element Plus + VXE-Table
├── deploy/                # docker-compose、Nginx、备份脚本与环境样例
├── .github/workflows/     # （或自建 CI）自动化门禁流水线定义
├── .gitattributes         # 强制 LF 换行与二进制识别（防 Flyway 校验和漂移）
├── .gitignore             # 严禁提交密钥、编译产物、本地数据卷
└── CHANGELOG.md           # 版本变更日志（同时作为 SYS-35 功能更新日志源头）
```

### 1.2 跨平台换行符与敏感文件红线
1. **`.gitattributes` 强制 LF（Windows 开发必配）**：
   - Flyway 通过计算 `V*.sql` 的文件内容校验和（Checksum）判断脚本是否被篡改。若 Windows 提交 `CRLF` 而 Linux CI/容器检出 `LF`，将直接触发 Flyway 启动失败。
   - **硬约束**：仓库根目录必须在 `git init` 当天写入 `.gitattributes`：
     ```gitattributes
     * text=auto eol=lf
     *.sql text eol=lf
     *.yaml text eol=lf
     *.yml text eol=lf
     *.sh text eol=lf
     *.bat text eol=crlf
     *.ps1 text eol=crlf
     ```
2. **密钥与本地状态零入库**：
   - `.env`、`.env.local`、`application-local.yml`、数据库密码、Redis 密码、私钥证书、MySQL/Redis 持久化目录、`.idea/`、`node_modules/`、`target/`、`dist/` 一律进 `.gitignore`。
   - 仓内仅提供脱敏模板 `.env.example` 与 `application-dev.yml.example`。
3. **依赖锁文件必须入库**：
   - 后端锁定 `pom.xml`（显式固定 Spring Boot 4 / MyBatis-Plus / VXE 兼容补丁版本，禁止使用 `LATEST`/`RELEASE` 动态版本）；
   - 前端锁定 `pnpm-lock.yaml`（统一使用 `pnpm`，禁止混用 `npm`/`yarn` 产生多份锁文件）。

---

## 2. 分支模型与合入策略（精简 Trunk-Based）

> **设计原则**：1 人 PO + AI 团队不采用冗重的双主干 GitFlow（`develop` + `release` + `main` 极易产生冲突与陈旧分支），采用 **单一主干 `main` + 短生命周期任务分支 + 不可变发布标签（Tag）**。

### 2.1 分支类型与生命周期

| 分支名称 | 性质 | 切出源头 | 合并目标 | 最长存活周期 | 说明 |
|---|---|---|---|---|---|
| `main` | **受保护唯一主干** | 仓库初始 | — | 永久 | 任意时刻必须保证：可编译、全量单测与双租户隔离集成测试通过、可打 Tag 发布 |
| `feat/s{N}-{slug}` | 功能分支 | `main` | `main` | ≤ 3 天 | 严格对应一张任务卡（如 `feat/s1-opening-balance`、`feat/s2-purchase-receipt`） |
| `fix/{slug}` | 日常缺陷分支 | `main` | `main` | ≤ 1 天 | 非紧急 Bug 修复（如 `fix/sku-cost-masking`） |
| `docs/{slug}` | 蓝图/契约分支 | `main` | `main` | ≤ 2 天 | 文档、ADR、OpenAPI/DDL 契约变更 |
| `chore/{slug}` | 工程/依赖分支 | `main` | `main` | ≤ 1 天 | 依赖升级、CI、Docker Compose 调整 |
| `hotfix/v{x.y.z}-{slug}` | **生产紧急热修** | 生产故障对应 `Tag` | 打新 Patch Tag 并回合并 `main` | ≤ 4 小时 | 仅限 P0 生产故障（串租户/算错账/无法登录/锁账绕过） |

### 2.2 合入纪律与 AI 操作红线
1. **禁止直接在 `main` 上进行多文件业务开发**：即使是单人 + AI，也要在短期分支上完成变更与自检，再由 PO 审阅 Diff 后合入 `main`。
2. **合入方式统一为 `Squash and Merge`（功能/修复分支）**：
   - 将单张任务卡的多次过程提交压缩为 `main` 上一条原子提交，保证历史清晰线性；一旦发现某任务卡引入回归，可一行 `git revert <commit>` 干净回撤。
   - **例外**：`hotfix/*` 回合并 `main` 时可采用普通 Merge Commit 或 Cherry-Pick，确保故障修复记录清晰可追踪。
3. **AI Git 操作绝对禁令**：
   - 严禁 AI 对远程已推送分支执行 `git push --force` / `git reset --hard` / `git filter-branch`；
   - 严禁 AI 绕过钩子使用 `--no-verify` 强行提交；
   - 严禁 AI 擅自修改已打过发布 Tag 的 Flyway 迁移脚本。

---

## 3. 提交信息规范（Conventional Commits）

所有合入 `main` 的提交必须遵循 **Conventional Commits**，以便自动生成 `CHANGELOG.md` 并精准定位变更影响域：

```text
<type>(<scope>): <简明中文或英文动词短语，不超过 60 字>

[可选正文：说明「为什么这样改」、是否涉及 DDL 迁移或配置项变更]

[可选脚注：Refs: S1-T04 | ADR-004 | BREAKING CHANGE: ...]
```

### 3.1 `type` 与 `scope` 枚举白名单
- **`type`**：
  - `feat`：新业务功能或新接口
  - `fix`：缺陷修复（需附回归测试用例说明）
  - `docs`：仅文档、ADR、注释更新
  - `contract`：OpenAPI 契约（`06-*.yaml`）或 DDL 契约变更
  - `refactor`：不改变外部行为的内部结构重构
  - `test`：补充或修复单测、Testcontainers 集成测试、Playwright E2E
  - `chore`：构建、依赖、Docker、CI 配置
  - `perf`：查询索引优化、并发性能调优
- **`scope`**：与 `01-technical-standards.md` 模块边界一一对应：
  - `platform` / `system` / `master` / `doc` / `purchase` / `sales` / `inventory` / `finance`
  - `frontend` / `ddl` / `openapi` / `deploy` / `ci` / `docs`

**示例**：
- `contract(openapi): 补齐 S1 期初试算与正式启用接口契约`
- `feat(inventory): 实现其他入库单 8 步原子过账与移动加权成本更新`
- `fix(system): 拦截部分明细无权限单据的编辑与反审核操作`

---

## 4. 自动化 CI 质量门禁（合入 `main` 与发版必过）

每条任务分支发起 PR / 合入 `main` 前，本地与 CI 必须按以下四层顺序执行，**任一层失败即阻断合入**：

| 门禁层级 | 检查内容 | 触发时机 | 失败处理 |
|---|---|---|---|
| **L1 静态与契约门禁** | 1. OpenAPI YAML 语法与 `$ref` 完整性校验；<br>2. 前端 `pnpm typecheck` (`tsc --noEmit`) + ESLint；<br>3. 后端 `mvn test-compile` + ArchUnit 架构规则校验（**阻断跨模块直连对方数据库表**）；<br>4. 检查无 `DOUBLE`/`FLOAT` 金额列、无明文密钥泄露 | 每次 Push / PR | 立即退回修改 |
| **L2 单元测试门禁** | 1. 后端 JUnit 5 单测（涵盖 6 条账务不变量、`BigDecimal` 舍入、专票价税分离、退货成本异常兜底、T0~T10 黄金对账公式）；<br>2. 前端关键纯逻辑（金额/税额联动、权限脱敏指令）Vitest 单测 | 每次 Push / PR | 立即退回修改 |
| **L3 集成与安全门禁** | 1. **Testcontainers (MySQL 8.4 + Redis 7)** 从零执行全部 Flyway 迁移脚本验证；<br>2. **双租户红队隔离测试**（租户 A 越权查/改/删/过账租户 B 资源 100% 返回 403/404）；<br>3. 并发出库防负库存与防死锁集成测试；<br>4. `Idempotency-Key` 重复点击幂等测试 | 每次 PR 合入 `main` 前 | 阻断合入（P0 红线） |
| **L4 端到端与制品构建** | 1. Playwright 核心路径 E2E（登录→建档案→期初启用→采销过账→锁账拦截）；<br>2. 后端可执行 JAR + 前端静态包构建与 Docker 镜像打标（`set-app:{git-sha}` / `set-app:{semver}`） | 每次切片里程碑封版 & 发版 Tag | 禁止发布 |

---

## 5. 版本迭代体系（SemVer 2.0 × 垂直切片路线）

### 5.1 语义化版本号规则（`vMAJOR.MINOR.PATCH[-prerelease]`）
- **开发期（S0 ~ S4，未正式对外商用）**：采用 `0.x.y` 预发里程碑版本号，每个切片通过 Stage-Gate 验收后打不可变 Git Tag：

| 版本 Tag | 对应切片 | 里程碑验收基线（摘自 `README.md` §6） |
|---|---|---|
| `v0.0.1-blueprint` | 蓝图封版 | 全套文档 `00~07` + `ADR-001~005` + S0/S1 DDL 与 OpenAPI 契约冻结 |
| `v0.1.0-s0` | **S0 步行骨架** | 双租户同库登录、Testcontainers 串租户全拦截、商品 CRUD + 其他入库单过账跑通 |
| `v0.2.0-s1` | **S1 系统与期初** | 选项/审核/四维权限/模板/编码/全基础档案 + 三类期初导入试算并「正式启用」+ 草稿回收站 |
| `v0.3.0-s2` | **S2 采购闭环** | 采购订单→进货→进退→付款核销，T1~T3 均价/应付/银行余额逐笔算平 |
| `v0.4.0-s3` | **S3 销售闭环** | 销售订单→销货（禁负库存/并发锁）→销退→收款核销，T5~T7 应收/资金/毛利平账 |
| `v0.5.0-s4` | **S4 完备与锁账** | 调拨/盘点/成本调整/收发存报表/日结月结反锁账 + T0~T10 全链路零误差 + E2E 全绿 |
| **`v1.0.0`** | **首版正式 GA** | 生产环境首版上线，完成全量安全/性能/备份恢复演练 |

- **上线后（`>= v1.0.0`）**：
  - **`MAJOR`（如 `v2.0.0`）**：不兼容 API 破坏性升级（同步升 `/api/v2`）、重大商业架构变更（如引入会计总账模块）；
  - **`MINOR`（如 `v1.1.0`）**：向后兼容的新功能模块（如多单位换算、批次/保质期、二期自定义报表）；
  - **`PATCH`（如 `v1.0.1`）**：向后兼容的缺陷修复、安全补丁、性能优化与数据校准脚本。

### 5.2 四维版本号联动规则（防止「只改代码忘了升契约/模板」）

| 变更场景 | 应用版本 (`Tag`) | API 路径版本 | Flyway 版本 (`V*.sql`) | 单据模板版本 (`template_version`) |
|---|---|---|---|---|
| 修复业务逻辑 Bug（无表结构/接口改动） | `PATCH +1` | 不变 (`/api/v1`) | 不新增 | 不变 |
| 新增字段（可选）或新增接口 | `MINOR +1` | 不变 (`/api/v1`) | 新增 `V{YYYYMMDD}_{NN}__*.sql` | 若单据表单增列，租户保存时自动 `+1` |
| 修改/删除接口必填字段或改语义 | `MAJOR +1`（禁止在 v1 内破坏） | 升 `/api/v2` 并保留旧版过渡 | Expand-Contract 两阶段迁移 | 兼容历史 `ext_json` 快照 |
| 仅租户管理员调整单据显隐/必填 | 不变 | 不变 | 不变 | 该租户对应单据 `template_version + 1` |

### 5.3 迭代节奏（单切片内部微循环）
每个垂直切片（S0~S4）按「**契约先行 → 后端闭环 → 前端联调 → 账务对账与安全红队 → 封版打 Tag**」五步推进，每张任务卡严格遵循 `00-ai-collaboration.md` §4 的 DoR/DoD：
1. **Contract PR**：先合入本切片新增的 `docs/05-*.md` 增量 DDL 与 `docs/06-*.yaml` 增量 OpenAPI（经 PO 确认）。
2. **Backend Slice PR**：按领域模块拆小 PR（单 PR 控制在 ≤ 800 行有效代码），自带单元测试与双租户 Testcontainers 用例。
3. **Frontend Slice PR**：严格消费 OpenAPI 类型与 `sys_doc_template` 元数据，完成单据页/列表页。
4. **Gate Review & Tag**：跑通本切片对应的 T0~T10 黄金对账用例、更新 `CHANGELOG.md`、在 `main` 上打 `v0.x.0-s{N}` 注释标签（`git tag -a`）。

---

## 6. 数据库演进与零事故发版 / 回滚规范

> **多租户 SaaS 数据库铁律**：所有租户共享同一套表结构，一次错误的 DDL 会瞬间影响全部在线企业；且进销存账本具有不可逆的财务审计属性。

### 6.1 Flyway 不可变与 Expand-Contract 两阶段演进
1. **已发布脚本绝对冻结**：一旦某份 `V{YYYYMMDD}_{NN}__*.sql` 合入 `main` 并应用于测试/生产环境，**严禁事后编辑**。发现建表疏漏只能追加新的 `V*.sql`。
2. **禁止在线破坏性 DDL**：
   - 严禁在单次发布中直接 `DROP COLUMN`、`RENAME COLUMN` 或对百万级历史表直接加无默认值的 `NOT NULL` 列。
   - **标准两步法（Expand-Contract）**：
     - **版本 A（扩展）**：新增可空列/新表 → 发布应用代码实现「双写兼容读旧兜底」→ 跑幂等数据回填脚本；
     - **版本 B（收缩）**：确认所有租户数据回填完毕且上一版本已稳定运行至少一个发布周期后，再移除旧列写入并在后续维护窗口清理旧列。
3. **大表加索引规范**：MySQL 8.4 执行索引变更优先确认 `ALGORITHM=INPLACE, LOCK=NONE`（避免长表锁阻塞业务过账），发布说明中必须注明预估锁表风险。

### 6.2 标准发布 SOP（Staging → Production）
1. **发布前检查**：确认 `main` 上目标 Commit 的 L1~L4 CI 全绿；核对 `CHANGELOG.md` 与 `V*.sql` 列表。
2. **强制全量快照备份**：生产发版前脚本自动执行 `mysqldump --single-transaction --routines --triggers --set-gtid-purged=OFF` 归档至独立备份盘，并校验备份文件非空与可解压。
3. **部署与 Flyway 自动迁移**：拉起新版本镜像（自动按顺序执行新增 `V*.sql`），检查 `/actuator/health` 与启动日志无 Flyway/Bean 异常。
4. **冒烟验证（Smoke Test）**：用专用**沙箱演练租户**（非真实客户）验证：登录 → 查现存量 → 建草稿单并删除（不污染真实账套）。

### 6.3 故障回滚策略（严禁暴力删库降级）
- **场景 1（纯应用代码缺陷，无破坏性 DDL）**：直接切回上一个稳定版本的 Docker 镜像标签（如 `v1.0.1` → `v1.0.0`）；由于遵循 Expand-Contract，旧版代码能安全忽略新加的可空列。
- **场景 2（数据写入逻辑错误导致部分账务异常）**：
  - **严禁**对整个多租户生产库做全库时间点恢复（会抹掉其他未受影响租户的新增业务单据）；
  - 正确做法：立即下线故障入口或切只读维护页 → 走 **Hotfix 流程** 修复 Bug → 针对受影响租户编写经 PO 审批的**可审计正向修复脚本/成本调整单（Forward-Fix）**并留存 `sys_audit_log` 证据。

---

## 7. 生产热修（Hotfix）与变更日志（CHANGELOG）

### 7.1 P0 生产热修 SOP
```text
发现 P0 故障（如 v1.0.2）
  ├─ 1. 从 tag `v1.0.2` 切出分支 `hotfix/v1.0.3-fix-xxx`
  ├─ 2. 仅做最小必要修复 + 必补能复现该故障的自动化回归测试
  ├─ 3. 跑完 L1+L2+L3 全量门禁（尤其是双租户隔离与 T0~T10 对账）
  ├─ 4. 经 PO 确认后在热修分支打 `v1.0.3` Tag 并按 §6.2 备份后上线
  ├─ 5. 立即将 `hotfix/v1.0.3-fix-xxx` 回合并到 `main`（防下次发版把 Bug 带回来！）
  └─ 6. 24 小时内补齐故障复盘，若涉及架构/规则盲区则新增 ADR 或更新规范文档
```

### 7.2 `CHANGELOG.md` 规范（对接 `SYS-35 功能更新日志`）
- 遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 格式，位于仓库根目录 `CHANGELOG.md`：
  - 顶部维护 `[Unreleased]` 区块，每次合入 `main` 时由任务卡作者追加一行；
  - 每次打版本 Tag 时将 `[Unreleased]` 归档为 `[vX.Y.Z] - YYYY-MM-DD`，分为 `Added（新增）`、`Changed（变更）`、`Fixed（修复）`、`Migration Notes（升级与迁移说明）` 四类；
  - 对租户可见的变更摘要可直接同步展示在系统「功能更新日志（`SYS-35`）」页面。

---

## 8. S0 开工第一天仓库初始化清单（执行即用）

在从「文档蓝图阶段」正式切换至「S0 工程开发阶段」时，第一步按此清单完成仓库初始化：

- [ ] 在 `E:\SET` 执行 `git init -b main` 初始化本地 Git 仓库，并关联远程私有仓库（GitHub / Gitee / GitLab / Origin 均可，配置 `main` 分支保护）。
- [ ] 创建 `.gitattributes`（强制 LF）、`.gitignore`（屏蔽 `.env*`、`target/`、`node_modules/`、`dist/`、本地数据卷）、`CHANGELOG.md` 初始骨架。
- [ ] 将当前已通过三道门禁的全套蓝图文档（`docs/00~07`、`docs/adr/`）作为基线提交：`docs(docs): 完成进销存 SaaS 蓝图与 S0-S1 契约基线`。
- [ ] 在基线提交上打注释标签：`git tag -a v0.0.1-blueprint -m "Blueprint & S0-S1 contracts frozen"` 并推送。
- [ ] 从 `main` 切出首个工程分支 `feat/s0-walking-skeleton`，正式启动 S0 步行骨架开发。
