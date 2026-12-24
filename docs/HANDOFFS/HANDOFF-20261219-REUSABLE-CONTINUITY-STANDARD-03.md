# Handoff — 可复用长期项目连续性规范

- **Handoff ID:** HANDOFF-20261219-REUSABLE-CONTINUITY-STANDARD-03
- **Batch ID:** BATCH-CONTINUITY-REUSABLE-STANDARD-2026-12-19-03
- **Date:** 2026-12-19（UTC）
- **Workstream:** WS-ASSETS
- **Status:** 文档资产建立完成；跨项目验证未进行；Device Finder 独立冷启动验收仍待执行。

## 1. 本批目标

将 Device Finder 的新对话冷启动、当前对话持续校准、重要讨论入库和证据/授权分离机制抽象成可复用的长期项目治理规范，便于其他长期开发项目采用，以缓解长对话上下文限制、模型记忆不完整和会话中断导致的工作漂移。

## 2. 完成内容

- 新增 `docs/LONG_RUNNING_PROJECT_CONTINUITY_STANDARD.md`，Standard ID `STD-CONTINUITY-001`，Version 1.0。
- 标准覆盖：权威记忆架构、冷启动、对话内校准、决策入库、批次交接、证据分层、授权边界、独立验收和跨项目映射指南。
- 更新资产登记、讨论决策标准、会话交接标准、工作线登记、治理总控、治理事件和新会话恢复提示词。
- 治理事件：`GOV-20261219-12`；总控：`GOVERNANCE_MASTER.md` §3.57。
- 其他项目可采用通用方法，但须映射各自的权威知识源、实时证据源、风险等级和授权模型；不得照搬 Device Finder 的专有路径或技术规则。

## 3. 基线与提交

- 仓库：`shua00/rebackmyphone3`
- 分支：`feature/lan-p2p-v2-only`
- 创建标准文件的提交：`ddba8abffefa1b6c2736e06d308bb30519015613`
- 本批最后一次核验的分支 HEAD（创建本 handoff 前）：`f19aae23215098ac43ad1cee6de78e93bc60cccf`
- 新标准 Blob SHA：`caf6296b24f5d03385b07741b6e0bdfabd957dc7`
- 相关索引与标准均已从目标分支重新读取，内容包含预期章节/引用。

## 4. 未完成与证据边界

- Device Finder 独立冷启动演练仍未通过/待执行；本批文档建设不构成验收。
- 尚无第二个独立项目实际采用并通过验收的证据；“可复用”是规范设计目标，不是跨项目效果已证实。
- 本批没有运行 runtime CI；docs-only 提交不等于 runtime/test CI。
- 未修改 runtime/tests/workflow/schema/build/deployment；未合并 PR、安装 APK、部署/重启 Armbian 或启动真机测试。

## 5. 下一步唯一任务

继续按 WS-ASSETS 的既定顺序，在独立新对话中执行 Device Finder 冷启动验收；若恢复存在缺口，修正文档并重新演练。跨项目试用应作为后续独立验证，不与本项目冷启动验收混为一谈。

## 6. 授权边界

本批仅完成 Markdown 文档治理。任何代码修改、PR 合并、发布、安装、部署、服务重启或真机测试仍需对应明确授权。
