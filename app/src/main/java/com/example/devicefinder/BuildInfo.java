/*
 * ============================================================
 *  BuildInfo.java — 构建身份与协议版本统一入口
 * ------------------------------------------------------------
 *  构建批次 : BUILD-IDENTITY-A1
 *  协议版本 : v2
 *  最后修改 : 2026-12-17（增加无密钥构建身份字段）
 * ============================================================
 */

package com.example.devicefinder;

public final class BuildInfo {
    /** 协议版本：机器读。v1=旧 FIND_ME_MSG，v2=FLOAT/CHAT 新前缀 */
    public static final int PROTOCOL_VERSION = 2;

    /** 手动版本标签；保留既有格式，避免影响现有识别与诊断。 */
    private static final String CUSTOM_TAG = "-V2520";

    /** 人类可读版本标签，不作为唯一构建身份。 */
    public static final String BUILD_VERSION = BuildConfig.AUTO_BUILD_VERSION + CUSTOM_TAG;

    /** 唯一构建身份：来源、Run/Attempt、Commit、时间戳及 Variant 的组合。 */
    public static final String BUILD_ID = BuildConfig.BUILD_ID;

    /** 构建来源：github_actions 或 local。 */
    public static final String BUILD_SOURCE = BuildConfig.BUILD_SOURCE;

    /** 完整 Git commit；无法取得时为 unknown。 */
    public static final String GIT_COMMIT = BuildConfig.GIT_COMMIT;

    /** UTC 构建时间，ISO-8601 毫秒精度。 */
    public static final String BUILD_TIME_UTC = BuildConfig.BUILD_TIME_UTC;

    /** ISO-8601 display timestamp in fixed UTC+08:00. */
    public static final String BUILD_TIME_UTC8 = BuildConfig.BUILD_TIME_UTC8;

    /** Gradle 实际构建变体，例如 debug 或 release。 */
    public static final String BUILD_VARIANT = BuildConfig.BUILD_VARIANT;

    /** GitHub Actions Run ID；本地构建为 none。 */
    public static final String BUILD_RUN_ID = BuildConfig.BUILD_RUN_ID;

    /** GitHub Actions Run Attempt；本地构建为 none。 */
    public static final String BUILD_RUN_ATTEMPT = BuildConfig.BUILD_RUN_ATTEMPT;

    /** true/false；无法读取 Git 状态时为 unknown。 */
    public static final String BUILD_DIRTY = BuildConfig.BUILD_DIRTY;

    private BuildInfo() {}
}
