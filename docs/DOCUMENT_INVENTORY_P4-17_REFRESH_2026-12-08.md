# P4-17 文档审计实时文件树复核（2026-12-08）

> 本文件是 P4-17 执行期间的实时文件树快照；不替代 P4-16 历史快照。Git Tree `truncated=false`。同 Blob 不代表语义已审计，同名不同 Blob 不自动代表冲突。

## 1. 精确基准

- 生产：`shua00/rebackmyphone3` / `feature/lan-p2p-v2-only` / `aee7aa54add8a479ef62e94dd340d4ade2df7357`
- 测试：`shua00/rebackmyphone3test` / `test/ts-net-01-p0-ingress-lease-20261205` / `b249b99b2ebd41f4360117477e6614497500f333`
- 生产：59 Markdown、5 TXT（合计 64）；其中 docs/ 58 项。
- 测试：54 Markdown、5 TXT（合计 59）；其中 docs/ 53 项。
- 同名路径 56：同 Blob 36，不同 Blob 20；仅生产 8，仅测试 3。

## 2. 同名不同 Blob（逐份内容审计对象）

- `ADB_Debug_Cheatsheet.txt`：生产 `2f54c5f1e4ee63a1c69774467f03beacd05e09bd`；测试 `430fc32e53825d7c5d2d5d25d33713eea0db4f12`
- `CHANGELOG.txt`：生产 `c62257d7e79a4b350832b74ab8c6ba298ec0c18c`；测试 `0712b8a2b955435d0b1fffdbe1720c90727658ec`
- `Guide.txt`：生产 `d043d09c7e30d560a756b690ae84a661910194d3`；测试 `211acb2b486933818456b64dd583afddeb4e01bf`
- `docs/LAN_CHAT_MULTI_LISTENER_RUNTIME_AUDIT.md`：生产 `c44e7abe93dd1d36a69012c93162433cbc908b15`；测试 `a3f53903d5a0a93d327c48616706c7b150caafb0`
- `docs/LAN_P2P_ACCEPTANCE_MATRIX.md`：生产 `ad09a95ec23d6d4d3493b3052064d2c3df5e0eb3`；测试 `a4c90f87c7cf1c1a361198b3689c2c788a83132e`
- `docs/LAN_P2P_ARCHITECTURE_DECISIONS.md`：生产 `2b3f44fb90e03d1d5cc9b391dd7154d98eb6d051`；测试 `a09e010ca55b0239896660c0a177b6ab62d5d215`
- `docs/LAN_P2P_SIMULATOR_CROSS_PLATFORM_RUN_GUIDE.md`：生产 `e43e7cd2ed90cdf1c055421de2687b2eefe24cb2`；测试 `95b1815944117266586697fdbbb5c7d235e8f59b`
- `docs/LAN_P2P_TODO.md`：生产 `1834f615bb248a57feb0d860e1030289cfddc1cd`；测试 `efc51ab881db0e13da1b3982ea23e8db1ca12428`
- `docs/LAN_P2P_V2_CONTINUITY_AUDIT.md`：生产 `24f7ef98d4825fae1f133310922ab426c6898964`；测试 `fa4ae979ea807ef5f35bfbcfb81af510e0021a6f`
- `docs/LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md`：生产 `643c247c0047ed05aa332077cc6afae7854cab68`；测试 `4181ef27b36be731488bd1a99dfd1f7f2b45231a`
- `docs/PROJECT_WIDE_ENGINEERING_METHOD_AND_DISCUSSION_ARCHIVE.md`：生产 `9450d9a8090cfb322c19649d24a310538177314b`；测试 `85742571f945305afa98e281bcce366d2f690086`
- `docs/README.md`：生产 `8b8627222c1853efa71f9e56bbf77b2820636193`；测试 `e2c184102ead2b637a494bca6c2c16d7e3218c37`
- `docs/RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md`：生产 `2d78bbbd64e5b1fa6c835fa5490fbcffbd294ac1`；测试 `12e21f2fb09fb2b97a91fbd4eb1f0e6869bd29b6`
- `docs/RESCUE2_RDS0_OPEN_DECISIONS.md`：生产 `56964e45b62202a9e4a71ee8c51bbc571927359a`；测试 `bee5f683495dbb79ae54e3d963636cfceadab662`
- `docs/TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md`：生产 `eb93c4e65b4bec944b2d16d3fcf3ee33224a0314`；测试 `be54ba32b7e46c5b91dcfc9a7340e8a3d35438be`
- `docs/TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md`：生产 `f972848dcc8ebd0f6bc238aa9c7d3e0eec40203f`；测试 `bd3cb71d1f1a111df51c122d2b4704ac0a561075`
- `docs/TRACKING_SERVICE_STABILITY_GOVERNANCE.md`：生产 `a162904b41261f61b6ad16ef3ceed04e300a0550`；测试 `c3d0de5879eee4ddce4f195b98455ab2d4a6bf4b`
- `docs/TS_DB_07_RETENTION_POLICY_DESIGN.md`：生产 `009183a371fc7d2c21652ef8500ddb3730a4b8f5`；测试 `aeea269d328b13de1651fd6e3290f797ad2f99e6`
- `docs/UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md`：生产 `f42402aed6ed2ba7c0f5514d114363d12d36d3bb`；测试 `8603ebd3ee67e5148090462009c0fc769dde38c0`
- `docs/main-activity-flow.md`：生产 `45e90922a21f964ea3ec7147a0fb9b5d4202161d`；测试 `385be987cd33540df31555df7e7f2b8ca14bb48b`

## 3. 仅生产仓库存在

- `docs/DOCUMENT_AUDIT_REGISTER.md`（`71fe2064e205f19f136d481dcf95875f9ba93449`）
- `docs/DOCUMENT_INVENTORY_2026-12-08.md`（`534f567b35c31c0b133caae84fe28d00fe2d863c`）
- `docs/GOVERNANCE_EVENTS/2026-12.md`（`81c79a8bcd7697b8c18b59bf5c3a0791b1fec7ed`）
- `docs/GOVERNANCE_MASTER.md`（`24ba83557805c309765741fe30eb920b2be0aabe`）
- `docs/LAN_P2P_TODO_AUDIT_MAP.md`（`144ae26515f3edc0643abfe78d58e9fdb1c934f0`）
- `docs/REPOSITORY_BRANCH_REGISTER.md`（`ccf554e36f869e280ba5c8b281af49daba740e2c`）
- `docs/TS_LC_01_02_REGISTRATION_DESTROY_RACE.md`（`6b412bbe0249cfbf8bae3dfd6fbe5617f36ce910`）
- `docs/TS_NET_01_UNIFIED_NETWORK_CONTROL_PLANE_IMPLEMENTATION_PLAN.md`（`8301c550aa9a41caffd83459543671f25b57c341`）

## 4. 仅测试仓库存在

- `docs/TEST_EVIDENCE_REGISTER.md`（`2d50ff8e81f5abc7e78734f16b8c2c96f7d60486`）
- `docs/TS_DB_06_STORAGE_PRESSURE_VALIDATION.md`（`05922e44a1fb3dfb47a533d4cbe1586935d91cb7`）
- `docs/TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md`（`4e0cb7f5957cb2234415cc5b8c8871eb49440293`）

## 5. P4-17 已核实的语义边界

- `docs/README.md` 两边均明确生产 GOVERNANCE_MASTER 为全项目当前状态权威；测试 README 定位为隔离候选目录，不能覆盖生产状态或授予同步权限。
- `docs/LAN_P2P_V2_IMPLEMENTATION_PROGRESS.md`：生产与测试内容不同。生产最新章节已包含 2026-12-08 WINDOW deadline Store、Fragment continuation 及 TS-NET-02 多路径首发/Primary 降级复核；测试版有 P4-15 shutdown 候选独立章节。两者各自保存不同证据，不应整文件镜像覆盖。
- `docs/LAN_P2P_ARCHITECTURE_DECISIONS.md`：生产版新增 2026-11-24 历史快照声明；测试版仍保留原始文档。建议只把历史快照适用边界同步至测试版，不复制生产实时状态。
- `docs/RESCUE2_RDS0_OPEN_DECISIONS.md`：两版均保留原始 D1-D7 OPEN_DECISION 与 2026-11-30 局部实施说明；不是已冻结架构决策，不应把历史建议改写为已批准契约。
- `docs/LAN_P2P_TODO.md`、`docs/TRACKING_SERVICE_AUDIT_AND_RISK_LEDGER.md`、`docs/TRACKING_SERVICE_IMPLEMENTATION_PROGRESS.md`、`docs/TRACKING_SERVICE_STABILITY_GOVERNANCE.md` 等同名差异文件必须按职责/来源逐项审阅，禁止整文件覆盖。
- 生产 README 链接到测试仓库 `TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md` 的明确分支 URL；该文件确为测试独有，链接有意跨仓库，不应作为本地失效链接处理。
- 测试 README 尚未将 `TEST_EVIDENCE_REGISTER.md` 和 `TS_DB_06_STORAGE_PRESSURE_VALIDATION.md` 作为明确入口列出；P4-18 应纳入测试专属索引。

## 6. 审计边界与后续

- 本快照只证明路径、Blob、大小及以上列出的抽样语义差异；不是 59 份 Markdown + TXT 的逐份内容审计完成声明。
- 本次不删除重复文件、不覆盖生产/测试同名差异、不修改 TODO checkbox、不改变任何运行时代码/测试/协议/schema/依赖/workflow。
- P4-17 继续逐份审阅其余差异文档、独有文档、历史快照和内部引用；P4-18 再统一两仓库目录；P4-19 执行最终验收。
- Stage 0 保持 `IN_PROGRESS / NOT PASSED / NOT EXIT`；Stage 0 Exit 后先 Framework Design Freeze。

## 7. P4-17 最新实时复核（提交 7f429fa / 测试 HEAD b249b99）

> 本节更新于 2026-12-08 后续审计轮次，覆盖并取代本文件 §1–§4 中的初始 P4-17 文件树统计。旧 SHA 和旧统计作为审计过程快照保留，不再作为当前基准。

- 生产：shua00/rebackmyphone3 / feature/lan-p2p-v2-only / 7f429fa3cd3fb8f6cc1a4823854528fe5657fc86；60 Markdown + 5 TXT（65 项），其中 docs/ 路径 59 项。
- 测试：shua00/rebackmyphone3test / test/ts-net-01-p0-ingress-lease-20261205 / b249b99b2ebd41f4360117477e6614497500f333；54 Markdown + 5 TXT（59 项），其中 docs/ 路径 53 项。
- 文档路径比较：共同路径 56；同 Blob 36；不同 Blob 20；仅生产 9；仅测试 3。仅生产清单包含本文件、DOCUMENT_AUDIT_REGISTER.md、历史 inventory、GOVERNANCE_MASTER.md、GOVERNANCE_EVENTS/2026-12.md、LAN_P2P_TODO_AUDIT_MAP.md、REPOSITORY_BRANCH_REGISTER.md、TS-LC 专题报告、TS-NET-01 专项计划。仅测试清单为 TEST_EVIDENCE_REGISTER.md、TS_DB_06_STORAGE_PRESSURE_VALIDATION.md、TS_NET_01_PYTHON_PROCESS_SHUTDOWN_AUDIT.md。
- 全仓库文件路径比较（不限文档）：共同路径 302，其中同 Blob 261、不同 Blob 41；文档差异 20 项，代码/测试/构建配置差异另有 21 项，不应混入文档同步。
- 本轮确认的差异边界：
  - ADB_Debug_Cheatsheet.txt：生产版含历史版本/危险设备操作提示；测试版缺失。
  - CHANGELOG.txt：生产版明确 v8.66（2026-11-25）历史收录边界；测试版缺失。
  - Guide.txt：生产版含历史源码快照和真实密钥不得入库的提示；测试版缺失。
  - RESCUE2_DIAGNOSTIC_SIMULATION_FEASIBILITY.md：生产版明确旧 RDS-0 建议已由后续文档承接；测试版缺失。
  - main-activity-flow.md：生产版明确流程图未绑定源码 SHA/日期；测试版缺失。
  - UNIFIED_NETWORK_AWARENESS_AND_ADAPTIVE_ROUTING.md：测试版已有镜像/授权免责声明，生产版为架构权威；保留各自身份说明。
- 以上差异只建议同步必要的历史快照/安全提示/身份免责声明；不复制生产实时状态、候选 SHA、实施进度或 TODO checkbox。
- 两个指定分支的 Git Trees 均 truncated=false。本文件只提供文档文件身份与差异分类；同 Blob 仍不自动证明内容正确，P4-19 仍需完成内部链接和索引入口验收。
