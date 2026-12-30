package io.github.yzqb.chineseaudiobible.audio

import android.content.Context
import android.net.Uri
import android.os.StatFs
import io.github.yzqb.chineseaudiobible.data.model.AudioDownloadSource
import io.github.yzqb.chineseaudiobible.data.model.Testament
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface PackStatus {
    data class NotInstalled(val partialBytes: Long = 0L) : PackStatus
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long
    ) : PackStatus {
        val progress: Float
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }
    data object Verifying : PackStatus
    data class Installed(val fileCount: Int) : PackStatus
    data class Error(
        val messageSc: String,
        val messageTc: String,
        val partialBytes: Long = 0L
    ) : PackStatus {
        fun message(isTraditional: Boolean): String = if (isTraditional) messageTc else messageSc
    }
}

class AudioPackManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val audioDir: File = File(context.filesDir, "audio").apply { mkdirs() }
    private val activeJobs = ConcurrentHashMap<Testament, Job>()
    private val activeCalls = ConcurrentHashMap<Testament, Call>()
    private val zipEntries = ConcurrentHashMap<String, ZipAudioEntry>()

    private val _otStatus = MutableStateFlow<PackStatus>(PackStatus.NotInstalled())
    val otStatus: StateFlow<PackStatus> = _otStatus.asStateFlow()

    private val _ntStatus = MutableStateFlow<PackStatus>(PackStatus.NotInstalled())
    val ntStatus: StateFlow<PackStatus> = _ntStatus.asStateFlow()

    init {
        rebuildIndexAndRefresh()
    }

    /**
     * Returns a playable Uri for Media3:
     * - `zipaudio://pack/<XX_YYY.mp3>` when served directly from zero-extraction ZIP_STORED pack
     * - `file://...` when present as a legacy extracted MP3 file
     */
    fun getChapterAudioUri(bookId: Int, chapter: Int): Uri? {
        val name = AudioFileMapper.formatAudioFileName(bookId, chapter)
        if (zipEntries.containsKey(name)) {
            return Uri.parse("zipaudio://pack/$name")
        }
        val loose = File(audioDir, name)
        if (loose.exists() && loose.length() > 1024L) {
            return Uri.fromFile(loose)
        }
        return null
    }

    fun resolveZipEntry(canonicalName: String): ZipAudioEntry? = zipEntries[canonicalName]

    fun hasChapterAudio(bookId: Int, chapter: Int): Boolean = getChapterAudioUri(bookId, chapter) != null

    fun hasBookAudio(bookId: Int): Boolean = hasChapterAudio(bookId, 1)

    fun rebuildIndexAndRefresh() {
        zipEntries.clear()
        for (spec in listOf(AudioPackConfig.OT, AudioPackConfig.NT)) {
            val zf = zipFileFor(spec)
            if (zf.exists() && zf.length() > 1024L) {
                zipEntries.putAll(ZipAudioIndex.indexStoredZip(zf))
            }
        }
        refreshInstalledCounts()
    }

    private fun refreshInstalledCounts() {
        val otCount = countAvailableChapters(AudioPackConfig.OT)
        val ntCount = countAvailableChapters(AudioPackConfig.NT)
        updateIdleState(Testament.OT, otCount)
        updateIdleState(Testament.NT, ntCount)
    }

    private fun countAvailableChapters(spec: AudioPackSpec): Int {
        var zipCount = 0
        for (key in zipEntries.keys) {
            val bid = AudioFileMapper.parseBookIdFromCanonical(key) ?: continue
            if (bid in spec.bookIdRange) zipCount++
        }
        if (zipCount >= spec.fileCount) return zipCount

        var looseCount = 0
        val files = audioDir.listFiles() ?: emptyArray()
        for (f in files) {
            if (!f.isFile || !f.name.endsWith(".mp3", ignoreCase = true) || f.length() <= 1024L) continue
            val bid = AudioFileMapper.parseBookIdFromCanonical(f.name) ?: continue
            if (bid in spec.bookIdRange) looseCount++
        }
        return maxOf(zipCount, looseCount)
    }

    private fun updateIdleState(testament: Testament, installedCount: Int) {
        if (activeJobs[testament]?.isActive == true) return
        val flow = flowFor(testament)
        val spec = AudioPackConfig.specFor(testament)
        if (installedCount > 0) {
            flow.value = PackStatus.Installed(installedCount)
        } else {
            val partFile = partFileFor(spec)
            val partial = if (partFile.exists()) partFile.length() else 0L
            flow.value = PackStatus.NotInstalled(partial)
        }
    }

    fun startDownload(testament: Testament, source: AudioDownloadSource) {
        if (activeJobs[testament]?.isActive == true) return
        val spec = AudioPackConfig.specFor(testament)
        val flow = flowFor(testament)

        val job = scope.launch {
            val partFile = partFileFor(spec)
            try {
                // Zero-extraction only needs 1x pack size + 80 MB headroom
                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                val neededBytes = (spec.sizeBytes - existingBytes).coerceAtLeast(0L) + 80L * 1024 * 1024
                if (availableInternalBytes() < neededBytes) {
                    val needGb = "%.2f GB".format(neededBytes / (1024.0 * 1024.0 * 1024.0))
                    flow.value = PackStatus.Error(
                        messageSc = "手机剩余存储空间不足（需预留约 $needGb）",
                        messageTc = "手機剩餘儲存空間不足（需預留約 $needGb）",
                        partialBytes = existingBytes
                    )
                    return@launch
                }

                var downloaded = existingBytes
                if (downloaded > spec.sizeBytes) {
                    partFile.delete()
                    downloaded = 0L
                }

                var streamingDigest: MessageDigest? = null

                if (downloaded < spec.sizeBytes) {
                    val urls = AudioPackConfig.candidateUrls(spec, source)
                    var lastErrorSc: String? = null
                    var lastErrorTc: String? = null
                    var success = false

                    for (url in urls) {
                        if (!isActive) return@launch
                        try {
                            val reqBuilder = Request.Builder()
                                .url(url)
                                .header("User-Agent", "ChineseAudioBible-Android/1.0")
                            if (downloaded > 0L) {
                                reqBuilder.header("Range", "bytes=$downloaded-")
                            }
                            val call = httpClient.newCall(reqBuilder.build())
                            activeCalls[testament] = call

                            call.execute().use { resp ->
                                if (!resp.isSuccessful && resp.code != 206) {
                                    lastErrorSc = "下载失败 (HTTP ${resp.code})"
                                    lastErrorTc = "下載失敗 (HTTP ${resp.code})"
                                    return@use
                                }
                                val append = resp.code == 206 && downloaded > 0L
                                if (!append) {
                                    downloaded = 0L
                                    streamingDigest = MessageDigest.getInstance("SHA-256")
                                } else {
                                    streamingDigest = null
                                }
                                val body = resp.body ?: run {
                                    lastErrorSc = "服务器返回空内容"
                                    lastErrorTc = "伺服器傳回空內容"
                                    return@use
                                }
                                val totalBytes = if (append) {
                                    val cl = body.contentLength()
                                    if (cl > 0) downloaded + cl else spec.sizeBytes
                                } else {
                                    val cl = body.contentLength()
                                    if (cl > 0) cl else spec.sizeBytes
                                }

                                FileOutputStream(partFile, append).use { fos ->
                                    val buf = ByteArray(128 * 1024)
                                    val input = body.byteStream()
                                    var lastReportTime = System.currentTimeMillis()
                                    var bytesSinceReport = 0L
                                    var speedBps = 0L

                                    flow.value = PackStatus.Downloading(downloaded, totalBytes, 0L)
                                    while (isActive) {
                                        val read = input.read(buf)
                                        if (read == -1) break
                                        fos.write(buf, 0, read)
                                        streamingDigest?.update(buf, 0, read)
                                        downloaded += read
                                        bytesSinceReport += read

                                        val now = System.currentTimeMillis()
                                        val dt = now - lastReportTime
                                        if (dt >= 350L) {
                                            speedBps = (bytesSinceReport * 1000L) / dt
                                            flow.value = PackStatus.Downloading(downloaded, totalBytes, speedBps)
                                            lastReportTime = now
                                            bytesSinceReport = 0L
                                        }
                                    }
                                    fos.flush()
                                }
                                if (isActive) {
                                    success = true
                                }
                            }
                            activeCalls.remove(testament)
                            if (success) break
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            activeCalls.remove(testament)
                            if (!isActive) throw CancellationException("Download paused")
                            lastErrorSc = e.localizedMessage ?: "网络连接中断"
                            lastErrorTc = e.localizedMessage ?: "網路連線中斷"
                        }
                    }

                    if (!isActive) return@launch
                    if (!success) {
                        val partial = if (partFile.exists()) partFile.length() else 0L
                        flow.value = PackStatus.Error(
                            messageSc = lastErrorSc ?: "下载失败，可切换下载源后继续",
                            messageTc = lastErrorTc ?: "下載失敗，可切換下載來源後繼續",
                            partialBytes = partial
                        )
                        return@launch
                    }
                }

                if (!isActive) return@launch

                // Verify SHA-256 (instant if computed while streaming, otherwise fast 256 KB buffered pass)
                flow.value = PackStatus.Verifying
                val actualSha = streamingDigest?.digest()?.toHexString() ?: computeSha256(partFile)
                if (!actualSha.equals(spec.sha256, ignoreCase = true)) {
                    partFile.delete()
                    flow.value = PackStatus.Error(
                        messageSc = "文件完整性校验失败，请重新下载",
                        messageTc = "檔案完整性校驗失敗，請重新下載",
                        partialBytes = 0L
                    )
                    return@launch
                }

                // Zero-extraction: move directly into filesDir/audio/audio-xx.zip and index in ~10ms!
                val destZip = zipFileFor(spec)
                if (destZip.exists()) destZip.delete()
                if (!partFile.renameTo(destZip)) {
                    partFile.copyTo(destZip, overwrite = true)
                    partFile.delete()
                }
                val indexed = ZipAudioIndex.indexStoredZip(destZip)
                zipEntries.putAll(indexed)

                // Clean up any legacy loose MP3s for this testament so disk isn't doubled
                deleteLegacyLooseMp3s(spec)

                activeJobs.remove(testament)
                activeCalls.remove(testament)
                flow.value = PackStatus.Installed(maxOf(indexed.size, spec.fileCount))
            } catch (ce: CancellationException) {
                val partial = if (partFile.exists()) partFile.length() else 0L
                flow.value = PackStatus.NotInstalled(partial)
                throw ce
            } catch (e: Exception) {
                val partial = if (partFile.exists()) partFile.length() else 0L
                flow.value = PackStatus.Error(
                    messageSc = e.localizedMessage ?: "网络异常，点击继续下载",
                    messageTc = e.localizedMessage ?: "網路異常，點擊繼續下載",
                    partialBytes = partial
                )
            } finally {
                activeCalls.remove(testament)
                activeJobs.remove(testament)
            }
        }
        activeJobs[testament] = job
    }

    fun pauseDownload(testament: Testament) {
        // Immediately abort blocking OkHttp socket AND cancel coroutine AND update UI state synchronously
        activeCalls.remove(testament)?.cancel()
        activeJobs.remove(testament)?.cancel()
        val spec = AudioPackConfig.specFor(testament)
        val partFile = partFileFor(spec)
        val partial = if (partFile.exists()) partFile.length() else 0L
        flowFor(testament).value = PackStatus.NotInstalled(partial)
    }

    fun switchSourceIfDownloading(newSource: AudioDownloadSource) {
        val running = Testament.entries.filter { activeJobs[it]?.isActive == true }
        for (testament in running) {
            val oldJob = activeJobs.remove(testament)
            activeCalls.remove(testament)?.cancel()
            oldJob?.cancel()
            scope.launch {
                oldJob?.join()
                startDownload(testament, newSource)
            }
        }
    }

    fun deletePack(testament: Testament) {
        pauseDownload(testament)
        val spec = AudioPackConfig.specFor(testament)
        scope.launch {
            partFileFor(spec).delete()
            zipFileFor(spec).delete()
            deleteLegacyLooseMp3s(spec)
            rebuildIndexAndRefresh()
        }
    }

    private fun deleteLegacyLooseMp3s(spec: AudioPackSpec) {
        audioDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name.endsWith(".mp3", ignoreCase = true)) {
                val bid = AudioFileMapper.parseBookIdFromCanonical(f.name)
                if (bid != null && bid in spec.bookIdRange) {
                    f.delete()
                }
            }
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(256 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().toHexString()
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    private fun availableInternalBytes(): Long {
        val stat = StatFs(context.filesDir.absolutePath)
        return stat.availableBytes
    }

    private fun partFileFor(spec: AudioPackSpec): File = File(audioDir, "${spec.fileName}.part")

    private fun zipFileFor(spec: AudioPackSpec): File = File(audioDir, spec.fileName)

    private fun flowFor(testament: Testament): MutableStateFlow<PackStatus> = when (testament) {
        Testament.OT -> _otStatus
        Testament.NT -> _ntStatus
    }
}
