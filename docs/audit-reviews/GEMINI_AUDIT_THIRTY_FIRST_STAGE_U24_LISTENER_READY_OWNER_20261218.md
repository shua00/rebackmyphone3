# U-24 Listener READY accessor 与 ResourceOwner 活性边界核验

- 日期：2026-12-18
- 统一发现编号：U-24
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 结论：`LanChatListenerInstance.isIngressReady()` 只反映实例本地 READY/stop 标志，不直接校验 ResourceOwner 活性；ResourceOwner 被单独 revoke 或 PathLifecycle 退休后，该 accessor 可以暂时仍返回 true。但当前生产 Java 代码只有 TrackingService 使用该 accessor，且其 READY gate 继续校验 Runtime Lease current、完整 PathVersion 和 Lifecycle current。生产创建路径也把同一个 ResourceOwner 对象传给 Instance 与 Runtime/Registry Lease。未发现 READY accessor 被单独用于授权或产生实际 listener-ready 假阳性。评级 Low / local accessor contract limitation。

## 1. 固定基线源码行为

### 局部 accessor
`LanChatListenerInstance.isIngressReady()` 实现为 `ingressReady && !stopRequested`。它不读取 `resourceOwner`，所以它表达的是“此实例已发布 ingress-ready 标志且尚未请求 stop”，不是独立的当前资源授权证明。

### Runtime Lease
`LanChatListenerRuntime.isCurrent(Lease)` 同时要求：
- Lease 仍是 listener key 与 socket identity map 中的当前对象；
- socket 仍可用；
- Registry listener 仍是同一对象；
- PathVersion 匹配；
- Lease 与 Registry listener 持有同一个 ResourceOwner 对象；
- ResourceOwner 为 active。

`LanPathResourceOwner.isActive()` 又同时检查自身 revoke 标志和可选 Lifecycle 的 PathVersion current 状态。

### TrackingService 正式 READY gate
`TrackingService.isPathUnicastListenerReady(path)` 的返回条件包含：
- instance 存在且 `instance.isIngressReady()`；
- lease 存在；
- lease PathVersion 与 instance PathVersion 完全相等；
- `lanChatListenerRuntime.isCurrent(lease)`；
- `lanPathLifecycle.isCurrent(lease.pathVersion)`。

因此本地 READY bit 即使短暂陈旧，正式服务 gate 也会因 Lease/ResourceOwner 或 Lifecycle 失效而返回 false。

### Owner 共享关系
Secondary unicast / broadcast ingress 创建路径先创建一个 ResourceOwner，再将其传给 ListenerInstance；注册 Runtime Lease 时使用 `instance.resourceOwner`。Primary listener 创建路径同样把 `listenerInstance.resourceOwner` 传给 Runtime.register。因此当前生产路径共享的是同一个资源 owner token，而不是仅比较两个独立 owner 的 PathVersion。

## 2. 调用点审计

对固定基线 `app/src/main/java/com/example/devicefinder/*.java` 全量扫描，`.isIngressReady()` 生产调用只有 TrackingService 的 `isPathUnicastListenerReady()`。未发现其他 production Java 类将局部 accessor 单独用作发送授权、socket lease admission 或服务 READY 发布。

## 3. 新增直接测试

- Java：`app/src/test/java/com/example/devicefinder/LanListenerReadyResourceOwnerAuditTest.java`
- Python source contract：`tests/test_u24_listener_ready_owner_audit.py`
- 专用 workflow：`.github/workflows/u24-listener-ready-owner-audit.yml`
- marker：`.audit/U24_LISTENER_READY_OWNER_RUN`

2 个 Java JUnit 测试：
1. ResourceOwner 单独 revoke 后，Instance local READY bit 仍为 true，但 Runtime Lease 立即变为 not current；PathVersion 在本测试中仍 current，隔离证明 ResourceOwner 是独立的资源生命周期维度。
2. Lifecycle 退休 PathVersion 后，Instance local READY bit 仍为 true，但 Runtime Lease 变为 not current，且 ResourceOwner inactive。

3 个 Python unittest：
1. 直接确认 Instance accessor 只读 local READY/stop 标志。
2. 确认 Runtime current gate 校验 ResourceOwner object identity、active 状态和 PathVersion。
3. 确认 TrackingService 正式 gate 同时校验 instance READY、Lease PathVersion、Runtime current 与 Lifecycle current，并确认生产 Java 中只有 TrackingService 使用该 accessor。

## 4. CI 证据

- 首轮 Run：[50188624726](https://github.com/shua00/rebackmyphone3/actions/runs/50188624726)，因下载 `com.android.tools.build:gradle:8.1.4` 时 `dl.google.com` Read timed out，在项目配置阶段失败；未进入编译/测试，不作为代码失败证据。
- **最终 Run**：[50189018640](https://github.com/shua00/rebackmyphone3/actions/runs/50189018640)
- Head：`388f3c3e1f660cfcb499ecb9a43ddca07ec15005`
- 状态：`completed / success`
- 唯一 job：`Verify listener READY and ResourceOwner gate`，所有步骤终态 success。
- Gradle：JDK17、Gradle8.4；`BUILD SUCCESSFUL in 45s`，2 个 Java 测试方法所在测试任务通过。
- Python：3 tests / OK。
- Artifact：[u24-listener-ready-owner-evidence](https://github.com/shua00/rebackmyphone3/actions/runs/50189018640/artifacts/17178264347)，ID `17178264347`，SHA-256 `fd85d49ed821fd0eed24a94439ab1b6bae13b5815d75bb6635922ee7168f85ca`，保留至 2027-01-01。

## 5. 评级与边界

- **机制确认：** local READY accessor 不直接反映 ResourceOwner active。
- **实际影响：** 当前生产 READY gate 有 Runtime Lease / ResourceOwner / PathVersion / Lifecycle 复核；未发现绕过 gate 的生产调用。
- **评级：** Low / local accessor contract limitation；不计入已确认 runtime listener authorization defect。
- **限制：** Java 测试直接执行 Instance、Runtime、ResourceOwner 与 Lifecycle 生产类；TrackingService 主服务门禁以源码契约测试验证，未启动 Android Service 做真机/模拟器 NetworkCallback 排序测试。

## 6. 生产隔离

仅新增审计测试、workflow、marker 和报告；未修改 runtime、未修复、未合并、未部署、未构建 APK、未安装或真机验收；生产 `build.yml` 未触发。

## 7. 下一步

继续 U-25：核验 ConnectivityManager.NetworkCallback.onAvailable 的 Wi-Fi membership 乐观标记是否只造成额外一次 topology reconcile，检查最终 LinkProperties/Capabilities 回调、去重与 PathGeneration/Listener Lease 是否保持稳定。U-24 不单独修复，留待全量审计后的统一根因归并。
