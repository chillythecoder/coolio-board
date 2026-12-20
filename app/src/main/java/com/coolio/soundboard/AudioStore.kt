package com.coolio.soundboard

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

/** Copies picked audio into private storage and verifies it is decodable. */
object AudioStore {
    private val KNOWN_EXT = setOf("wav", "mp3", "ogg", "oga", "m4a", "aac", "flac", "opus")

    data class Imported(val file: File, val displayName: String)

    fun displayName(ctx: Context, uri: Uri): String {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) {
                    val n = c.getString(i)
                    if (!n.isNullOrBlank()) return n
                }
            }
        }
        return uri.lastPathSegment ?: "sound"
    }

    fun import(ctx: Context, uri: Uri): Imported? {
        val name = displayName(ctx, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        val safeExt = if (ext in KNOWN_EXT) ext else "bin"
        val dest = File(Storage.audioDir(ctx), "snd_${System.nanoTime()}.$safeExt")
        return try {
            val input = ctx.contentResolver.openInputStream(uri)
            if (input == null) {
                null
            } else {
                input.use { ins -> FileOutputStream(dest).use { out -> ins.copyTo(out) } }
                if (isPlayable(dest)) {
                    Imported(dest, name)
                } else {
                    dest.delete()
                    null
                }
            }
        } catch (e: Exception) {
            dest.delete()
            null
        }
    }

    fun isPlayable(f: File): Boolean {
        if (!f.exists() || f.length() == 0L) return false
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.absolutePath)
            val hasAudio = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            hasAudio || dur > 0
        } catch (e: Exception) {
            false
        } finally {
            try {
                r.release()
            } catch (e: Exception) {
            }
        }
    }
}
