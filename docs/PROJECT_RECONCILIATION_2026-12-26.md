# Device Finder 项目对账与续接（2026-12-26）

## 权威入口
- 全局当前状态：docs/GOVERNANCE_MASTER.md（唯一权威）。
- 工作线登记：docs/WORKSTREAM_REGISTER.md。
- 执行路线：docs/PROJECT_ROADMAP.md。
- 短期/长期计划：docs/DEVICE_FINDER_SHORT_LONG_TERM_PLAN_2026-12-26.md。
- Integration 技术证据：docs/repair-reviews/DEVICE_FINDER_CUMULATIVE_AUDIT_LEDGER_20261225.md。
- 分支收敛图：docs/repair-reviews/DEVICE_FINDER_BRANCH_CONVERGENCE_MAP_20261226.md。
- P0 Listener 切片：docs/repair-reviews/P0_PRIMARY_LISTENER_SELECTIVE_ABSORPTION_PLAN_20261226.md。

## 2026-12-26 已核实状态

### F50
- Build Run 51901351299：head 43938e777c6c56c414f623357f9ff163e307243c，success。
- E4 Gate 1 Run 51905571090：head 9c36de33b75b7caafd31d68b324ea22406a79f4c，run completed/success；Job 160478760357 所有步骤成功。
- Artifact 17895267391，236845 bytes，SHA-256 79b33b475b989d996097c2345a47f3a3a9a168a06482055a609ce5a58551f24f。
- Receiver ROLE_READY held=true exactOwner=true；Sender held=false 是预期角色行为。2700-char delivery、restart recovery、Inbox commit、ACK after lease revoke、N1、N2 均成功。
- F50 标记 CI_VERIFIED / AVD_VERIFIED；真机/OEM/Doze 尚未验证，不等同 production ready。

### 分支审计与收敛
- 44/44 分支已清点，六组专题独有增量审计完成；并非 44/44 独有增量都审计完。
- PR #20 merged；PR #21 open/unmerged，test-only，G-M26 缺口需补且需独立批准。
- PR #19 173 路径 disposition 已做，最新 Integration currentization 未完成。
- 只选择性吸收 feature slice；谱系用于避免重复审查，不构成质量证明或自动合并许可。

### 其他专题
- Stage-0：IN_PROGRESS / PARTIALLY_VERIFIED / NOT EXIT。
- WS-ARCH：PAUSED；Python Listener 静态审计不等于实施授权。
- #4029 和 Rescue2 auth/ValueError 继续作为独立问题线，但按用户最新决定不再优先于功能收敛主线。

## 最新状态校准（2026-12-26；替代下方历史接续点）

### F65
- Integration F65 LAN Listener readiness 已关闭：tested SHA `b7edfa6a009db60182589364add7c4ff00b05dfb`；Build #4698 / Run `51955451274`，10/10 Jobs success；Android 705 tests / 0 failures / 0 errors / 0 skipped；API30 process/SQLite 与双 AVD UDP smoke 通过。
- E4 Gate 1 #167 / Run `51954664032` 在最后 runtime SHA `c053fa7dd434ec3d75ff34ebe16e531e031db916` 通过。
- Production HEAD `441f4edb8390b8ad83a3cf32fb1a35ec123c9e69` 未变更；无 merge、deploy、install 或真机/OEM 验收。

### 当前唯一接续点
1. INIT-04 Core startup readiness 增量已完成只读审计，状态 `READ_ONLY_REVIEWED / ADAPTATION_REQUIRED`；细节见 Integration 的 `DEVICE_FINDER_INIT04_CORE_STARTUP_READINESS_AUDIT_20261226.md`。
2. 不直接吸收候选实现。先解决前台提升前 SharedPreferences 访问、startup retry 无专属上限、持久化断言缺失、跨 Service writer check/commit race、完整 worker 成功且 LAN 无 Path 时 Core READY 的测试缺口，以及 selfHeal 生产入口并发测试。
3. 该 Core readiness 涉及新增持久化状态与重试语义，需用户另行明确批准后才可修改 runtime/tests；若批准，复用当前 one-shot startupThread，不增加第二 worker/scheduler。
4. PR #21 仍 OPEN/unmerged，需独立批准；F61 G-M26 证据门已通过但不代表 PR 自动获批。
5. 每个批次仍更新 Production 总控/工作线/路线图、Integration 专题记录和接续文档；通用冷启动提示词不随普通批次更新。

## 不得越过的边界
不整分支合并、不覆盖 TrackingService 整文件、不引入重复 timer/worker 或高频轮询；不放宽认证、不改分片尺寸；不执行未获明确授权的 runtime/test/workflow 修改、PR merge、生产同步、安装、部署或设备操作。
undefined

## F66 authorization update — 2026-12-26 (supersedes pending-approval wording above)

- User explicitly approved the F66 Core startup readiness adaptation.
- Isolated implementation branch: `fix/f66-core-startup-readiness-20261226`; PR #22 open/unmerged against Integration.
- Code/test checkpoint: `b65e0823d06025a1ca866a0769cd9f75849dce3d`; Integration base `50209af457d1a067091b8b0de60d6cded8f9d71e`.
- Runtime delta +198/-3; new tests +263. Exact-head Build APK and E4 Gate 1 dual-AVD remain unverified; F66 is not closed.
- Production runtime HEAD remains unchanged. Authorization covers F66 Integration implementation only, not Production merge/promotion.
- The connected GitHub tooling does not expose workflow_dispatch; exact-head Actions dispatch is the current validation blocker. Detailed evidence and energy review are in the Integration F66 audit.
