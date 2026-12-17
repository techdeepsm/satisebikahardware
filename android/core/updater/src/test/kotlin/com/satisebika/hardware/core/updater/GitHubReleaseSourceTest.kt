package com.satisebika.hardware.core.updater

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class GitHubReleaseSourceTest {
    private val server = MockWebServer()
    private lateinit var source: GitHubReleaseSource

    @Before
    fun setUp() {
        server.start()
        source = GitHubReleaseSource(OkHttpClient(), server.url("/").toString())
    }

    @After
    fun tearDown() = server.shutdown()

    private fun release(tag: String = "v1.2.6", url: String = DOWNLOAD + "v1.2.6/admin-app-release.apk", extra: String = "") = """
        {"tag_name":"$tag","body":"Notes","draft":false,"prerelease":false$extra,
         "assets":[
           {"name":"app-release.apk","browser_download_url":"${DOWNLOAD}v1.2.6/app-release.apk","size":100},
           {"name":"admin-app-release.apk","browser_download_url":"$url","size":200}
         ]}
    """.trimIndent()

    @Test
    fun `the latest release gives this app's file`() = runTest {
        server.enqueue(MockResponse().setBody(release()))

        val info = source.latest("admin-app-release.apk")!!

        assertEquals("/repos/techdeepsm/satisebikahardware/releases/latest", server.takeRequest().path)
        assertEquals("1.2.6", info.version)
        assertEquals(200L, info.sizeBytes)
        assertEquals(DOWNLOAD + "v1.2.6/admin-app-release.apk", info.downloadUrl)
    }

    @Test
    fun `missing files, odd addresses and errors give nothing`() = runTest {
        server.enqueue(MockResponse().setBody(release()))
        assertNull(source.latest("other.apk"))
        server.enqueue(MockResponse().setBody(release(url = "https://example.com/admin-app-release.apk")))
        assertNull(source.latest("admin-app-release.apk"))
        server.enqueue(MockResponse().setBody(release(tag = "nightly")))
        assertNull(source.latest("admin-app-release.apk"))
        server.enqueue(MockResponse().setResponseCode(404))
        assertNull(source.latest("admin-app-release.apk"))
        server.enqueue(MockResponse().setBody("not json"))
        assertNull(source.latest("admin-app-release.apk"))
    }

    private companion object {
        const val DOWNLOAD = UpdateRules.DOWNLOAD_PREFIX
    }
}
