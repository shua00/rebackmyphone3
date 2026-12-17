# 01C 第三方审计材料清单与完整性记录

- 固定源码基线：`b8e3a2d1e84d850856a184c63b5b1957d8258354`
- 材料分支：`audit/lan-p2p-third-party-package-20261217`
- 批次主题：双向跨语言测试、异常输入、边界和回归
- 目的：提供完整核心测试文件及其相关 Python/Android 协议实现、既有跨语言测试样例、测试向量与 Android 测试构建配置，供第三方独立审查。
- 本批共 10 个上传文件；全部从固定 commit 直接读取并生成，不修改源代码。
- **不包含审计结论或我方疑点**；此清单只说明来源、覆盖和文件完整性。

## 上传文件（共 10 个）

| # | 上传文件 | 原始路径 | 覆盖范围/完整性 | 源文件 Git blob SHA | 材料文件 blob SHA |
|---:|---|---|---|---|---|
| 1 | `LAN_P2P_GEMINI_01C_01_test_lan_p2p_core_part01_of05.txt` | `tests/test_lan_p2p_core.py` | 1–2000 行，分片 1/5 | `12234cca60bcea23aa27c0b55c6dd654f7904473` | `49a84b9e8c89284b6f43412a082581f8d61ce371` |
| 2 | `LAN_P2P_GEMINI_01C_01_test_lan_p2p_core_part02_of05.txt` | 同上 | 2001–4000 行，分片 2/5 | 同上 | `aec04f3e2b4c5862a28988ad951831f3b851a3bd` |
| 3 | `LAN_P2P_GEMINI_01C_01_test_lan_p2p_core_part03_of05.txt` | 同上 | 4001–6000 行，分片 3/5 | 同上 | `e37921050b1ea889e03bd7847d2675caeefa0f83` |
| 4 | `LAN_P2P_GEMINI_01C_01_test_lan_p2p_core_part04_of05.txt` | 同上 | 6001–8000 行，分片 4/5 | 同上 | `1d4a304eebd9e645674abd740e94e647ef6f77ef` |
| 5 | `LAN_P2P_GEMINI_01C_01_test_lan_p2p_core_part05_of05.txt` | 同上 | 8001–9656 行，分片 5/5 | 同上 | `eb3ffb014dbb809ae997d23886136cf272964b2f` |
| 6 | `LAN_P2P_GEMINI_01C_02_lan_p2p_core.py.txt` | `lan_p2p_core.py` | 完整文件，2473 个物理源码行 | `b027656adec09dc84125783fd5ac9105fa62fb09` | `83ec59cfc911de2ea2246354c0a9359f2ac87bf4` |
| 7 | `LAN_P2P_GEMINI_01C_03_LanP2pProtocol.java.txt` | `app/src/main/java/com/example/devicefinder/LanP2pProtocol.java` | 完整文件，363 个物理源码行 | `eef7d89ecad8c7ec38fef49a1863a05103362925` | `c0c10ee50700c8ea23752440fb4d10cd18f42a0f` |
| 8 | `LAN_P2P_GEMINI_01C_04_transfer_cross_language_test.py.txt` | `tests/test_lan_p2p_transfer_cross_language.py` | 完整文件，91 个物理源码行 | `2855a1514c0626cc21e2aa07d61686036dc95a3b` | `ddf4ef1902d878d2060b47a32b112a9946eaedc2` |
| 9 | `LAN_P2P_GEMINI_01C_05_existing_frame_vectors.json.txt` | `app/src/test/resources/lan_p2p_frame_vectors.json` | 完整文件，76 行 | `5f0c5894e0afb6f2a1720b9fc6d2d90beacc26d2` | `e357aa485773ec43878b4588785fd3da1889d92e` |
| 10 | `LAN_P2P_GEMINI_01C_06_android_test_build_config.gradle.txt` | `app/build.gradle` | 完整文件，133 个物理源码行 | `f9158893c8159ccee757995073b0b616cd085ff8` | `36f7f9d9cb0ead6f6148b91cd3ef5e825e1dec73` |

## 分片连续性与行数约定

- `tests/test_lan_p2p_core.py` 在固定基线的 GitHub 文件内容中有 9656 个物理源码行，并以换行符结束。五个片段覆盖 1–9656：1–2000、2001–4000、4001–6000、6001–8000、8001–9656。
- 已将五个原始片段按顺序、在相邻片段之间补一个换行符后重建，并与固定基线完整文件逐字节比较；重建结果与原文件完全一致（547,300 字符）。因此分片无重叠、无遗漏。
- 行数统一按**不包含文件末尾换行符产生的空记录**计算。若工具以 `split("\\n")` 计数并保留末尾空记录，会比物理源码行数多 1；这只是计数口径差异，不代表源文件多出一行代码。
- 每个上传材料文件均在正文前注明固定 commit、原始路径、源 blob SHA、原始行号范围和完整性标记；源内容置于 BEGIN/END ORIGINAL SOURCE 标记之间。
- 10 个材料文件已逐一从审计分支回读；均存在，源 blob SHA/文件范围元数据齐全，且 BEGIN/END 标记成对存在。

## Gemini 提交完整性检查要求

请在同一独立 Gemini 对话中上传以上 10 个文件。开始审计前，先逐项回答：

1. 是否收到全部 10 个文件，逐一列出文件名。
2. 是否完整读取每个文件；分别给出实际读取字符数、源码行数/片段覆盖范围。
3. 五个 `test_lan_p2p_core.py` 分片是否按 1/5 至 5/5 顺序连续覆盖 1–9656；有无缺片、重复或截断。
4. 是否正确区分源文件内容与每个材料文件的来源/完整性头部。
5. 如任何文件未完整读取、解析失败或上下文容量不足，明确指出具体文件和未读取范围；在此之前不得给出完整审计结论。

完整性确认后，再开展独立审计。审计应围绕实际代码与测试证据，覆盖双向 Android↔Python UDP JSON envelope 编码/解码、HMAC/canonical 字节一致性、有效与无效输入、Unicode/转义/嵌套 JSON、边界长度、异常处理、回归覆盖及测试是否真实执行目标实现。对每项发现给出准确路径/行号、触发条件、可复现事件序列、预期/实际差异、影响、证据和现有测试覆盖；区分已证明、高可信待验证、一般建议。不得把建议写成已证实缺陷，不得推断未提供的代码或运行环境。

**独立性要求**：不要引用或推断其他批次的报告/结论；本批仅依据这 10 个文件和固定基线材料作判断。原始报告收回后只归档，不进行我方技术复核，直到 01A–05 全部批次收齐。
