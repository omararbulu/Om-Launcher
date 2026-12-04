package com.omararbulu.omlauncher

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Un apunte de la Bandeja: texto escrito o nota de voz. */
data class InboxItem(
    val id: Long,
    val text: String,
    val audio: String?,
    val durationMs: Long,
    val createdAt: Long,
) {
    val isAudio: Boolean get() = audio != null
}

/** Apuntes guardados en el teléfono. Los audios viven en files/inbox. */
class InboxStore(context: Context) {
    private val sp = context.getSharedPreferences("om_inbox", Context.MODE_PRIVATE)
    val dir: File = File(context.filesDir, "inbox").apply { mkdirs() }
    val items = mutableStateListOf<InboxItem>().apply { addAll(load()) }

    fun audioFile(item: InboxItem): File? = item.audio?.let { File(dir, it) }

    fun addText(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val now = System.currentTimeMillis()
        items.add(0, InboxItem(now, t, null, 0L, now))
        save()
    }

    fun addAudio(file: File, durationMs: Long) {
        val now = System.currentTimeMillis()
        items.add(0, InboxItem(now, "", file.name, durationMs, now))
        save()
    }

    fun updateText(id: Long, text: String) {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0 || text.isBlank()) return
        items[i] = items[i].copy(text = text.trim())
        save()
    }

    fun remove(id: Long) {
        val item = items.firstOrNull { it.id == id } ?: return
        audioFile(item)?.delete()
        items.remove(item)
        save()
    }

    private fun load(): List<InboxItem> = runCatching {
        val arr = JSONArray(sp.getString("items", "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            InboxItem(
                id = o.getLong("id"),
                text = o.optString("text", ""),
                audio = if (o.has("audio")) o.getString("audio") else null,
                durationMs = o.optLong("duration", 0L),
                createdAt = o.optLong("created", o.getLong("id")),
            )
        }
    }.getOrDefault(emptyList())

    private fun save() {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    item.audio?.let { put("audio", it) }
                    put("duration", item.durationMs)
                    put("created", item.createdAt)
                },
            )
        }
        sp.edit().putString("items", arr.toString()).apply()
    }
}

/** Graba notas de voz mientras se mantiene presionado el botón +. */
class VoiceRecorder(private val context: Context) {
    var recording by mutableStateOf(false); private set
    var cancelling by mutableStateOf(false)
    var startedAt by mutableLongStateOf(0L); private set

    private var recorder: MediaRecorder? = null
    private var file: File? = null

    fun start(dir: File): Boolean {
        if (recording) return true
        val f = File(dir, "nota-${System.currentTimeMillis()}.m4a")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = f
            startedAt = SystemClock.elapsedRealtime()
            cancelling = false
            recording = true
            true
        } catch (e: Exception) {
            r.release()
            f.delete()
            false
        }
    }

    /** Nivel de 0 a 1 para dibujar las barras. */
    fun level(): Float {
        val amp = recorder?.let { runCatching { it.maxAmplitude }.getOrDefault(0) } ?: 0
        return (amp / 20_000f).coerceIn(0.06f, 1f)
    }

    /** Termina la grabación. Devuelve el archivo y la duración, o null si se descartó o fue muy corta. */
    fun stop(discard: Boolean): Pair<File, Long>? {
        val r = recorder ?: return null
        val f = file
        val duration = SystemClock.elapsedRealtime() - startedAt
        recorder = null
        file = null
        recording = false
        cancelling = false
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        if (discard || !ok || f == null || duration < 800L) {
            f?.delete()
            return null
        }
        return f to duration
    }
}

/** Reproduce una nota de voz a la vez. */
class InboxPlayer {
    var playingId by mutableStateOf<Long?>(null); private set
    private var player: MediaPlayer? = null

    fun toggle(item: InboxItem, file: File?) {
        if (playingId == item.id) {
            stop()
            return
        }
        stop()
        if (file == null || !file.exists()) return
        val p = MediaPlayer()
        try {
            p.setDataSource(file.absolutePath)
            p.setOnCompletionListener { stop() }
            p.prepare()
            p.start()
            player = p
            playingId = item.id
        } catch (e: Exception) {
            p.release()
        }
    }

    fun stop() {
        player?.let {
            runCatching { it.stop() }
            it.release()
        }
        player = null
        playingId = null
    }
}
