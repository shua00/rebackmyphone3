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
    python unify_headers.py --root /path       # 默认只读审计
    python unify_headers.py --dry-run --root /path  # 预览计划
    python unify_headers.py --apply --root /path    # 显式写入
    python unify_headers.py --restore path/to/File --apply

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
import ntpath

# ============================ 配置区 ============================
TARGET_BUILD_BATCH     = "20261111-2000"
TARGET_PROTOCOL        = "v2"
TARGET_CHANGE_TIME     = "2026-11-12 22:45"
TARGET_CHANGE_SUMMARY  = "v2.0 通道可视化 + v2.0.1 架构优化 + 修复版本常量"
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
    "TrackingService.java": {
        "kind": "java", "style": "list",
        "title": "TrackingService.java — 全内核高并发后台同步与常驻常活引擎",
        "extra_meta": ["运行功耗 : 极轻量级 (深度适配低内存设备)"],
    },
    "MainActivity.java": {
        "kind": "java", "style": "list",
        "title": "MainActivity.java — 智能化多重引导与权限强力对抗中心",
        "extra_meta": ["兼容标准 : Android 6.0 (M) -> Android 14 (U) 全适配"],
    },
    "ChatActivity.java": {
        "kind": "java", "style": "list",
        "title": "ChatActivity.java — 局域网聊天界面（LAN 对讲机 UI）",
    },

    # ===== Java —— 小工具类（single 风格）=====
    "BootReceiver.java": {
        "kind": "java", "style": "single",
        "title": "BootReceiver.java — 开机自启入口（FGS 主通道 + JobScheduler 兜底）",
    },
    "SmsReceiver.java": {
        "kind": "java", "style": "single",
        "title": "SmsReceiver.java — 短信指令接收器（abortBroadcast + goAsync）",
    },
    "MyAccessibilityService.java": {
        "kind": "java", "style": "single",
        "title": "MyAccessibilityService.java — 无障碍保活外壳（不监听屏幕内容）",
    },
    "LauncherIconUtils.java": {
        "kind": "java", "style": "single",
        "title": "LauncherIconUtils.java — 桌面图标显示/隐藏统一入口",
    },
    "FileLogger.java": {
        "kind": "java", "style": "single",
        "title": "FileLogger.java — 单线程写文件 + 跨天轮转 + 内存快照",
        # 示例：未来若想加自定义元数据，打开下面这行即可
        # "extra_meta": ["线程模型 : 单线程 ExecutorService 串行写盘"],
    },
    "KeepAliveJobService.java": {
        "kind": "java", "style": "single",
        "title": "KeepAliveJobService.java — JobScheduler 周期保活",
    },
    "DeviceInfoUtils.java": {
        "kind": "java", "style": "single",
        "title": "DeviceInfoUtils.java — 电量 / WiFi / IP / 热点采集",
    },
    "DialerReceiver.java": {
        "kind": "java", "style": "single",
        "title": "DialerReceiver.java — 拨号盘暗号入口",
    },
    "PowerConnectedReceiver.java": {
        "kind": "java", "style": "single",
        "title": "PowerConnectedReceiver.java — 充电恢复兜底广播",
    },
    "LegacyNetworkReceiver.java": {
        "kind": "java", "style": "single",
        "title": "LegacyNetworkReceiver.java — 低版本网络恢复广播",
    },
    "MyDeviceAdminReceiver.java": {
        "kind": "java", "style": "single",
        "title": "MyDeviceAdminReceiver.java — 设备管理器空壳",
    },
    "BuildInfo.java": {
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
    "AndroidManifest.xml": {
        "kind": "xml", "style": "xml_modify_log",
        "title": "AndroidManifest.xml — 应用清单与组件声明",
    },
    "activity_chat.xml": {
        "kind": "xml", "style": "single",
        "title": "activity_chat.xml — 对讲机界面布局（ScrollView + 输入栏）",
    },
    "accessibility_service_config.xml": {
        "kind": "xml", "style": "single",
        "title": "accessibility_service_config.xml — 无障碍配置（只保活，不抓屏）",
    },
    "device_admin.xml": {
        "kind": "xml", "style": "single",
        "title": "device_admin.xml — 设备管理器策略声明",
    },

    # ===== YAML —— GitHub Actions（行注释 # 风格）=====
    "build.yml": {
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
                m_date = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?)$', s)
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
                m = re.match(r'^(\d{4}-\d{2}-\d{2}(?:\s+\d{2}:\d{2})?)\s+(.+)$', s)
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

    if newline == "\r\n":
        new_content = new_content.replace("\n", "\r\n")

    return (status, new_content)


def _safe_relative_path(value):
    raw = str(value or "").replace("\\", "/")
    drive, _ = ntpath.splitdrive(raw)
    parts = raw.split("/")
    if not raw or drive or raw.startswith("/") or any(part in ("", ".", "..") for part in parts):
        raise ValueError("unsafe repository-relative path")
    return "/".join(parts)


def _assert_safe_repo_path(root, relative, allow_missing=True):
    relative = _safe_relative_path(relative)
    current = root
    parts = relative.split("/")
    for index, part in enumerate(parts):
        current = os.path.join(current, part)
        try:
            info = os.lstat(current)
        except FileNotFoundError:
            if allow_missing:
                return current
            raise
        if os.path.islink(current):
            raise ValueError("symlink path rejected: " + relative)
        if index < len(parts) - 1 and not os.path.isdir(current):
            raise ValueError("non-directory parent: " + relative)
    return current


def _ensure_backup_root(root, create=False):
    path = os.path.join(root, BACKUP_DIR)
    try:
        info = os.lstat(path)
    except FileNotFoundError:
        if not create:
            return path
        os.mkdir(path)
        info = os.lstat(path)
    if os.path.islink(path) or not os.path.isdir(path):
        raise ValueError("backup root must be a real directory inside repository")
    if os.path.commonpath([root, os.path.realpath(path)]) != root:
        raise ValueError("backup root escapes repository")
    return path


def _atomic_write_bytes(path, data, mode):
    parent = os.path.dirname(path) or "."
    descriptor, temporary = tempfile.mkstemp(prefix=".unify_headers_", dir=parent)
    try:
        with os.fdopen(descriptor, "wb") as stream:
            stream.write(data)
            stream.flush()
            os.fsync(stream.fileno())
        if mode is not None:
            os.chmod(temporary, mode)
        os.replace(temporary, path)
    except Exception:
        try:
            os.unlink(temporary)
        except OSError:
            pass
        raise


# ==================== 主流程 ====================

def main():
    parser = argparse.ArgumentParser(description="一键统一项目头部注释（双层架构）")
    parser.add_argument("--root", default=".", help="项目根目录")
    mode_group = parser.add_mutually_exclusive_group()
    mode_group.add_argument("--dry-run", action="store_true", help="仅预览计划，不写文件")
    mode_group.add_argument("--apply", action="store_true", help="显式执行备份与写入")
    parser.add_argument("--restore", metavar="REPO_RELATIVE_PATH",
                        help="按仓库相对路径从 .header_backup/ 精确恢复")
    args = parser.parse_args()
    root = os.path.realpath(os.path.abspath(args.root))

    if args.restore:
        try:
            rel = _safe_relative_path(args.restore)
            backup_root = _ensure_backup_root(root, create=False)
            backup = _assert_safe_repo_path(root, BACKUP_DIR + "/" + rel, allow_missing=False)
            target = _assert_safe_repo_path(root, rel, allow_missing=False)
            if os.path.commonpath([backup_root, os.path.realpath(backup)]) != backup_root:
                raise ValueError("backup escapes backup root")
            if not os.path.isfile(backup) or not os.path.isfile(target):
                raise FileNotFoundError("exact backup or target missing")
            if not args.apply:
                label = "DRY-RUN" if args.dry_run else "AUDIT"
                print(label + " restore plan: " + rel + " (pass --apply to write)")
                return
            with open(backup, "rb") as stream:
                data = stream.read()
            _atomic_write_bytes(target, data, os.stat(backup).st_mode & 0o777)
            print("restored " + rel)
        except Exception as exc:
            print("restore failed: " + str(exc))
            sys.exit(1)
        return

    mode = "APPLY（显式写入）" if args.apply else ("DRY-RUN（仅预览）" if args.dry_run else "AUDIT（默认只读）")
    print("=" * 64)
    print("  unify_headers.py（双层架构 v3）")
    print("=" * 64)
    print("  项目根目录  : " + root)
    print("  构建批次    : " + str(TARGET_BUILD_BATCH))
    print("  协议版本    : " + str(TARGET_PROTOCOL))
    print("  新条目      : " + str(TARGET_CHANGE_TIME) + "  " + str(TARGET_CHANGE_SUMMARY))
    print("  历史上限    : " + str(MAX_HISTORY))
    print("  模式        : " + mode)
    print("=" * 64)

    stats = {"changed": 0, "migrated": 0, "added": 0,
             "unchanged": 0, "skip": 0, "fail": 0}
    found_names = set()
    migrated_files = []
    plans = []

    # Complete preflight before creating backups or changing any source file.
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS and
                       not os.path.islink(os.path.join(dirpath, d))]
        for fn in filenames:
            if fn not in FILES_CONFIG:
                continue
            found_names.add(fn)
            path = os.path.join(dirpath, fn)
            rel = os.path.relpath(path, root).replace(os.sep, "/")
            try:
                _assert_safe_repo_path(root, rel, allow_missing=False)
                status, new_content = process_file(path, FILES_CONFIG[fn])
                if status != "unchanged":
                    backup_rel = BACKUP_DIR + "/" + rel
                    backup = _assert_safe_repo_path(root, backup_rel, allow_missing=True)
                    if os.path.lexists(backup):
                        raise FileExistsError("backup already exists; refusing overwrite: " + rel)
                    plans.append((rel, path, backup, status, new_content))
                else:
                    stats["unchanged"] += 1
                    print("  · " + rel + "   (无需修改)")
            except Exception as exc:
                print("  ✗ " + rel + "\n      处理失败: " + str(exc))
                stats["fail"] += 1

    missing = [fn for fn in FILES_CONFIG if fn not in found_names]
    if stats["fail"]:
        print("Preflight failed; no source files or backups changed.")
        sys.exit(1)

    for rel, path, backup, status, content in plans:
        tag = {"changed": "更新", "migrated": "迁移(双层)", "added": "新增"}[status]
        if not args.apply:
            if args.dry_run:
                print("  ✓ " + rel + "   (预览: " + tag + ")")
                for line in content.splitlines()[:14]:
                    print("      | " + line)
            else:
                print("  · " + rel + "   (" + status + "; read-only, pass --apply to write)")
            stats[status] += 1
            if status == "migrated":
                migrated_files.append(rel)

    if args.apply and plans:
        created_backups = []
        written = []
        originals = {}
        try:
            backup_root = _ensure_backup_root(root, create=True)
            # Create every backup before the first source write.
            for rel, path, backup, status, content in plans:
                backup_rel = BACKUP_DIR + "/" + rel
                backup = _assert_safe_repo_path(root, backup_rel, allow_missing=True)
                parent_rel = os.path.dirname(backup_rel).replace(os.sep, "/")
                if parent_rel and parent_rel != BACKUP_DIR:
                    current = backup_root
                    for part in parent_rel.split("/")[1:]:
                        current = os.path.join(current, part)
                        if not os.path.exists(current):
                            os.mkdir(current)
                        if os.path.islink(current) or not os.path.isdir(current):
                            raise ValueError("unsafe backup parent: " + rel)
                _assert_safe_repo_path(root, backup_rel, allow_missing=True)
                if os.path.lexists(backup):
                    raise FileExistsError("backup already exists: " + rel)
                with open(path, "rb") as stream:
                    original = stream.read()
                mode_bits = os.stat(path).st_mode & 0o777
                descriptor = os.open(backup, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
                with os.fdopen(descriptor, "wb") as stream:
                    stream.write(original)
                    stream.flush()
                    os.fsync(stream.fileno())
                os.chmod(backup, mode_bits)
                created_backups.append(backup)
                originals[path] = (original, mode_bits)

            # Atomic per-file replacement; if any replacement fails, restore all
            # already-written files from their in-memory pre-transaction bytes.
            for rel, path, backup, status, content in plans:
                _atomic_write_bytes(path, content.encode("utf-8"), originals[path][1])
                written.append(path)
                print("  ✓ " + rel + "   (" +
                      {"changed": "更新", "migrated": "迁移(双层)", "added": "新增"}[status] + ")")
                stats[status] += 1
                if status == "migrated":
                    migrated_files.append(rel)
        except Exception as exc:
            rollback_errors = []
            for path in reversed(written):
                original, mode_bits = originals[path]
                try:
                    _atomic_write_bytes(path, original, mode_bits)
                except Exception as rollback_exc:
                    rollback_errors.append(path + ": " + str(rollback_exc))
            if not written:
                for backup in reversed(created_backups):
                    try:
                        os.unlink(backup)
                    except OSError:
                        pass
            message = "write transaction failed; rollback " + (
                "completed" if not rollback_errors else "INCOMPLETE: " + "; ".join(rollback_errors))
            print(message + ": " + str(exc))
            sys.exit(1)

    print()
    print("-" * 64)
    print("  统计: 更新 {} | 迁移 {} | 新增 {} | 无变化 {} | 跳过 {} | 失败 {}".format(
        stats["changed"], stats["migrated"], stats["added"],
        stats["unchanged"], stats["skip"], stats["fail"]))
    if missing:
        print("  未找到以下文件（请确认路径或调整 FILES_CONFIG）:")
        for fn in missing:
            print("    - " + fn)
    if not args.dry_run and plans:
        print("  备份目录: " + os.path.join(root, BACKUP_DIR))
    print("-" * 64)
    if migrated_files and not args.dry_run:
        print("  ⚠️ 以下文件已完成双层迁移，请手动清理第二块中旧元数据：")
        for rel in migrated_files:
            print("    · " + rel)
    sys.exit(0 if stats["fail"] == 0 else 1)


if __name__ == "__main__":
    main()
