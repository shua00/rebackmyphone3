#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
================================================================================
  unify_headers.py — 一键统一项目头部注释（双层架构，v3）
--------------------------------------------------------------------------------
  构建批次 : 20261111-2000
  协议版本 : v2
  最后修改 : 2026-11-11 19:45（对称化：所有 build_*_header 均支持 extra_meta）
--------------------------------------------------------------------------------
  设计：
    · 第一块注释（元数据层）：构建批次 / 协议版本 / 最后修改 / [自定义元数据] / 改动记录
      → 由本脚本维护，每次运行自动更新
    · 第二块注释（详细说明层）：架构加固 / 运维手册 / 白皮书 / 修改记录等
      → 由人工维护，脚本永不触碰

  自定义元数据（extra_meta）：
    · FILES_CONFIG 中可选字段，用于在"最后修改"和"改动记录"之间插入文件特有信息
    · 例：TrackingService "运行功耗"、MainActivity "兼容标准"
    · 不填 = 无该行；填了 = 每次运行保持（不会因模板覆盖而丢失）

  迁移逻辑（自动识别，无需手工）：
    · 头部只有一块且是"混合型"（含详细说明特征）→ 迁移
      原整块保留为第二块，第一块新建元数据
    · 头部已是"双层" → 只更新第一块，第二块原样保留
    · 头部只有一块且是"纯元数据" → 只更新第一块
    · 头部不存在 → 插入第一块

  幂等性：
    · 相同条目自动去重（同日期同时间视为重复）
    · 头部内容未变时状态为 unchanged，不写文件
    · 迁移后二次运行不会重复迁移

  用法 :
    python unify_headers.py                    # 扫描当前目录及其子目录
    python unify_headers.py --dry-run          # 只预览，不写文件
    python unify_headers.py --root /path       # 指定项目根
    python unify_headers.py --restore FILE     # 从备份恢复指定文件

  日常使用 :
    每次改完代码，修改下方【配置区】三个常量：
      TARGET_BUILD_BATCH     本次发布批次（仅批次发布时改）
      TARGET_CHANGE_TIME     本次改动时间（分钟精度）
      TARGET_CHANGE_SUMMARY  本次改动一句话摘要
    然后执行 python unify_headers.py 即可。
================================================================================
"""

import os
import sys
import re
import shutil
import argparse
import tempfile

# ============================ 配置区 ============================
TARGET_BUILD_BATCH     = None  # 必须由每次计划操作显式提供
TARGET_PROTOCOL        = "v2"
TARGET_CHANGE_TIME     = None  # 必须是实际源码变更时间，GMT+8
TARGET_CHANGE_SUMMARY  = None  # 必须是该批次真实变更摘要
MAX_HISTORY            = 3
BACKUP_DIR             = ".header_backup"

# 每个文件处理配置：
#   kind       = java / py / xml / yml
#   style      = list（元数据 + 最近 N 条改动记录）/ single（元数据单行）
#   title      = 头部第一行标题
#   extra_meta = 可选，list[str]，插在"最后修改"之后、"改动记录"之前（list）
#                或"最后修改"之后、"分隔线"之前（single）
FILES_CONFIG = {
    # ===== Java —— 关键大文件（list 风格）=====
    "app/src/main/java/com/example/devicefinder/TrackingService.java": {
        "kind": "java", "style": "list",
        "title": "TrackingService.java — 全内核高并发后台同步与常驻常活引擎",
        "extra_meta": ["运行功耗 : 极轻量级 (深度适配低内存设备)"],
    },
    "app/src/main/java/com/example/devicefinder/MainActivity.java": {
        "kind": "java", "style": "list",
        "title": "MainActivity.java — 智能化多重引导与权限强力对抗中心",
        "extra_meta": ["兼容标准 : Android 6.0 (M) -> Android 14 (U) 全适配"],
    },
    "app/src/main/java/com/example/devicefinder/ChatActivity.java": {
        "kind": "java", "style": "list",
        "title": "ChatActivity.java — 局域网聊天界面（LAN 对讲机 UI）",
    },

    # ===== Java —— 小工具类（single 风格）=====
    "app/src/main/java/com/example/devicefinder/BootReceiver.java": {
        "kind": "java", "style": "single",
        "title": "BootReceiver.java — 开机自启入口（FGS 主通道 + JobScheduler 兜底）",
    },
    "app/src/main/java/com/example/devicefinder/SmsReceiver.java": {
        "kind": "java", "style": "single",
        "title": "SmsReceiver.java — 短信指令接收器（abortBroadcast + goAsync）",
    },
    "app/src/main/java/com/example/devicefinder/MyAccessibilityService.java": {
        "kind": "java", "style": "single",
        "title": "MyAccessibilityService.java — 无障碍保活外壳（不监听屏幕内容）",
    },
    "app/src/main/java/com/example/devicefinder/LauncherIconUtils.java": {
        "kind": "java", "style": "single",
        "title": "LauncherIconUtils.java — 桌面图标显示/隐藏统一入口",
    },
    "app/src/main/java/com/example/devicefinder/FileLogger.java": {
        "kind": "java", "style": "single",
        "title": "FileLogger.java — 单线程写文件 + 跨天轮转 + 内存快照",
        # 示例：未来若想加自定义元数据，打开下面这行即可
        # "extra_meta": ["线程模型 : 单线程 ExecutorService 串行写盘"],
    },
    "app/src/main/java/com/example/devicefinder/KeepAliveJobService.java": {
        "kind": "java", "style": "single",
        "title": "KeepAliveJobService.java — JobScheduler 周期保活",
    },
    "app/src/main/java/com/example/devicefinder/DeviceInfoUtils.java": {
        "kind": "java", "style": "single",
        "title": "DeviceInfoUtils.java — 电量 / WiFi / IP / 热点采集",
    },
    "app/src/main/java/com/example/devicefinder/DialerReceiver.java": {
        "kind": "java", "style": "single",
        "title": "DialerReceiver.java — 拨号盘暗号入口",
    },
    "app/src/main/java/com/example/devicefinder/PowerConnectedReceiver.java": {
        "kind": "java", "style": "single",
        "title": "PowerConnectedReceiver.java — 充电恢复兜底广播",
    },
    "app/src/main/java/com/example/devicefinder/LegacyNetworkReceiver.java": {
        "kind": "java", "style": "single",
        "title": "LegacyNetworkReceiver.java — 低版本网络恢复广播",
    },
    "app/src/main/java/com/example/devicefinder/MyDeviceAdminReceiver.java": {
        "kind": "java", "style": "single",
        "title": "MyDeviceAdminReceiver.java — 设备管理器空壳",
    },
    "app/src/main/java/com/example/devicefinder/BuildInfo.java": {
        "kind": "java", "style": "single",
        "title": "BuildInfo.java — 版本唯一来源（协议版本 + 手动标签）",
    },

    # ===== Python —— 关键大文件（list 风格）=====
    "rescue2.py": {
        "kind": "py", "style": "list",
        "title": "rescue2.py — 局域网救援/调试终端（Ultimate v2 协议）",
    },
    "server2.py": {
        "kind": "py", "style": "list",
        "title": "server2.py — 全功能同步服务（v2 协议稳定版）",
    },
    "chat.py": {
        "kind": "py", "style": "list",
        "title": "chat.py — 局域网对讲机 Web 前端（代理/独立双模）",
    },
    "analyze_reports.py": {
        "kind": "py", "style": "single",
        "title": "analyze_reports.py — 上报数据分析（纯命令行，无第三方依赖）",
    },

    # ===== XML —— 关键文件（修改记录段落）=====
    "app/src/main/AndroidManifest.xml": {
        "kind": "xml", "style": "xml_modify_log",
        "title": "AndroidManifest.xml — 应用清单与组件声明",
    },
    "app/src/main/res/layout/activity_chat.xml": {
        "kind": "xml", "style": "single",
        "title": "activity_chat.xml — 对讲机界面布局（ScrollView + 输入栏）",
    },
    "app/src/main/res/xml/accessibility_service_config.xml": {
        "kind": "xml", "style": "single",
        "title": "accessibility_service_config.xml — 无障碍配置（只保活，不抓屏）",
    },
    "app/src/main/res/xml/device_admin.xml": {
        "kind": "xml", "style": "single",
        "title": "device_admin.xml — 设备管理器策略声明",
    },

    # ===== YAML —— GitHub Actions（行注释 # 风格）=====
    ".github/workflows/build.yml": {
        "kind": "yml", "style": "single",
        "title": "build.yml — GitHub Actions 构建流水线（JDK 17 + Gradle 8.4）",
    },
}

SKIP_DIRS = {"build", ".git", ".gradle", ".idea", BACKUP_DIR,
             "__pycache__", "node_modules", ".header_backup", "gradle"}
# =================================================================


# ==================== 头部定位 ====================

def find_java_header(content):
    """Java 文件开头第一个块注释，且含头部特征关键字"""
    m = re.match(r'\s*(/\*[\s\S]*?\*/)', content)
    if m:
        header = m.group(1)
        if re.search(r'(构建|协议版本|最后修改|改动记录|=====)', header):
            return (m.start(1), m.end(1), header)
    return None


def find_python_header(content):
    """Python 文件第一个模块 docstring（跳过 shebang / coding）"""
    pos = 0
    m = re.match(r'#![^\n]*\n', content)
    if m:
        pos = m.end()
    m = re.match(r'#.*coding[:=][^\n]*\n', content[pos:])
    if m:
        pos += m.end()
    m = re.match(r'\s*("""[\s\S]*?"""|\'\'\'[\s\S]*?\'\'\')', content[pos:])
    if m:
        header = m.group(1)
        if re.search(r'(构建批次|协议版本|BUILD_VERSION|DeviceFinder|改动记录|=====)', header):
            return (pos + m.start(1), pos + m.end(1), header)
    return None


def find_xml_header(content):
    """XML 文件声明后的第一个注释块，且含头部特征关键字"""
    pos = 0
    m = re.match(r'\s*<\?xml[^?]*\?>', content)
    if m:
        pos = m.end()
    m = re.search(r'(<!--[\s\S]*?-->)', content[pos:])
    if m:
        header = m.group(1)
        if re.search(r'(构建批次|协议版本|修改记录|应用清单|=====)', header):
            return (pos + m.start(1), pos + m.end(1), header)
    return None


def find_yml_header(content):
    """YAML 文件顶部连续的 # 注释块"""
    m = re.match(r'((?:#[^\n]*\n)+)', content)
    if not m:
        return None
    block = m.group(1).rstrip("\n")
    if re.search(r'(构建批次|协议版本|=====)', block):
        return (0, len(block), block)
    return None


def find_second_header(content, first_end, kind):
    """在第一块之后（跳过空白）查找第二块注释（详细说明层）"""
    rest = content[first_end:]
    if kind == "java":
        m = re.match(r'\s*(/\*[\s\S]*?\*/)', rest)
    elif kind == "py":
        m = re.match(r'\s*("""[\s\S]*?"""|\'\'\'[\s\S]*?\'\'\')', rest)
    elif kind == "xml":
        m = re.match(r'\s*(<!--[\s\S]*?-->)', rest)
    elif kind == "yml":
        # YAML 一般不做详细说明层，跳过
        return None
    else:
        return None
    if m:
        block = m.group(1)
        # 至少 3 行，防误匹配单行注释
        if block.count('\n') >= 2:
            return (first_end + m.start(1), first_end + m.end(1), block)
    return None


def has_detail_content(header_text):
    """
    判断头部是否混合了详细说明（而非纯元数据）。
    特征 1：内容行数 > 18（纯元数据行数 ≈ 10~14）
    特征 2：含强特征词（架构手册 / 白皮书 / 抢救等）
            注意：特征词采用"带上下文的组合词"而非裸 emoji，
                  避免日志示例里出现的裸 emoji（📱 🚀）误触发。
    """
    content_lines = [
        l for l in header_text.split('\n')
        if l.strip() and not re.match(r'^\s*[\*#]?\s*[=─—\-]{5,}', l)
    ]
    if len(content_lines) > 18:
        return True
    strong_words = [
        '架构加固', '运维手册', '白皮书', '实战手册', '全链路',
        '📱 追踪引擎', '🚀 假死抢救', '🛡️ 客户端', '🔧 一键',
        '防爆', '抢救',
    ]
    return any(w in header_text for w in strong_words)


# ==================== 历史条目提取 ====================

def extract_history_entries(header_text, kind):
    """从头部文本中提取改动记录条目（倒序保持）"""
    entries = []
    marker = re.search(r'(?:改动记录|修改记录)', header_text)
    if marker:
        section = header_text[marker.start():]
        if kind == "xml":
            current_time, current_items = None, []
            for line in section.split("\n"):
                s = line.strip()
                if s.startswith("=") or s == "-->" or s == "*/" or s == '"""':
                    break
                m_date = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)$', s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main(), s)
                if m_date:
                    if current_time:
                        entries.append((current_time, "；".join(current_items)))
                    current_time = m_date.group(1)
                    current_items = []
                elif s.startswith("-") and current_time:
                    item = s.lstrip("-").strip()
                    if item:
                        current_items.append(item)
            if current_time:
                entries.append((current_time, "；".join(current_items)))
        else:
            for line in section.split("\n"):
                s = re.sub(r'^[\s\*#]+', '', line).strip()
                if not s or s.startswith("=") or s in ("*/", '"""'):
                    continue
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2}(?:\s+[+-]\d{2}:\d{2})?)?)\s+(.+)$', s)
                if m:
                    entries.append((m.group(1).strip(), m.group(2).strip()))

    # 兼容旧格式（无独立改动记录段落时）
    if not entries:
        m = re.search(
            r'(?:最后修改|构建版本)\s*[:：]\s*(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?|\d{8}-\d{4})',
            header_text
        )
        if m:
            raw = m.group(1).strip()
            if re.match(r'^\d{8}-\d{4}$', raw):
                raw = f"{raw[0:4]}-{raw[4:6]}-{raw[6:8]} {raw[9:11]}:{raw[11:13]}"
            entries.append((raw, "（历史，摘要见 CHANGELOG.txt）"))
    return entries


def build_new_history(existing_history):
    """构造新历史：新条目置顶 → 去重 → 跳过同日旧最后修改"""
    new_history = [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
    seen = {TARGET_CHANGE_TIME}
    today_only = TARGET_CHANGE_TIME.split(" ")[0]
    for t, s in existing_history:
        if t in seen:
            continue
        # 跳过同日期的"最后修改"格式（已经被 build_*_header 的 latest 行覆盖）
        if t == today_only:
            continue
        seen.add(t)
        new_history.append((t, s))
    return new_history


# ==================== 头部构建 ====================

def _pick_latest(history):
    return history[0] if history else (TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)


def build_java_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ------------------------------------------------------------",
        f" *  改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f" *    {t:<17} {s}")
    lines.append(" * ============================================================")
    lines.append(" */")
    return "\n".join(lines)


def build_java_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "/*",
        " * ============================================================",
        f" *  {title}",
        " * ------------------------------------------------------------",
        f" *  构建批次 : {TARGET_BUILD_BATCH}",
        f" *  协议版本 : {TARGET_PROTOCOL}",
        f" *  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f" *  {line}")
    lines += [
        " * ============================================================",
        " */",
    ]
    return "\n".join(lines)


def build_python_list_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "------------------------------------------------------------",
        f"改动记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t:<17} {s}")
    lines.append("============================================================")
    lines.append('"""')
    return "\n".join(lines)


def build_python_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        '"""',
        "============================================================",
        title,
        "------------------------------------------------------------",
        f"构建批次 : {TARGET_BUILD_BATCH}",
        f"协议版本 : {TARGET_PROTOCOL}",
        f"最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(line)
    lines += [
        "============================================================",
        '"""',
    ]
    return "\n".join(lines)


def build_xml_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "<!--",
        "=" * 80,
        f"  {title}",
        "~" * 80,
        f"  构建批次 : {TARGET_BUILD_BATCH}",
        f"  协议版本 : {TARGET_PROTOCOL}",
        f"  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"  {line}")
    lines += [
        "~" * 80,
        f"  修改记录（倒序，仅列最近 {MAX_HISTORY} 条，更早见 CHANGELOG.txt）:",
    ]
    for t, s in history[:MAX_HISTORY]:
        lines.append(f"  {t}")
        if s:
            for item in s.split("；"):
                item = item.strip()
                if item:
                    lines.append(f"    - {item}")
        else:
            lines.append("    - （无摘要）")
    lines.append("=" * 80)
    lines.append("-->")
    return "\n".join(lines)


def build_yml_single_header(title, history, extra_meta=None):
    lt, ls = _pick_latest(history)
    lines = [
        "# ============================================================",
        f"#  {title}",
        "# ------------------------------------------------------------",
        f"#  构建批次 : {TARGET_BUILD_BATCH}",
        f"#  协议版本 : {TARGET_PROTOCOL}",
        f"#  最后修改 : {lt}（{ls}）",
    ]
    if extra_meta:
        for line in extra_meta:
            lines.append(f"#  {line}")
    lines += [
        "# ============================================================",
    ]
    return "\n".join(lines)


def build_first_header(cfg, history):
    """统一入口：按 kind + style 分发到具体 build_*_header，并透传 extra_meta"""
    kind, style, title = cfg["kind"], cfg["style"], cfg["title"]
    extra = cfg.get("extra_meta")  # None 或 list[str]

    if kind == "java":
        if style == "list":
            return build_java_list_header(title, history, extra)
        return build_java_single_header(title, history, extra)

    if kind == "py":
        if style == "list":
            return build_python_list_header(title, history, extra)
        return build_python_single_header(title, history, extra)

    if kind == "xml":
        # XML 只有 xml_modify_log（list 类）和 single 两种语义，
        # 但模板统一为 list 风格（含修改记录段），故都走 build_xml_header
        return build_xml_header(title, history, extra)

    if kind == "yml":
        return build_yml_single_header(title, history, extra)

    return None


# ==================== 只读结构审计 ====================

def audit_file(path, cfg):
    """只识别现有头部结构，不生成新元数据、不写文件。"""
    with open(path, "rb") as stream:
        content = stream.read().decode("utf-8")
    kind = cfg["kind"]
    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)
    if not first:
        return "missing"
    _, first_end, first_text = first
    if find_second_header(content, first_end, kind):
        return "dual-layer"
    if has_detail_content(first_text):
        return "legacy-mixed"
    return "metadata-only"


# ==================== 单文件处理 ====================

def detect_newline(raw_bytes):
    return "\r\n" if b"\r\n" in raw_bytes else "\n"


def insert_header(content, header, kind):
    """在正确位置插入头部"""
    if kind == "java":
        m = re.search(r'^(package\s+[^\n]*;)', content, re.MULTILINE)
        if m:
            return content[:m.start(1)] + header + "\n\n" + content[m.start(1):]
        return header + "\n\n" + content
    elif kind == "py":
        lines = content.split("\n")
        idx = 0
        while idx < len(lines):
            line = lines[idx].strip()
            if line.startswith("#!") or re.match(r'#.*coding[:=]', line):
                idx += 1
            else:
                break
        before = "\n".join(lines[:idx])
        after = "\n".join(lines[idx:])
        return (before + "\n" + header + "\n\n" + after) if before \
            else (header + "\n\n" + content)
    elif kind == "xml":
        m = re.match(r'(\s*<\?xml[^?]*\?>\s*\n?)', content)
        if m:
            return content[:m.end()] + header + "\n" + content[m.end():]
        return header + "\n" + content
    elif kind == "yml":
        return header + "\n" + content
    return content


def process_file(path, cfg):
    with open(path, "rb") as f:
        raw_bytes = f.read()
    newline = detect_newline(raw_bytes)
    content = raw_bytes.decode("utf-8")
    kind = cfg["kind"]

    finder = {"java": find_java_header, "py": find_python_header,
              "xml": find_xml_header, "yml": find_yml_header}[kind]
    first = finder(content)

    if first:
        first_start, first_end, first_text = first
        second = find_second_header(content, first_end, kind)

        if second:
            # 情况 A：已是双层 → 只更新第一块
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
        elif has_detail_content(first_text):
            # 情况 B：混合型 → 迁移
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            # 原 first 整块原样保留为第二块
            new_content = (content[:first_start]
                           + new_first + "\n\n"
                           + first_text
                           + content[first_end:])
            status = "migrated"
        else:
            # 情况 C：纯元数据 → 只更新
            existing_history = extract_history_entries(first_text, kind)
            new_first = build_first_header(cfg, build_new_history(existing_history))
            new_content = content[:first_start] + new_first + content[first_end:]
            status = "changed"
    else:
        # 情况 D：无头部 → 首次新增
        new_first = build_first_header(
            cfg, [(TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY)]
        )
        new_content = insert_header(content, new_first, kind)
        status = "added"

    if new_content == content:
        return ("unchanged", None)

    normalized = new_content.replace("\r\n", "\n").replace("\r", "\n")
    new_content = normalized.replace("\n", newline)
    return (status, new_content)


# ==================== 主流程 ====================

def _safe_relative_path(value):
    if not value or os.path.isabs(value) or value.startswith('\\\\') or (len(value) > 1 and value[1] == ':'): raise ValueError('restore path must be relative')
    normalized = value.replace('\\', '/')
    parts = normalized.split('/')
    if any(part in ('', '.', '..') for part in parts): raise ValueError('unsafe path segment')
    return '/'.join(parts)

def _atomic_write(path, data, mode=None):
    parent = os.path.dirname(path) or '.'
    os.makedirs(parent, exist_ok=True)
    fd, temp_path = tempfile.mkstemp(prefix='.unify_headers_', dir=parent)
    try:
        with os.fdopen(fd, 'wb') as stream: stream.write(data); stream.flush(); os.fsync(stream.fileno())
        if mode is not None: os.chmod(temp_path, mode)
        os.replace(temp_path, path)
    except Exception:
        try: os.unlink(temp_path)
        except OSError: pass
        raise

def main():
    global TARGET_BUILD_BATCH, TARGET_CHANGE_TIME, TARGET_CHANGE_SUMMARY
    parser = argparse.ArgumentParser(description='一键统一项目头部注释')
    parser.add_argument('--root', default='.', help='项目根目录')
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--audit', action='store_true', help='只读结构审计（默认）')
    mode.add_argument('--dry-run', action='store_true', help='预览计划，不写文件')
    mode.add_argument('--apply', action='store_true', help='显式执行写入/恢复')
    parser.add_argument('--build-batch', help='显式构建批次标识')
    parser.add_argument('--change-time', help='真实源码变更时间，格式 YYYY-MM-DD HH:MM +08:00')
    parser.add_argument('--change-summary', help='本批真实变更摘要')
    parser.add_argument('--restore', metavar='REPO_RELATIVE_PATH', help='按仓库相对路径精确恢复')
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))
    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            target = os.path.join(root, *rel.split('/'))
            backup_root = os.path.realpath(os.path.join(root, BACKUP_DIR))
            if os.path.commonpath([root, os.path.realpath(target)]) != root: raise ValueError('target escapes root')
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root: raise ValueError('backup escapes backup root')
            if os.path.islink(target) or os.path.islink(backup): raise ValueError('symlink restore path rejected')
            if not os.path.isfile(backup) or not os.path.isfile(target): raise FileNotFoundError('exact backup or target missing')
            if not args.apply:
                print(('DRY-RUN' if args.dry_run else 'AUDIT') + ' restore plan: ' + rel + ' (pass --apply to write)')
            else:
                with open(backup, 'rb') as stream: data = stream.read()
                _atomic_write(target, data, os.stat(backup).st_mode & 0o777)
                print('restored ' + rel)
        except Exception as exc: print('restore failed: ' + str(exc)); sys.exit(1)
        return

    if not args.apply and not args.dry_run:
        failures, reports = [], []
        for rel, cfg in FILES_CONFIG.items():
            try:
                rel = _safe_relative_path(rel)
                path = os.path.join(root, *rel.split('/'))
                if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
                if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
                reports.append((rel, audit_file(path, cfg)))
            except Exception as exc: failures.append((rel, str(exc)))
        for rel, status in reports: print(rel + ': ' + status)
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        if failures:
            print('AUDIT failed; no files changed.'); sys.exit(1)
        print('AUDIT: read-only; no files or backups written.')
        return

    missing = [name for name, value in (
        ('--build-batch', args.build_batch),
        ('--change-time', args.change_time),
        ('--change-summary', args.change_summary),
    ) if not value or not value.strip()]
    if missing:
        parser.error('planned dry-run/apply requires explicit ' + ', '.join(missing))
    try:
        parsed_time = __import__('datetime').datetime.strptime(args.change_time, '%Y-%m-%d %H:%M %z')
        if parsed_time.strftime('%z') != '+0800':
            parser.error('--change-time must use GMT+8 (+08:00)')
    except ValueError:
        parser.error('--change-time must match YYYY-MM-DD HH:MM +08:00')
    TARGET_BUILD_BATCH = args.build_batch.strip()
    TARGET_CHANGE_TIME = args.change_time.strip()
    TARGET_CHANGE_SUMMARY = args.change_summary.strip()

    plans, failures = [], []
    for rel, cfg in FILES_CONFIG.items():
        try:
            rel = _safe_relative_path(rel)
            path = os.path.join(root, *rel.split('/'))
            if os.path.commonpath([root, os.path.realpath(path)]) != root or os.path.islink(path): raise ValueError('unsafe target')
            if not os.path.isfile(path): raise FileNotFoundError('configured path missing')
            status, content = process_file(path, cfg)
            backup = os.path.join(root, BACKUP_DIR, *rel.split('/'))
            if status != 'unchanged' and os.path.lexists(backup): raise FileExistsError('backup exists; refusing overwrite')
            plans.append((rel, path, backup, status, content))
        except Exception as exc: failures.append((rel, str(exc)))
    if failures:
        for rel, reason in failures: print('FAIL ' + rel + ': ' + reason)
        print('Preflight failed; no source files changed.'); sys.exit(1)

    if args.dry_run:
        for rel, path, backup, status, content in plans: print(rel + ': ' + status)
        print('DRY-RUN: no files or backups written.'); return

    created_backups = []
    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            os.makedirs(os.path.dirname(backup), exist_ok=True)
            with open(path, 'rb') as source: original = source.read()
            fd = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd, 'wb') as stream: stream.write(original); stream.flush(); os.fsync(stream.fileno())
            shutil.copystat(path, backup)
            created_backups.append(backup)
    except Exception as exc:
        for backup in created_backups:
            try: os.unlink(backup)
            except OSError: pass
        print('Backup failed; sources unchanged: ' + str(exc)); sys.exit(1)

    try:
        for rel, path, backup, status, content in plans:
            if status == 'unchanged': continue
            _atomic_write(path, content.encode('utf-8'), os.stat(path).st_mode & 0o777)
            print('updated ' + rel + ': ' + status)
    except Exception as exc: print('write failed: ' + str(exc)); sys.exit(1)

if __name__ == '__main__':
    main()