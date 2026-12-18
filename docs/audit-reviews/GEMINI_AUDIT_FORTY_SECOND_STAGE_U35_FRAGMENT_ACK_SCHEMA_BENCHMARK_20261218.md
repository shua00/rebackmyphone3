# Gemini 第四十二阶段：U-35 Python fragment ACK 热路径 schema/PRAGMA 基准（2026-12-18）

## 1. 结论

U-35 对应 01B-005：Python fragment ACK 每次落盘都调用 `ensure_outbox_retry_schema()`，导致重复 schema DDL、PRAGMA introspection 和 SQLite connection。

调用链核验：
- `chat.py`、`rescue2.py`、`server2.py` 的 fragment ACK handler 都在 route/endpoint admission 通过后调用 `record_outgoing_fragment_ack()`。
- `record_outgoing_fragment_ack()` 每次创建主 SQLite connection 后，再调用 `ensure_outbox_retry_schema(db_path)`。
- `ensure_outbox_retry_schema()` 会额外打开一个 SQLite connection，执行 `CREATE TABLE IF NOT EXISTS`、`PRAGMA table_info(lan_outbox_targets)`、必要的 migration 检查、两个 `CREATE INDEX IF NOT EXISTS`，然后 commit/close。
- 因此每个 fragment ACK 至少产生 **2 次 SQLite connection open、1 次 PRAGMA table_info**；schema 已稳定后仍重复执行。
- Java `LanChatStore.acknowledgeTargetFragment()` 没有对应的 PRAGMA/schema introspection 热路径；本 finding 限定 Python core/service。

## 2. Benchmark 设计

新增 `tests/test_u35_fragment_ack_schema_benchmark.py` 与专用 workflow。

- 使用 file-backed SQLite 数据库，不使用 :memory:。
- 每个数据库先正常初始化 outbox/target/fragment bitmap schema。
- 每轮执行 128 个不同 fragment ACK；共 3 轮。
- Baseline：每个 ACK 调用当前 `record_outgoing_fragment_ack()`，保留内部 schema ensure。
- Reference：同一已初始化数据库上，仅在 benchmark 期间把 `ensure_outbox_retry_schema` 替换为 no-op，隔离“重复 schema 初始化”成本；这只是测量对照，不是生产实现或修复。
- 使用 SQLite trace callback 计数 connection open 与 PRAGMA table_info，测试只断言调用计数和 ACK bitmap 正确，不用不稳定的时间阈值使 CI 失败。

## 3. Benchmark 结果

- Run：[50220404971](https://github.com/shua00/rebackmyphone3/actions/runs/50220404971)
- head SHA：`c9ff33dec7cffeb8a0754ba8e5675cf761ec1317`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Python：**1 benchmark test / OK**。
- 每轮 128 ACK，3 轮 median：
  - Baseline：**0.653507 ms / ACK**
  - Schema-ready reference：**0.488417 ms / ACK**
  - Baseline/reference：**1.338×**
  - 差值：约 **0.165090 ms / ACK**。
- Baseline 每轮计数：**256 connections / 128 ensure calls / 128 PRAGMA table_info**。
- Schema-ready reference 每轮计数：**128 connections / 0 ensure calls / 0 PRAGMA table_info**。
- Artifact：[u35-fragment-ack-schema-benchmark](https://github.com/shua00/rebackmyphone3/actions/runs/50220404971/artifacts/17192383724)，ID `17192383724`，SHA-256 `712a6e4cc31a72f3015510db1a1b1b80d17bbe1aadbfeda510fb54e1e6f6bebd`。

## 4. 当前生产代码适用性与保守性

- 当前生产分支 `feature/lan-p2p-v2-only` 的 `record_outgoing_fragment_ack()` 与 audit branch 函数体完全一致；三服务生产文件中都存在对应 fragment ACK 调用点。
- 生产 `ensure_outbox_retry_schema()` 与 audit branch 版本不完全相同：audit branch 版本额外确保 `lan_peers` 表，生产版本没有这一步；但两者都打开额外 connection、执行 `PRAGMA table_info(lan_outbox_targets)`、执行 outbox/target 表和索引的 IF NOT EXISTS 检查。因此本次绝对时间会略高估当前生产 helper 的实际开销；每 ACK 多一个 connection 与一次 PRAGMA 的计数仍适用于生产路径。
- Baseline 是当前 audit helper，不是精确复制的生产 helper；reference 是跳过重复 schema ensure 的测量控制。两者差值不能直接当作未来优化后的精确收益。
- Benchmark 是 GitHub Linux runner 单线程 file-backed SQLite microbenchmark；不代表 Windows PC、Armbian SD 卡、并发多服务或真实 UDP ACK 的 end-to-end latency。

## 5. 评级与建议

- **评级：Low / 性能治理建议**，不是协议正确性或安全漏洞。
- 重复检查确实存在且每 ACK 执行；单次绝对开销约亚毫秒，但它位于高频 fragment ACK 路径，并多开一个连接。
- 不在本阶段修改 runtime。集中修复设计可考虑：服务启动/数据库初始化时确保 schema；热路径只使用当前 connection 做数据读写；若需保留兼容性，采用显式 schema version/cache，并在 DB reopen/upgrade 后失效，而不是每 ACK 重跑 schema ensure。
- 优化前需再测 Windows/Armbian 与并发服务共享同一 DB 的场景，确认是否有显著尾延迟收益；不能仅凭 Linux microbenchmark 决定结构性重构。

## 6. 生产隔离

- 本阶段只新增 benchmark test、专用 workflow、marker 与审计文档；未修改 runtime、数据库 schema、生产 workflow 或服务代码。
- 生产 `.github/workflows/build.yml` 未触发；未合并、未构建/安装 APK、未部署或真机验收。
- 固定审计基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。

## 7. 下一步

继续 U-36；U-35 先保留为可量化的 Low 性能项，等待 U-01..U-38 全量归并后决定是否与其他 SQLite/schema lifecycle 问题合并处理。
