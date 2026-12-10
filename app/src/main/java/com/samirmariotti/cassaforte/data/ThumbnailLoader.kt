package com.samirmariotti.cassaforte.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.InputStream

/** Cache in memoria delle miniature decifrate. Si svuota al blocco. */
class ThumbnailLoader {

    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun cached(id: String): Bitmap? = cache.get(id)

    fun load(id: String, maxSize: Int = 512, open: () -> InputStream): Bitmap? {
        cache.get(id)?.let { return it }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxSize * 2 ||
            bounds.outHeight / sample > maxSize * 2
        ) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = open().use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null
        cache.put(id, bitmap)
        return bitmap
    }

    fun evict(id: String) {
        cache.remove(id)
    }

    fun clear() {
        cache.evictAll()
    }
}
