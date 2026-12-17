# 01A Gemini 独立补审材料清单与完整性核验指引

- 日期：2026-12-17
- Repository: `shua00/rebackmyphone3`
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 审计分支：`audit/lan-p2p-third-party-package-20261217`
- 目的：重新向 Google AI / Gemini 提供 01A 原始四个核心源码文件，取得一份全新的独立审计报告。此前 Gemini 原始报告已无法找回；本次不得声称恢复旧报告。
- 本清单只记录材料定位与完整性要求，不包含我方审计发现或判断，避免向审计模型泄露预设结论。

## 1. 固定基线源码材料

请从以下链接分别下载/复制完整源码。链接中的 commit 固定为上述 SHA，不要改用分支 HEAD。

| 序号 | 源码文件 | 固定基线物理行数 | Git blob SHA | 固定源码链接 |
|---|---|---:|---|---|
| 01A-1 | `LanP2pProtocol.java` | 364 | `eef7d89ecad8c7ec38fef49a1863a05103362925` | [打开源码](https://github.com/shua00/rebackmyphone3/blob/b8e3a2d1e84d850856a184c63b5b1957d8258354/app/src/main/java/com/example/devicefinder/LanP2pProtocol.java) |
| 01A-2 | `LanTransferAuthenticator.java` | 139 | `15b35d0f1acda6ddb59a68bc54f0b91d98ef7f90` | [打开源码](https://github.com/shua00/rebackmyphone3/blob/b8e3a2d1e84d850856a184c63b5b1957d8258354/app/src/main/java/com/example/devicefinder/LanTransferAuthenticator.java) |
| 01A-3 | `LanTransferPairingCrypto.java` | 186 | `6622110c9594114d7e4874a343d775683edd7265` | [打开源码](https://github.com/shua00/rebackmyphone3/blob/b8e3a2d1e84d850856a184c63b5b1957d8258354/app/src/main/java/com/example/devicefinder/LanTransferPairingCrypto.java) |
| 01A-4 | `LanTransferPairingReplayGuard.java` | 33 | `e99bcef90d38d28d07a3d1e0f44e921e407b2e27` | [打开源码](https://github.com/shua00/rebackmyphone3/blob/b8e3a2d1e84d850856a184c63b5b1957d8258354/app/src/main/java/com/example/devicefinder/LanTransferPairingReplayGuard.java) |

### 基线完整性说明

- 上表行数为固定 commit 中源码文件的物理行数。
- Blob SHA 是 Git 对象标识，用于确认文件内容是否与固定基线一致；不是普通文件 SHA-256。
- Gemini 若无法直接验证 Git blob SHA，应至少记录下载来源 URL、实际行数、首尾行及是否完整读取；不得伪称已验证 blob SHA。
- 不要让 Gemini 从最新分支自行搜索“同名文件”，否则可能审计到不同版本。

## 2. 给 Gemini 的材料完整性核验提示词

在提交正式审计提示词前，先发送以下内容，并上传四个源码文件：

> 你将收到一个固定基线的四文件源码审计包。现在先只做材料完整性核验，不要开始安全分析，不要推测漏洞，也不要引用任何外部或其他分支版本。
>
> 固定 Git commit：`b8e3a2d1e84d850856a184c63b5b1957d8258354`。
>
> 逐一确认以下文件：
> 1. `LanP2pProtocol.java`：预期 364 行，Git blob SHA `eef7d89ecad8c7ec38fef49a1863a05103362925`。
> 2. `LanTransferAuthenticator.java`：预期 139 行，Git blob SHA `15b35d0f1acda6ddb59a68bc54f0b91d98ef7f90`。
> 3. `LanTransferPairingCrypto.java`：预期 186 行，Git blob SHA `6622110c9594114d7e4874a343d775683edd7265`。
> 4. `LanTransferPairingReplayGuard.java`：预期 33 行，Git blob SHA `e99bcef90d38d28d07a3d1e0f44e921e407b2e27`。
>
> 请输出表格：文件名、是否收到、实际可读取行数、是否从首行读到末行、是否有截断/省略、SHA 是否实际验证、完整性结论。
>
> 如果平台无法显示或处理某个文件的全部内容，明确标记为“未能完整核验”，并指出具体文件。不得根据文件名、摘要或片段推断已完整读取。只有四个文件均完整可读后，才回复“材料核验通过，可以开始审计”。本轮不要输出任何安全发现。

## 3. Gemini 上传操作顺序

1. 打开上表四个固定源码链接，下载或复制对应文件；确认下载来源 URL 中含固定 commit SHA。
2. 在同一个 Gemini 对话中上传四个源码文件，建议使用原始 `.java` 文件，不要只上传截图、摘要或拼接后的不完整片段。
3. 先发送第 2 节完整性核验提示词。
4. 核验通过后，再发送独立安全审计提示词（单独消息），要求它从零开始审计。
5. 保存 Gemini 的完整原始回复，包括材料核验表、发现、行号、复现步骤和结论；不要只保留摘要。
6. 将报告原文完整发回本项目，后续再与我方补充独立审计做交叉核对。

## 4. 独立性与范围约束

- 不向 Gemini 提供此前我方审计报告、统一发现矩阵或其他批次的结论。
- 本次是 01A 四个核心源码文件的重新独立审计，不自动扩展到调用方、Python 实现或测试；若 Gemini 认为需要额外文件，应列为待补充证据，不要自行换基线。
- 本次仅准备第三方审计材料，不修改生产源码，不修复、不合并、不部署、不构建或安装 APK，也不进行真机验收。
- Gemini 报告收到后，必须保留原始文本并标注接收时间；任何整理版都要与原文区分。
