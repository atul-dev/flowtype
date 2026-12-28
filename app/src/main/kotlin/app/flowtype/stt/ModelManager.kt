package app.flowtype.stt

import android.content.Context
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

data class VoskModelInfo(val id: String, val label: String, val sizeMb: Int) {
    val url get() = "https://alphacephei.com/vosk/models/$id.zip"
}

/** Downloads the offline models, only when the user asks. No audio is involved. */
class ModelManager(context: Context) {
    private val root = File(context.filesDir, "vosk")

    fun dir(id: String) = File(root, id)

    fun isInstalled(id: String) = id.isNotEmpty() && dir(id).isDirectory

    fun delete(id: String) {
        dir(id).deleteRecursively()
    }

    /** Blocking. Call from a background thread. */
    fun download(info: VoskModelInfo, onProgress: (Int) -> Unit) {
        val staging = File(root, "${info.id}.partial")
        staging.deleteRecursively()
        check(staging.mkdirs()) { "Cannot create the model folder" }
        val connection = URL(info.url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        try {
            check(connection.responseCode == 200) { "Download failed: HTTP ${connection.responseCode}" }
            val total = connection.contentLengthLong
            unzip(Counting(connection.inputStream, total, onProgress), staging)
            // The archive holds one folder named after the model.
            val unpacked = File(staging, info.id)
            check(File(unpacked, "am").isDirectory || File(unpacked, "final.mdl").isFile) {
                "The download is not a speech model"
            }
            dir(info.id).deleteRecursively()
            check(unpacked.renameTo(dir(info.id))) { "Could not save the model" }
        } finally {
            connection.disconnect()
            staging.deleteRecursively()
        }
    }

    private fun unzip(input: InputStream, target: File) {
        val base = target.canonicalPath + File.separator
        var written = 0L
        ZipInputStream(input).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                val file = File(target, entry.name)
                check(file.canonicalPath.startsWith(base)) { "Unsafe path in archive" }
                if (entry.isDirectory) {
                    file.mkdirs()
                } else {
                    file.parentFile?.mkdirs()
                    file.outputStream().use { written += zip.copyTo(it) }
                    check(written <= MAX_BYTES) { "Archive is too large" }
                }
            }
        }
    }

    private class Counting(
        private val source: InputStream,
        private val total: Long,
        private val onProgress: (Int) -> Unit,
    ) : InputStream() {
        private var read = 0L
        private var last = -1

        override fun read(): Int = source.read().also { if (it >= 0) count(1) }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            source.read(b, off, len).also { if (it > 0) count(it) }

        override fun close() = source.close()

        private fun count(n: Int) {
            read += n
            val percent = if (total > 0) (read * 100 / total).toInt() else 0
            if (percent != last) {
                last = percent
                onProgress(percent)
            }
        }
    }

    companion object {
        private const val MAX_BYTES = 500L * 1024 * 1024

        val MODELS = listOf(
            VoskModelInfo("vosk-model-small-en-us-0.15", "English (US)", 40),
            VoskModelInfo("vosk-model-small-en-in-0.4", "English (India)", 36),
            VoskModelInfo("vosk-model-small-hi-0.22", "Hindi", 42),
        )
    }
}
