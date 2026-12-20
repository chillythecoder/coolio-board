package com.coolio.soundboard

import android.content.Context
import java.io.File

object Storage {
    fun audioDir(ctx: Context): File = File(ctx.filesDir, "audio").apply { mkdirs() }
    fun imagesDir(ctx: Context): File = File(ctx.filesDir, "images").apply { mkdirs() }

    fun sizeOf(dir: File): Long = dir.listFiles()?.sumOf { if (it.isFile) it.length() else sizeOf(it) } ?: 0L

    fun wipe(ctx: Context) {
        audioDir(ctx).deleteRecursively()
        imagesDir(ctx).deleteRecursively()
        audioDir(ctx)
        imagesDir(ctx)
    }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
        else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
