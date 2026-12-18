# Gemini 第四十一阶段：U-34 ECDH Provider 非 P-256 / 畸形公钥负向验证（2026-12-18）

## 1. 结论

U-34 对应 AUDIT-01A-005。Gemini 指出 LanTransferPairingCrypto 解析远端 X.509 EC public key 后没有显式比较 ECParameterSpec 与本地 secp256r1 参数，并建议在不同 Android/JCA Provider 上测试。

本阶段在 OpenJDK 17 当前 JCA provider 上执行了负向验证：
- 合法 P-256 两端 derive 仍成功，双方 peerSecret、transcriptHash 和 SAS 一致。
- P-384 公钥被传入固定 P-256 pairing derive 时，provider 拒绝。
- RSA SubjectPublicKeyInfo 被当作 EC 公钥输入时，EC KeyFactory 拒绝。
- 畸形 X.509 bytes 被当作 EC 公钥输入时，EC KeyFactory 拒绝。
- 同身份、短/无效 exchange material 仍由协议层拒绝。

**当前测试 provider 未复现跨曲线接受或非 EC 公钥接受。** 但这只是 OpenJDK 17 host provider 的结果，不是 Android ART/不同 OEM Provider 的直接证据。代码没有显式 ECParameterSpec 比较，仍可作为防御性 hardening 建议；不能据此声称所有 Android Provider 都已覆盖或漏洞已完全关闭。

## 2. 负向测试

文件：`app/src/test/java/com/example/devicefinder/LanTransferPairingCryptoTest.java`

新增测试：`currentJcaProviderRejectsNonP256AndNonEcRemotePublicKeys`

- 生成本地 P-256 ephemeral；
- 使用 `KeyPairGenerator("EC") + ECGenParameterSpec("secp384r1")` 生成 P-384 public key，调用 `deriveAsInitiator`，预期并实际收到 GeneralSecurityException；
- 生成 RSA-2048 SubjectPublicKeyInfo，调用 `deriveAsResponder`，预期并实际收到 GeneralSecurityException；
- 使用长度符合 protocol precheck 但 DER 内容无效的 96-byte X.509 buffer，调用 derive，预期并实际收到 GeneralSecurityException。

原有正向测试同时保留：P-256 initiator/responder derive 相同 peerSecret、transcriptHash 与 SAS；修改身份、nonce、ephemeral key 会改变派生结果。

## 3. CI 结果

- 最终 Run：[50219857908](https://github.com/shua00/rebackmyphone3/actions/runs/50219857908)
- head SHA：`e1ee2d07db30165fa29586e925f93710326cfc11`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Gradle：`BUILD SUCCESSFUL in 43s`。
- `LanTransferPairingCryptoTest`：**4 tests / 0 failures / 0 errors / 0 skipped**。
- Artifact：[u34-ecdh-provider-negative-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50219857908/artifacts/17192458303)，ID `17192458303`，SHA-256 `c146ed3ae9ea34bf0523fed143b242406a7c5fb6bba4fb6d75bb925cf45403`。

## 4. Provider 与代码边界

- `LanTransferPairingCrypto.createEphemeral()` 固定请求 EC `secp256r1`。
- `derive()` 使用 EC KeyFactory 解析 X.509 key，再用 ECDH KeyAgreement 与本地 private key 执行 doPhase；当前没有在代码中显式逐字段比较 remote ECParameterSpec 与本地曲线参数。
- 本阶段确认当前 OpenJDK 17 JCA provider 在 ECDH doPhase / EC KeyFactory 阶段拒绝本次 P-384、RSA 与 malformed X.509 inputs。
- 当前测试没有在 Android ART 真机或 emulator 上直接执行，也没有遍历 Android API21/25/30/34 的真实平台 Provider。Robolectric host test 不能替代 ART Provider 证据。
- 未测试所有可能的非标准 EC domain parameters、invalid/off-curve EC point encoding 或各 OEM Provider 变体。

## 5. SAS modulo bias 数学校准

原始 SAS 取 32-bit unsigned prefix 后对 1,000,000 取模。由于：
- (2^{32} = 4,294 \times 1,000,000 + 967,296)
- 967,296 个 SAS 值各有 4,295 个 32-bit preimages；
- 其余 32,704 个 SAS 值各有 4,294 个 preimages。

因此最大相对概率差约为 (1/4,294 \approx 0.0233\%)，绝对概率差约为 (1/2^{32})。这属于极小 modulo bias，不构成实际配对绕过或可操作的降熵攻击；可保留为 Info/Low 级数学/设计建议。是否改用 rejection sampling 应纳入集中修复设计，而不是单独热修。

## 6. 评级与当前生产适用性

- **当前 Provider 可复现漏洞：未发现。**
- **剩余建议：** 可在未来集中加固时显式比较 ECParameterSpec（curve、generator、order、cofactor），不要只依赖 provider 的 ECDH doPhase 拒绝行为；同时补充 Android ART API/OEM provider 负向测试。
- 当前生产分支 `feature/lan-p2p-v2-only` HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`；`LanTransferPairingCrypto.java` audit/production blob 完全一致。
- 本阶段只新增 audit branch 测试、专用 workflow、marker 和文档；未修改 runtime、未修复、未合并、未触发生产 build、未构建/安装 APK、未部署或真机验收。

## 7. 下一步

继续 U-35：fragment ACK 热路径重复 schema/PRAGMA 检查的成本核验。该项目前是源码热路径观察，需 benchmark 才能量化，先建立基准再决定是否优化。
