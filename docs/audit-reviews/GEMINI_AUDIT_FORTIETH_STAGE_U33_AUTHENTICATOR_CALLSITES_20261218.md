# Gemini 第四十阶段：U-33 Authenticator 全仓调用点、Socket 超时、线程池与 PSK overload 审计（2026-12-18）

## 1. 结论

U-33 对应 AUDIT-01A-004。Gemini 的核心担忧是：Authenticator 内部使用阻塞式 DataInputStream.readFully，若调用方不配置 Socket timeout，慢速/半开 TCP peer 可能占用握手线程；另有 public String-PSK overload 在多 peer 场景下可能被误用。

对当前生产调用链的核验结果：

1. **没有发现生产握手读取未设置 timeout 的路径。**
   - 服务端实际路径：TrackingService 创建 LanTransferTcpListener，注入 per-peer PeerSecretProvider；Listener acceptLoop 在提交 worker 前设置 15,000 ms timeout；LanTransferTcpSession.serve 再设置配置的 socketTimeoutMs（生产为 15,000 ms），然后调用 authenticateServer。
   - 客户端实际路径：LanTransferTcpClient 的 Offer 与 chunk session 两条入口均在 authenticateClient 前设置 15,000 ms read timeout；连接阶段另有 connect timeout。
2. **慢速握手资源占用有界。** LanTransferTcpListener 固定 2 个 worker、SynchronousQueue（无排队缓冲）和 AbortPolicy；worker 饱和时立即关闭新 accepted socket。单个慢速握手最多占用一个 worker 约 15 秒，不是无限期占用或无界线程增长。
3. **生产没有误用单 PSK overload。** TrackingService 用 credentials::secretFor + trustedPeerIds::contains 创建 listener；LanTransferTcpSession 使用 PeerSecretProvider。发送端 LanTransferSenderWorker.requirePeerSecret() 按 offer.targetPeerId 取独立 secret，再传给 LanTransferTcpClient。
4. **String overload 是 legacy/group-PSK API footgun，不是当前生产路径漏洞。** authenticateServer(String sharedSecret)、LanTransferTcpSession(String secret) 和 LanTransferTcpListener(String secret) 会把同一 secret 用于所有被 authorizer 接受的 peer；它们保留为兼容/测试 API。新配对通过 LanTransferCredentials peer_secrets map 为每个 peer 保存独立 secret；旧 v1 group PSK 的迁移会把旧 secret 映射到原先明确列出的 trusted peer IDs，属于显式兼容语义。

**U-33 结论：原始风险在当前生产调用链上未成立。** 可保留 Low 级 API misuse 防护建议：给 group-PSK overload 加强 legacy/deprecated 标记和调用说明，但不应把它计为当前远程漏洞。

## 2. 全仓调用链核验

### 2.1 服务端认证路径

`TrackingService.refreshLanTransferTcpListener()`：
- 从 `loadLanTransferCredentialsForRefresh()` 取得凭据；
- 用 `credentials::secretFor` 作为 `PeerSecretProvider`；
- 用 `credentials.trustedPeerIds::contains` 作为 authorizer；
- 将 listener 与当前 `LanPathResourceOwner` 绑定后发布。

`LanTransferTcpListener.acceptLoop()`：
- accept 后设置 TCP_NODELAY、KEEPALIVE、`setSoTimeout(15000)`；
- 将 socket 放入 activeSockets；
- 提交给固定 2 worker 的 ThreadPoolExecutor；
- worker 饱和时 RejectedExecutionException 分支移除 active socket 并 closeQuietly(socket)。

`serveOne()` 创建 `LanTransferTcpSession` 时传入同一个 per-peer provider/authorizer 和 15,000 ms timeout。Session.serve 再次设置 timeout，随后才调用 `LanTransferAuthenticator.authenticateServer(socket, localPeerId, peerSecrets, authorizer)`。

### 2.2 客户端认证路径

- `LanTransferSenderWorker.requirePeerSecret()` 从 `credentials.secretFor(offer.targetPeerId)` 取 key；缺少目标 peer key 时直接抛 SecurityException。
- Offer path 和 chunk/resume path 均把该 peer-specific secret 传入 `LanTransferTcpClient`。
- LanTransferTcpClient 在 authenticateClient 前调用 `socket.setSoTimeout(15000)`；connect path 另使用 connectTimeoutMs。
- Authenticator client 还校验 expectedRemotePeerId，服务器 ID 不匹配或 server proof 不匹配会拒绝。

### 2.3 单 PSK overload 的真实使用边界

- `LanTransferAuthenticator.authenticateServer(Socket, String localPeerId, String sharedSecret, TrustedPeerAuthorizer)` 内部等价于 `ignored -> sharedSecret`，确实是 group PSK 语义。
- `LanTransferTcpListener` 与 `LanTransferTcpSession` 的 String secret constructors 也会包装为忽略 peerId 的 provider。
- 在当前 app main source 的实际 listener publication 路径中，没有使用上述 String overload/constructor；TrackingService 使用 PeerSecretProvider。Session 的生产实例由 Listener 以 provider 创建。
- 发送端 API 虽然接收单个 String secret，但该 String 由 SenderWorker 按 targetPeerId 取出，不是对所有目标复用一个 secret。
- 旧 v1 credential provisioning 允许一个 group secret + 显式 trusted peer allow-list；readPayload 迁移时只为原列表中的 peer 建立对应映射。新配对使用 per-peer secret map，且 mergePeerSecret/mergePeerSecretMap 的测试确认新 peer 得到独立 secret。

## 3. 新增超时回归

文件：`app/src/test/java/com/example/devicefinder/LanTransferTcpSessionTest.java`

测试：`partialAuthenticatorPreambleTimesOutBeforeAnySessionIsAdmitted`

- 以 loopback ServerSocket 建立真实 TCP 连接；
- Server 端通过生产 `LanTransferTcpSession.serve()`，将 timeout 设置为允许的最小值 1,000 ms；
- Client 只发送 4-byte magic 的前 2 bytes 并保持连接；
- Server 的 Authenticator `readFully(magic)` 在约 1.019 秒后抛 SocketTimeoutException；
- 证明阻塞读取受调用方 Socket timeout 约束，不会无限等待。

## 4. CI 结果

- 最终 Run：[50219434771](https://github.com/shua00/rebackmyphone3/actions/runs/50219434771)
- head SHA：`ba6bf9ee00e1a5ffa24b0d11fd3358a26844f21d`
- 状态：`completed / success`；唯一 Job 所有步骤终态 success。
- Gradle：`BUILD SUCCESSFUL in 53s`。
- `LanTransferAuthenticatorTest`：6 / 0 failures / 0 errors / 0 skipped。
- `LanTransferTcpSessionTest`：16 / 0 failures / 0 errors / 0 skipped；包含双向 Python/Android real-TCP interop 与新增 partial-preamble timeout test。
- `LanTransferTcpListenerTest`：3 / 0 failures / 0 errors / 0 skipped。
- `LanTransferCredentialsTest`：4 / 0 failures / 0 errors / 0 skipped。
- `LanTransferSenderWorkerStateTest`：2 / 0 failures / 0 errors / 0 skipped。
- 合计：**31 tests / 0 failures / 0 errors / 0 skipped**。
- Artifact：[u33-authenticator-callsite-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50219434771/artifacts/17192527431)，ID `17192527431`，SHA-256 `7f1fabc9bf54de8862c50c82408e65cc64b988b95646a84b9cfb59f673a91a5c`。

## 5. 当前生产源码适用性

当前生产分支 `feature/lan-p2p-v2-only` HEAD 仍为 `3fd17977792e273d9822a66073762afbdc2f658b`。

以下生产文件在 audit/production 两侧 Git blob 完全一致：
- `LanTransferAuthenticator.java`
- `LanTransferTcpSession.java`
- `LanTransferTcpClient.java`
- `LanTransferTcpListener.java`
- `LanTransferCredentials.java`

TrackingService 中创建 Listener 的 provider + trustedPeerIds 调用片段也完全一致。故本阶段静态调用链与测试覆盖直接对应当前生产源码。

## 6. 评级与建议

- **当前生产远程漏洞：未确认。**
- **Socket timeout 风险：** 原报告是合理的调用方契约提醒，但当前所有已识别生产 TCP auth 路径均在 readFully 前设置 15 秒 timeout；新测试验证了 timeout 生效。
- **线程池风险：** 当前 worker 数为 2、无等待队列，饱和即关闭新连接；没有无界资源耗尽路径。未做高并发压力测试，但静态上限清晰。
- **PSK overload 风险：** 当前生产不使用 group-PSK String server overload；新 pairing 使用 per-peer secrets。保留的 legacy String overload 仍可能被未来调用方误用，建议未来集中治理时标注 Deprecated/LegacyGroupPsk 并补 API 文档，不在本审计阶段修改 runtime。
- **未验证项：** 未对 2 个 worker 同时遭受慢速客户端的 15 秒占用做压力/吞吐测试；未验证真实 OEM Wi-Fi path 上的 socket timeout 行为；未对历史 v1 group-PSK 迁移策略做用户数据迁移现场验收。

## 7. 生产隔离

- 本阶段仅新增 audit branch timeout test、专用 workflow、marker 和文档。
- 未修改 production runtime、协议、凭据 schema 或生产 workflow；生产 `.github/workflows/build.yml` 未触发。
- 未合并、未构建/安装 APK、未部署或真机验收。

## 8. 下一步

继续 U-34：ECDH Provider 对非 P-256/畸形 EC 公钥的负向行为；限定为 Android/JCA Provider 兼容性与防御性测试，不预设存在可利用漏洞。
