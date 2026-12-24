package io.legado.app.help.update

import androidx.annotation.Keep
import io.legado.app.BuildConfig
import io.legado.app.constant.AppConst
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.http.okHttpClient
import io.legado.app.help.http.text
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import kotlinx.coroutines.CoroutineScope

@Keep
@Suppress("unused")
object AppUpdateGitHub : AppUpdate.AppUpdateInterface {

    /**
     * 只查询本项目自己的 Release。
     * 原先指向 LegadoTeam/legado，会弹出「源阅读」的更新提示并下载上游安装包。
     */
    private val isCompactBuild: Boolean
        get() = BuildConfig.COMPACT_BUILD

    private suspend fun getLatestRelease(): List<AppReleaseInfo> {
        val res = okHttpClient.newCallResponse {
            url(SELF_REPO_RELEASES_URL)
        }
        if (!res.isSuccessful) {
            throw NoStackTraceException("获取新版本出错(${res.code})")
        }
        val body = res.body.text()
        if (body.isBlank()) {
            throw NoStackTraceException("获取新版本出错")
        }
        val releases = GSON.fromJsonArray<GithubRelease>(body).getOrElse {
            throw NoStackTraceException("获取新版本出错 " + it.localizedMessage)
        }
        return releases
            .filterNot { it.isPreRelease }
            .mapNotNull { it.toSelfReleaseInfo(isCompactBuild) }
            .sortedByDescending { it.createdAt }
    }

    override fun check(
        scope: CoroutineScope,
    ): Coroutine<AppUpdate.UpdateInfo> {
        return Coroutine.async(scope) {
            val releases = getLatestRelease()
            selectSelfUpdateRelease(
                releases = releases,
                currentVersionName = AppConst.appInfo.versionName,
                currentVersionCode = AppConst.appInfo.versionCode
            )
                ?.let { return@async it.toSelfUpdateInfo() }
            throw NoStackTraceException("已是最新版本")
        }.timeout(10000)
    }

    /**
     * 我们没有单独的测试版通道，测试版更新入口同样只检查本项目的 Release。
     */
    fun checkBeta(scope: CoroutineScope): Coroutine<AppUpdate.UpdateInfo> = check(scope)
}

/**
 * 上游 LegadoTeam 的资产解析规则，保留供历史单元测试使用，运行时不再调用。
 */
internal fun AppReleaseInfo.toUpdateInfo(isBeta: Boolean = false): AppUpdate.UpdateInfo {
    val primaryUrl = if (isBeta) downloadUrl else resolveAppUpdateDownloadUrl(name, downloadUrl)
    val mirrorUrl = if (isBeta) null else resolveAppUpdateMirrorUrl(name, primaryUrl)
    val alternateMirrorUrl = if (isBeta) {
        null
    } else {
        resolveAppUpdateAlternateMirrorUrl(name, primaryUrl, mirrorUrl)
    }
    return AppUpdate.UpdateInfo(
        tagName = versionName,
        updateLog = note,
        downloadUrl = primaryUrl,
        fileName = name,
        backupDownloadUrl = if (isBeta) null else resolveAppUpdateBackupUrl(primaryUrl, downloadUrl),
        mirrorDownloadUrl = mirrorUrl,
        alternateMirrorDownloadUrl = alternateMirrorUrl,
        size = size,
        createdAt = createdAt,
        isBeta = isBeta
    )
}
