package io.legado.app.help.update

import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfUpdateReleaseTest {

    private fun asset(name: String, url: String, size: Long = 1024L) = Asset(
        apkUrl = url,
        contentType = "application/vnd.android.package-archive",
        createdAt = "2026-12-18T01:47:59Z",
        downloadCount = 0,
        id = name.hashCode(),
        name = name,
        state = "uploaded",
        url = "https://api.github.com/repos/pure-reader/chunjinyuedu/releases/assets/1",
        size = size
    )

    private fun release(tag: String, assets: List<Asset>) = GithubRelease(
        assets = assets,
        body = "纯净阅读 $tag 更新说明",
        isPreRelease = false,
        tagName = tag
    )

    private val selfRelease = release(
        "v1.1.1",
        listOf(
            asset(
                "chunjinyuedu-full.apk",
                "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-full.apk"
            ),
            asset(
                "chunjinyuedu-compact.apk",
                "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-compact.apk"
            )
        )
    )

    @Test
    fun fullBuildPicksFullAssetAndCompactBuildPicksCompactAsset() {
        val full = selfRelease.toSelfReleaseInfo(compact = false)
        assertNotNull(full)
        assertEquals("chunjinyuedu-full.apk", full!!.name)
        assertEquals(
            "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-full.apk",
            full.downloadUrl
        )

        val compact = selfRelease.toSelfReleaseInfo(compact = true)
        assertNotNull(compact)
        assertEquals("chunjinyuedu-compact.apk", compact!!.name)
        assertEquals(
            "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-compact.apk",
            compact.downloadUrl
        )
    }

    @Test
    fun selfUpdateKeepsVersionFromTagAndRawGithubDownloadUrl() {
        val info = selfRelease.toSelfReleaseInfo(compact = false)!!
        assertEquals("1.1.1", info.versionName)
        assertEquals("纯净阅读 v1.1.1 更新说明", info.note)
        assertTrue(info.createdAt > 0L)

        val update = info.toSelfUpdateInfo()
        assertEquals("1.1.1", update.tagName)
        assertEquals("chunjinyuedu-full.apk", update.fileName)
        assertEquals(info.downloadUrl, update.downloadUrl)
        assertNull(update.backupDownloadUrl)
        assertNull(update.mirrorDownloadUrl)
        assertNull(update.alternateMirrorDownloadUrl)
        assertTrue(update.updateLog.contains("纯净阅读"))
    }

    @Test
    fun onlyNewerSelfReleasesAreOffered() {
        val releases = listOf(
            selfRelease.toSelfReleaseInfo(compact = false)!!,
            release(
                "v1.1.0",
                listOf(
                    asset(
                        "chunjinyuedu-full.apk",
                        "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.0/chunjinyuedu-full.apk"
                    )
                )
            ).toSelfReleaseInfo(compact = false)!!
        )

        assertEquals(
            "1.1.1",
            selectSelfUpdateRelease(releases, currentVersionName = "1.1.0", currentVersionCode = 30057)?.versionName
        )
        // 当前是正式版/开发版/精简版的各种版本后缀时，同版本不应再弹更新
        assertNull(selectSelfUpdateRelease(releases, "1.1.1", 30059))
        assertNull(selectSelfUpdateRelease(releases, "1.1.1debug", 30059))
        assertNull(selectSelfUpdateRelease(releases, "1.1.1.2debug", 30061))
        // 本地版本更新时（tag 之后又提交）也不应回退提示旧 Release
        assertNull(selectSelfUpdateRelease(releases, "1.1.2", 30060))
    }

    @Test
    fun realGithubApiJsonIsParsedIntoTheSelfUpdateFlow() {
        val json = """
            [
              {
                "tag_name": "v1.1.1",
                "prerelease": false,
                "draft": false,
                "body": "纯净阅读 v1.1.1 更新说明",
                "assets": [
                  {
                    "url": "https://api.github.com/repos/pure-reader/chunjinyuedu/releases/assets/1",
                    "id": 1,
                    "name": "chunjinyuedu-full.apk",
                    "content_type": "application/vnd.android.package-archive",
                    "state": "uploaded",
                    "size": 45443570,
                    "download_count": 12,
                    "created_at": "2026-12-18T01:47:59Z",
                    "browser_download_url": "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-full.apk"
                  },
                  {
                    "url": "https://api.github.com/repos/pure-reader/chunjinyuedu/releases/assets/2",
                    "id": 2,
                    "name": "chunjinyuedu-compact.apk",
                    "content_type": "application/vnd.android.package-archive",
                    "state": "uploaded",
                    "size": 21317359,
                    "download_count": 34,
                    "created_at": "2026-12-18T01:47:59Z",
                    "browser_download_url": "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-compact.apk"
                  }
                ]
              }
            ]
        """.trimIndent()

        val releases = GSON.fromJsonArray<GithubRelease>(json).getOrThrow()
        val full = releases.mapNotNull { it.toSelfReleaseInfo(compact = false) }.single()
        assertEquals("1.1.1", full.versionName)
        assertEquals("chunjinyuedu-full.apk", full.name)
        assertEquals(45443570L, full.size)
        assertEquals(
            "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-full.apk",
            full.downloadUrl
        )
        assertTrue(full.note.contains("纯净阅读"))

        val compact = releases.mapNotNull { it.toSelfReleaseInfo(compact = true) }.single()
        assertEquals("chunjinyuedu-compact.apk", compact.name)
        assertEquals(21317359L, compact.size)
        assertEquals(
            "https://github.com/pure-reader/chunjinyuedu/releases/download/v1.1.1/chunjinyuedu-compact.apk",
            compact.downloadUrl
        )
    }

    @Test
    fun releaseWithoutMatchingAssetIsSkipped() {
        val compactOnly = release(
            "v1.2.0",
            listOf(asset("chunjinyuedu-compact.apk", "https://example.com/compact.apk"))
        )
        assertNotNull(compactOnly.toSelfReleaseInfo(compact = true))
        assertNull(compactOnly.toSelfReleaseInfo(compact = false))
    }

    @Test
    fun nonUploadedOrNonApkAssetsAreIgnored() {
        val pending = release(
            "v1.2.0",
            listOf(
                asset("chunjinyuedu-full.apk", "https://example.com/a.apk").copy(state = "starter"),
                asset("notes.txt", "https://example.com/notes.txt").copy(
                    contentType = "text/plain"
                )
            )
        )
        assertNull(pending.toSelfReleaseInfo(compact = false))
        assertNull(pickSelfUpdateAsset(pending.assets, compact = false))
    }
}
