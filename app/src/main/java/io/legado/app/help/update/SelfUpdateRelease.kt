package io.legado.app.help.update

import java.time.Instant

/**
 * 自有 Release 的解析规则：更新只能指向本项目的 GitHub Release，
 * 不能再去抓上游 LegadoTeam/legado 的发布记录（那是「源阅读」的包）。
 */
internal const val SELF_REPO_RELEASES_URL =
    "https://api.github.com/repos/pure-reader/chunjinyuedu/releases?per_page=30"

private const val ASSET_FULL = "chunjinyuedu-full.apk"
private const val ASSET_COMPACT = "chunjinyuedu-compact.apk"

/**
 * 从一次 Release 的资产里挑出当前安装包对应的 APK。
 * 精简版取 compact 资产，完整版取 full 资产；资产名有变动时再按关键字兜底。
 */
internal fun pickSelfUpdateAsset(assets: List<Asset>?, compact: Boolean): Asset? {
    val apks = assets.orEmpty().filter { it.isUploadedApk() }
    val exact = if (compact) ASSET_COMPACT else ASSET_FULL
    val keyword = if (compact) "compact" else "full"
    return apks.firstOrNull { it.name.equals(exact, ignoreCase = true) }
        ?: apks.firstOrNull { it.name.contains(keyword, ignoreCase = true) }
}

private fun Asset.isUploadedApk(): Boolean {
    if (state != "uploaded") return false
    if (contentType == "application/vnd.android.package-archive") return true
    return name.endsWith(".apk", ignoreCase = true)
}

/**
 * 把自有 Release 转成更新信息；找不到对应资产或解析不出版本号时返回 null（跳过该 Release）。
 */
internal fun GithubRelease.toSelfReleaseInfo(compact: Boolean): AppReleaseInfo? {
    val asset = pickSelfUpdateAsset(assets, compact) ?: return null
    val versionName = parseReleaseVersionName(tagName, asset.name)
    if (versionName.isBlank()) return null
    val createdAt = runCatching {
        Instant.parse(asset.createdAt).toEpochMilli()
    }.getOrDefault(0L)
    return AppReleaseInfo(
        appVariant = AppVariant.OFFICIAL,
        createdAt = createdAt,
        note = body.orEmpty(),
        name = asset.name,
        downloadUrl = asset.apkUrl,
        assetUrl = asset.url,
        versionName = versionName,
        size = asset.size
    )
}

/**
 * 自有更新直接用 GitHub 资产地址，不走上游那套 cdn.mgz.la 镜像改写。
 */
internal fun AppReleaseInfo.toSelfUpdateInfo(): AppUpdate.UpdateInfo {
    return AppUpdate.UpdateInfo(
        tagName = versionName,
        updateLog = note,
        downloadUrl = downloadUrl,
        fileName = name,
        size = size,
        createdAt = createdAt
    )
}

/**
 * 选出比当前版本新的最新一条。版本比较以 versionName 为准（Release tag 不含 versionCode），
 * 且不做 CPU 架构过滤：完整版和精简版都是全架构包。
 */
internal fun selectSelfUpdateRelease(
    releases: List<AppReleaseInfo>,
    currentVersionName: String,
    currentVersionCode: Long = 0L
): AppReleaseInfo? {
    return releases
        .filter { it.isNewerThan(currentVersionName, currentVersionCode) }
        .maxWithOrNull { left, right ->
            compareReleaseVersions(left.versionName, right.versionName)
                .takeIf { it != 0 }
                ?: left.createdAt.compareTo(right.createdAt)
        }
}
