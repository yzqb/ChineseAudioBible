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
    const val GITHUB_RELEASE_BASE = "$REPO_URL/releases/download/audio-v2"
    const val GITHUB_RAW_AUDIO_BASE = "https://raw.githubusercontent.com/yzqb/ChineseAudioBible/main/audio"
    private val GH_PROXY_PREFIXES = listOf(
        "https://gh-proxy.com/",
        "https://ghproxy.net/"
    )

    val OT = AudioPackSpec(
        testament = Testament.OT,
        fileName = "audio-ot-opus.zip",
        fileCount = 929,
        sizeBytes = 441_504_194L,
        sha256 = "a817dfa4b522fe72a4ad2023e52ac193ff8fcd2b5fab1c25fbf909902e9a7609",
        bookIdRange = 1..39
    )

    val NT = AudioPackSpec(
        testament = Testament.NT,
        fileName = "audio-nt-opus.zip",
        fileCount = 260,
        sizeBytes = 136_748_089L,
        sha256 = "5cb8df41f3c893baba05dec02189ec52866da0bbd4901aa0660fd8eaa204909b",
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

    fun candidateChapterUrls(canonicalFileName: String, source: AudioDownloadSource): List<String> {
        val bookId = AudioFileMapper.parseBookIdFromCanonical(canonicalFileName) ?: 1
        val testamentDir = if (bookId <= 39) "ot" else "nt"
        val bookDir = "%02d".format(bookId)
        val rawUrl = "$GITHUB_RAW_AUDIO_BASE/$testamentDir/$bookDir/$canonicalFileName"
        return when (source) {
            AudioDownloadSource.GITHUB -> listOf(rawUrl)
            AudioDownloadSource.GH_PROXY -> GH_PROXY_PREFIXES.map { "$it$rawUrl" }
        }
    }
}
