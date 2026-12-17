# 05C4 Gemini 完整性核验提示词（独立提交）

- 批次：05C4
- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 上传文件数：8
- 范围：Python 网络路径枚举测试，以及 Android 网络事件、热点、endpoint provenance、Outbox 路径预留/诊断、Wi-Fi fingerprint、directed challenge backoff 契约测试。
- 本文仅用于上传后的完整性检查；不得在此阶段开始技术审计。

## 上传前检查

请在同一 Gemini 对话中只上传以下 8 个文件，然后发送下方提示词：

1. `LAN_P2P_GEMINI_05C4_01_test_lan_p2p_network_paths.py.txt` — 原始源码 `tests/test_lan_p2p_network_paths.py`，69 行。
2. `LAN_P2P_GEMINI_05C4_02_test_lan_network_event_filter_contract.py.txt` — `tests/test_lan_network_event_filter_contract.py`，92 行。
3. `LAN_P2P_GEMINI_05C4_03_test_lan_hotspot_event_contract.py.txt` — `tests/test_lan_hotspot_event_contract.py`，67 行。
4. `LAN_P2P_GEMINI_05C4_04_test_android_endpoint_provenance_contract.py.txt` — `tests/test_android_endpoint_provenance_contract.py`，331 行。
5. `LAN_P2P_GEMINI_05C4_05_test_android_outbox_path_reservation_contract.py.txt` — `tests/test_android_outbox_path_reservation_contract.py`，87 行。
6. `LAN_P2P_GEMINI_05C4_06_test_android_outbox_route_diagnostics_contract.py.txt` — `tests/test_android_outbox_route_diagnostics_contract.py`，49 行。
7. `LAN_P2P_GEMINI_05C4_07_test_android_wifi_fingerprint_refresh_contract.py.txt` — `tests/test_android_wifi_fingerprint_refresh_contract.py`，57 行。
8. `LAN_P2P_GEMINI_05C4_08_test_android_directed_challenge_backoff_contract.py.txt` — `tests/test_android_directed_challenge_backoff_contract.py`，65 行。

## 可直接复制给 Gemini 的提示词

```text
请只执行 05C4 本组材料的完整性核验，不开始技术审计，也不要评价测试设计或代码正确性。

固定源码基线：
b8e3a2d1e84d850856a184c63b5b1957d8258354

本组应收到 8 个上传文件。请逐个打开并实际读取每个文件的完整内容，不要只根据文件名、预览摘要或封装头推断已读取。

逐文件核验以下项目：
1. 文件是否存在、是否可完整读取，是否发生上传截断、解析失败或内容缺失。
2. 封装头中的固定基线 commit、原始源码路径、source blob SHA、原始物理行数、字符数（若封装头提供）是否存在且格式完整。
3. BEGIN SOURCE 与 END SOURCE 标记是否各出现且顺序正确；只统计两标记之间的源码正文，不把封装头/尾计入源码行数。
4. 实际读取的源码正文物理行数是否分别等于清单中的 69、92、67、331、87、49、57、65 行。
5. 是否有正文中途截断、首尾缺失、重复片段、异常拼接、乱码或不可解析内容。
6. 逐个报告实际读取行数；若无法可靠计数，明确说明计数方法和不确定性，不得猜测。
7. 对每个文件给出：文件名、原始路径、封装头声明行数、实际读取行数、BEGIN/END 状态、完整性结论、未读取范围/异常。
8. 最后核对是否恰好收到上述 8 个文件，是否有缺件或多余文件。

重要边界：
- 这 8 个文件是测试源码，不是生产实现源码。不得因测试内容推断未上传生产实现的内部行为。
- 不要执行或声称执行测试；本阶段只检查上传材料的文本完整性。
- 不要分析测试断言是否充分、是否存在缺陷、是否存在安全问题。
- 不要引用、复述或猜测其他批次的报告或发现。
- 不要把本组称为完整 Android 测试套件；它只是 8 个选定的 Python/Android 契约与网络路径测试文件。
- 不要修改任何源码或生成修复。
- 任何一个文件未完整读取或行数不匹配，都必须明确判定本组未通过，不得给出整体通过结论。

请按“逐文件核验表 → 缺件/异常列表 → 本组结论（通过/未通过）”格式回答。
```

## 通过标准

只有同时满足以下条件，05C4 才算完整性核验通过：
- 恰好收到清单中的 8 个文件；
- 8 个文件全部完整读取；
- 每个文件源码正文实际物理行数与清单一致；
- 每个文件 BEGIN/END 标记完整；
- 固定基线、原始路径和 source blob SHA 等封装元数据齐全；
- 无截断、缺段、重复或解析异常。

若任一项失败，先补传/重新导出对应文件，再重新执行本提示词；不得跳过失败项进入 05C4 正式审计。
