package io.github.yzqb.chineseaudiobible.audio

import io.github.yzqb.chineseaudiobible.data.model.AudioDownloadSource
import io.github.yzqb.chineseaudiobible.data.model.Testament

data class AudioPackSpec(
    val testament: Testament,
    val fileName: String,
    val fileCount: Int,
    val sizeBytes: Long,
    val sha256: String,
    val bookIdRange: IntRange
) {
    val sizeMb: Double get() = sizeBytes / (1024.0 * 1024.0)
}

object AudioPackConfig {
    const val REPO_URL = "https://github.com/yzqb/ChineseAudioBible"
    const val GITHUB_RELEASE_BASE = "$REPO_URL/releases/download/audio-v1"
    private val GH_PROXY_PREFIXES = listOf(
        "https://gh-proxy.com/",
        "https://ghproxy.net/"
    )

    val OT = AudioPackSpec(
        testament = Testament.OT,
        fileName = "audio-ot.zip",
        fileCount = 929,
        sizeBytes = 921_719_000L,
        sha256 = "78603dc1c0b17b888e640acf2fd670ff8314839348bbe7fc3fed2aaf8253f16b",
        bookIdRange = 1..39
    )

    val NT = AudioPackSpec(
        testament = Testament.NT,
        fileName = "audio-nt.zip",
        fileCount = 260,
        sizeBytes = 284_605_911L,
        sha256 = "ec13ea567da1dcfc139ed1552fc90b5a67965103094e4ec1feb578674fae785e",
        bookIdRange = 40..66
    )

    fun specFor(testament: Testament): AudioPackSpec = when (testament) {
        Testament.OT -> OT
        Testament.NT -> NT
    }

    fun testamentForBook(bookId: Int): Testament = if (bookId <= 39) Testament.OT else Testament.NT

    fun candidateUrls(spec: AudioPackSpec, source: AudioDownloadSource): List<String> {
        val rawUrl = "$GITHUB_RELEASE_BASE/${spec.fileName}"
        return when (source) {
            AudioDownloadSource.GITHUB -> listOf(rawUrl)
            AudioDownloadSource.GH_PROXY -> GH_PROXY_PREFIXES.map { "$it$rawUrl" }
        }
    }
}
