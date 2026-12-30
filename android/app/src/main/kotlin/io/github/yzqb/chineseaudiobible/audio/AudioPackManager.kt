package io.github.yzqb.chineseaudiobible.audio

import android.content.Context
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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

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
    data class Extracting(val doneFiles: Int, val totalFiles: Int) : PackStatus {
        val progress: Float
            get() = if (totalFiles > 0) (doneFiles.toFloat() / totalFiles).coerceIn(0f, 1f) else 0f
    }
    data class Installed(val fileCount: Int) : PackStatus
    data class Error(val message: String, val partialBytes: Long = 0L) : PackStatus
}

class AudioPackManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val audioDir: File = File(context.filesDir, "audio").apply { mkdirs() }
    private val activeJobs = mutableMapOf<Testament, Job>()

    private val _otStatus = MutableStateFlow<PackStatus>(PackStatus.NotInstalled())
    val otStatus: StateFlow<PackStatus> = _otStatus.asStateFlow()

    private val _ntStatus = MutableStateFlow<PackStatus>(PackStatus.NotInstalled())
    val ntStatus: StateFlow<PackStatus> = _ntStatus.asStateFlow()

    init {
        refreshInstalledCounts()
    }

    fun getChapterAudioFile(bookId: Int, chapter: Int): File? {
        val file = File(audioDir, AudioFileMapper.formatAudioFileName(bookId, chapter))
        return if (file.exists() && file.length() > 1024L) file else null
    }

    fun hasBookAudio(bookId: Int): Boolean {
        return getChapterAudioFile(bookId, 1) != null
    }

    fun refreshInstalledCounts() {
        val files = audioDir.listFiles() ?: emptyArray()
        var otCount = 0
        var ntCount = 0
        for (f in files) {
            if (!f.isFile || f.length() <= 1024L) continue
            val bid = AudioFileMapper.parseBookIdFromCanonical(f.name) ?: continue
            if (bid in AudioPackConfig.OT.bookIdRange) otCount++
            else if (bid in AudioPackConfig.NT.bookIdRange) ntCount++
        }
        updateIdleState(Testament.OT, otCount)
        updateIdleState(Testament.NT, ntCount)
    }

    private fun updateIdleState(testament: Testament, installedCount: Int) {
        val flow = flowFor(testament)
        if (activeJobs[testament]?.isActive == true) return
        val spec = AudioPackConfig.specFor(testament)
        if (installedCount >= spec.fileCount) {
            flow.value = PackStatus.Installed(installedCount)
        } else {
            val partFile = partFileFor(spec)
            val partial = if (partFile.exists()) partFile.length() else 0L
            flow.value = if (installedCount > 0) {
                PackStatus.Installed(installedCount)
            } else {
                PackStatus.NotInstalled(partial)
            }
        }
    }

    fun startDownload(testament: Testament, source: AudioDownloadSource) {
        if (activeJobs[testament]?.isActive == true) return
        val spec = AudioPackConfig.specFor(testament)
        val flow = flowFor(testament)

        activeJobs[testament] = scope.launch {
            val partFile = partFileFor(spec)
            try {
                val existingBytes = if (partFile.exists()) partFile.length() else 0L
                val neededBytes = (spec.sizeBytes - existingBytes).coerceAtLeast(0L) + spec.sizeBytes + 120L * 1024 * 1024
                if (availableInternalBytes() < neededBytes) {
                    val needGb = "%.2f GB".format(neededBytes / (1024.0 * 1024.0 * 1024.0))
                    flow.value = PackStatus.Error("手机剩余存储空间不足（需预留约 $needGb）", existingBytes)
                    return@launch
                }

                var downloaded = existingBytes
                if (downloaded > spec.sizeBytes) {
                    partFile.delete()
                    downloaded = 0L
                }

                if (downloaded < spec.sizeBytes) {
                    val urls = AudioPackConfig.candidateUrls(spec, source)
                    var lastError: String? = null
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
                            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                                if (!resp.isSuccessful && resp.code != 206) {
                                    lastError = "下载失败 (HTTP ${resp.code})"
                                    return@use
                                }
                                val append = resp.code == 206 && downloaded > 0L
                                if (!append) {
                                    downloaded = 0L
                                }
                                val body = resp.body ?: run {
                                    lastError = "服务器返回空内容"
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
                                    val buf = ByteArray(64 * 1024)
                                    val input = body.byteStream()
                                    var lastReportTime = System.currentTimeMillis()
                                    var bytesSinceReport = 0L
                                    var speedBps = 0L

                                    flow.value = PackStatus.Downloading(downloaded, totalBytes, 0L)
                                    while (isActive) {
                                        val read = input.read(buf)
                                        if (read == -1) break
                                        fos.write(buf, 0, read)
                                        downloaded += read
                                        bytesSinceReport += read

                                        val now = System.currentTimeMillis()
                                        val dt = now - lastReportTime
                                        if (dt >= 400L) {
                                            speedBps = (bytesSinceReport * 1000L) / dt
                                            flow.value = PackStatus.Downloading(downloaded, totalBytes, speedBps)
                                            lastReportTime = now
                                            bytesSinceReport = 0L
                                        }
                                    }
                                    fos.flush()
                                }
                                success = true
                            }
                            if (success) break
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            lastError = e.localizedMessage ?: "网络连接失败"
                        }
                    }

                    if (!success) {
                        val partial = if (partFile.exists()) partFile.length() else 0L
                        flow.value = PackStatus.Error(lastError ?: "下载失败，请切换下载源重试", partial)
                        return@launch
                    }
                }

                if (!isActive) return@launch

                flow.value = PackStatus.Verifying
                val actualSha = computeSha256(partFile)
                if (!actualSha.equals(spec.sha256, ignoreCase = true)) {
                    partFile.delete()
                    flow.value = PackStatus.Error("文件完整性校验失败，请重新下载", 0L)
                    return@launch
                }

                flow.value = PackStatus.Extracting(0, spec.fileCount)
                extractZipFile(partFile, spec.fileCount) { done ->
                    flow.value = PackStatus.Extracting(done, spec.fileCount)
                }
                partFile.delete()
                refreshInstalledCounts()
            } catch (ce: CancellationException) {
                val partial = if (partFile.exists()) partFile.length() else 0L
                flow.value = PackStatus.NotInstalled(partial)
                throw ce
            } catch (e: Exception) {
                val partial = if (partFile.exists()) partFile.length() else 0L
                flow.value = PackStatus.Error(e.localizedMessage ?: "网络异常，可点击继续断点下载", partial)
            }
        }
    }

    fun pauseDownload(testament: Testament) {
        activeJobs[testament]?.cancel()
        activeJobs.remove(testament)
    }

    fun deletePack(testament: Testament) {
        pauseDownload(testament)
        val spec = AudioPackConfig.specFor(testament)
        scope.launch {
            partFileFor(spec).delete()
            audioDir.listFiles()?.forEach { f ->
                val bid = AudioFileMapper.parseBookIdFromCanonical(f.name)
                if (bid != null && bid in spec.bookIdRange) {
                    f.delete()
                }
            }
            refreshInstalledCounts()
        }
    }

    private fun extractZipFile(zipFile: File, expectedCount: Int, onProgress: (Int) -> Unit) {
        var done = 0
        val buf = ByteArray(64 * 1024)
        ZipInputStream(BufferedInputStream(zipFile.inputStream(), 64 * 1024)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!entry.isDirectory) {
                    val canonical = AudioFileMapper.resolveToCanonicalFileName(entry.name)
                    if (canonical != null) {
                        val dest = File(audioDir, canonical)
                        val tmp = File(audioDir, "$canonical.tmp")
                        FileOutputStream(tmp).use { fos ->
                            while (true) {
                                val n = zis.read(buf)
                                if (n <= 0) break
                                fos.write(buf, 0, n)
                            }
                        }
                        if (dest.exists()) dest.delete()
                        tmp.renameTo(dest)
                        done++
                        if (done % 15 == 0 || done == expectedCount) {
                            onProgress(done)
                        }
                    }
                }
                zis.closeEntry()
            }
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(128 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun availableInternalBytes(): Long {
        val stat = StatFs(context.filesDir.absolutePath)
        return stat.availableBytes
    }

    private fun partFileFor(spec: AudioPackSpec): File = File(context.cacheDir, "${spec.fileName}.part")

    private fun flowFor(testament: Testament): MutableStateFlow<PackStatus> = when (testament) {
        Testament.OT -> _otStatus
        Testament.NT -> _ntStatus
    }
}
