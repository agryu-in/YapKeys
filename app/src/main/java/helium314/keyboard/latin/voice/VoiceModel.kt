// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.voice

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

/** The speech model on disk: a folder of sherpa-onnx transducer files (tokens.txt, encoder, decoder, joiner), such as Parakeet. */
object VoiceModel {
    private const val TAG = "VoiceModel"
    private const val THREADS = 4

    /** Progress or result of the last import, null if there was none. */
    val importStatus = MutableStateFlow<String?>(null)
    private val scope = CoroutineScope(Dispatchers.IO)
    @Volatile private var importing = false

    // not backed up: Android drops the whole backup of an app that is over 25 MB
    fun dir(context: Context) = File(context.noBackupFilesDir, "voice-model")

    fun isInstalled(context: Context) = File(dir(context), "tokens.txt").exists()

    fun load(dir: File): OfflineRecognizer {
        val files = dir.listFiles().orEmpty()
        fun onnx(part: String) = files.firstOrNull { it.name.startsWith(part) && it.name.endsWith(".onnx") }?.path
            ?: throw IOException("no $part*.onnx")
        val model = OfflineModelConfig().apply {
            transducer = OfflineTransducerModelConfig(encoder = onnx("encoder"), decoder = onnx("decoder"), joiner = onnx("joiner"))
            tokens = File(dir, "tokens.txt").path
            modelType = "nemo_transducer"
            numThreads = THREADS
        }
        return OfflineRecognizer(config = OfflineRecognizerConfig().apply { modelConfig = model })
    }

    /** Copies the model out of the [tree] the user picked. The old model stays until the new one has been loaded successfully. */
    @Synchronized fun import(context: Context, tree: Uri) {
        if (importing) return
        importing = true
        scope.launch {
            val new = File(context.noBackupFilesDir, "voice-model.new")
            importStatus.value = try {
                new.deleteRecursively()
                if (!new.mkdirs()) throw IOException("cannot create $new")
                copy(context, tree, new)
                importStatus.value = context.getString(R.string.voice_model_checking)
                load(new).release()
                val dir = dir(context)
                dir.deleteRecursively()
                if (!new.renameTo(dir)) throw IOException("cannot rename $new")
                context.getString(R.string.voice_model_ready)
            } catch (e: Exception) {
                Log.e(TAG, "import failed", e)
                context.getString(R.string.voice_model_failed, e.message)
            } finally {
                new.deleteRecursively()
                importing = false
            }
        }
    }

    private class Source(val uri: Uri, val name: String, val size: Long)

    private fun copy(context: Context, tree: Uri, target: File) {
        val sources = list(context, tree)
        val missing = listOf("tokens.txt", "encoder", "decoder", "joiner").filter { part -> sources.none { it.name.startsWith(part) } }
        if (missing.isNotEmpty()) throw IOException(context.getString(R.string.voice_model_missing, missing.joinToString()))
        val total = sources.sumOf { it.size }
        if (total > target.usableSpace) throw IOException(context.getString(R.string.voice_model_no_space, total / 1_000_000))
        var done = 0L
        val buffer = ByteArray(1 shl 20)
        for (source in sources) {
            val input = context.contentResolver.openInputStream(source.uri) ?: throw IOException("cannot read ${source.name}")
            input.use { File(target, source.name).outputStream().use { output ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    done += n
                    importStatus.value = context.getString(R.string.voice_model_copying, done / 1_000_000, total / 1_000_000)
                }
            } }
        }
    }

    /** The model's own files in the folder. Sub-folders such as test_wavs are left out. */
    private fun list(context: Context, tree: Uri): List<Source> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE)
        val sources = mutableListOf<Source>()
        context.contentResolver.query(children, columns, null, null, null)?.use {
            while (it.moveToNext()) {
                val name = it.getString(1) ?: continue
                // the name comes from another app, so it must not lead out of the target folder
                if (name.contains('/') || !(name == "tokens.txt" || name == "ort.config" || Regex("(encoder|decoder|joiner).*").matches(name))) continue
                sources += Source(DocumentsContract.buildDocumentUriUsingTree(tree, it.getString(0)), name, it.getLong(2))
            }
        }
        return sources
    }
}
