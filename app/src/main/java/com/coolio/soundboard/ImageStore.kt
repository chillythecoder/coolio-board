package com.coolio.soundboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

object ImageStore {
    private const val MAX_PX = 512

    /** Decodes, downsizes (max 512px) and stores the image privately. Returns the stored file name. */
    fun saveFromUri(ctx: Context, uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_PX * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null
            val scale = MAX_PX.toFloat() / maxOf(bmp.width, bmp.height)
            val out = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else bmp
            val png = out.hasAlpha()
            val file = File(Storage.imagesDir(ctx), "img_${System.nanoTime()}." + if (png) "png" else "jpg")
            FileOutputStream(file).use {
                out.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it)
            }
            file.name
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }
}

/** Async, cached, downsampling bitmap loader for the sound grid. */
object ImageLoader {
    private val exec = Executors.newFixedThreadPool(2)
    private val handler = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun load(path: String, maxPx: Int, cb: (Bitmap?) -> Unit) {
        val hit = cache.get(path)
        if (hit != null) {
            cb(hit)
            return
        }
        exec.execute {
            val bmp = decode(path, maxPx)
            if (bmp != null) cache.put(path, bmp)
            handler.post { cb(bmp) }
        }
    }

    fun evict(path: String) {
        cache.remove(path)
    }

    fun clear() = cache.evictAll()

    fun decode(path: String, maxPx: Int): Bitmap? {
        return try {
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, b)
            var s = 1
            while (maxOf(b.outWidth, b.outHeight) / (s * 2) >= maxPx) s *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s })
        } catch (e: Throwable) {
            null
        }
    }
}
