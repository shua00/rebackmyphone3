# LAN P2P Gemini 02 批次材料清单与提交指引

- 批次：02
- 审计主题：Android LAN 多路径核心机制——Path 生命周期、Generation、Listener Runtime、Peer×Path Registry、Dispatch Gate 与对应单元测试。
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 材料分支：`audit/lan-p2p-third-party-package-20261217`
- 上传数量：10 个文件（满足每批最多 10 文件限制）。
- 来源原则：全部材料直接从固定 commit 读取；仅增加材料封装头尾，不改动源代码正文。
- 完整性原则：每份材料带有原始路径、源 blob SHA、物理行数、字符数，以及 BEGIN/END 标记。

## 文件清单

| # | 上传文件 | 固定基线源文件 | 物理行数 | 正文字符数 | 原始 blob SHA |
|---:|---|---|---:|---:|---|
| 1 | `LAN_P2P_GEMINI_02_01_LanPathLifecycle.java.txt` | `app/src/main/java/com/example/devicefinder/LanPathLifecycle.java` | 154 | 7,411 | `4aaecbc6948e56a11ed1954addeb3e48f97971f5` |
| 2 | `LAN_P2P_GEMINI_02_02_LanPathGenerationRegistry.java.txt` | `app/src/main/java/com/example/devicefinder/LanPathGenerationRegistry.java` | 94 | 3,994 | `4bbb13c67f56886aa2a912468a9be6430a5eb39e` |
| 3 | `LAN_P2P_GEMINI_02_03_LanChatListenerRuntime.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatListenerRuntime.java` | 275 | 13,528 | `0e622ca4365b0b96f082c2dde5ffa5a206b61c6d` |
| 4 | `LAN_P2P_GEMINI_02_04_LanChatPathRegistry.java.txt` | `app/src/main/java/com/example/devicefinder/LanChatPathRegistry.java` | 424 | 21,937 | `3b1172f97850f88385a01ac2bc7775ea50d8bd68` |
| 5 | `LAN_P2P_GEMINI_02_05_LanDispatchGate.java.txt` | `app/src/main/java/com/example/devicefinder/LanDispatchGate.java` | 183 | 8,195 | `722da18bbde1d4fdd003c94a5c1280a89e8eaef0` |
| 6 | `LAN_P2P_GEMINI_02_06_LanPathLifecycleTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanPathLifecycleTest.java` | 179 | 9,072 | `7fd4fd1375cbe137dc656b8434173719abab8eff` |
| 7 | `LAN_P2P_GEMINI_02_07_LanPathGenerationRegistryTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanPathGenerationRegistryTest.java` | 90 | 4,285 | `a1dd12ac9760fd23ba9dcc27c3162aa59542b3ee` |
| 8 | `LAN_P2P_GEMINI_02_08_LanChatListenerRuntimeTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatListenerRuntimeTest.java` | 840 | 45,783 | `06b3b27d15a9d695f12ad49530202f079c4ee26d` |
| 9 | `LAN_P2P_GEMINI_02_09_LanChatPathRegistryTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanChatPathRegistryTest.java` | 739 | 40,924 | `0d0da4ca6fead168639803260fccc45c552c5cc6` |
| 10 | `LAN_P2P_GEMINI_02_10_LanDispatchGateTest.java.txt` | `app/src/test/java/com/example/devicefinder/LanDispatchGateTest.java` | 343 | 17,525 | `cb947c46dc1006efe9d0ad05c3bf8e14d3fc5534` |

## 审计边界声明

本批覆盖以上五个核心实现类及其对应测试，不应被描述为完整审计整个 Android 网络编排层。尤其未提供：
- `TrackingService.java`（固定基线文件约 851 KB，未纳入本批 10 文件包）；
- `LanChatListenerInstance.java`、`LanChatListenerKey.java`、`LanChatListenerPathAdmissionPolicy.java`、`LanChatListenerPathFingerprintPolicy.java`、`LanChatListenerPathPlan.java`、`LanChatListenerRetryBackoff.java`；
- `LanPathIdentity.java`、`LanPathResourceOwner.java`、`LanPathVersion.java`；
- 其他 TrackingService 网络回调/竞态/集成测试。

Gemini 必须把这些文件视为未提供范围，不得根据被测类名称或测试断言推断其实现细节。若发现依赖这些上下文才能判断的问题，只能列为待补证据事项。

## Gemini 上传顺序

请在一个全新的 Gemini 对话中上传以上 10 个文件，先发送材料完整性核验提示词；只有全部文件确认完整读取后，再发送正式审计提示词。不要把其他批次的报告或结论提供给 Gemini。
