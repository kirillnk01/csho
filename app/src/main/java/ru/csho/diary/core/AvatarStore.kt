package ru.csho.diary.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Аватар из галереи копируется во внутреннее хранилище приложения.
 *
 * Хранить `content://` URI нельзя: доступ к нему живёт только до перезагрузки
 * телефона, а иногда и меньше. Поэтому картинка уменьшается до 512 px и
 * сохраняется в `filesDir/profile`, а в DataStore попадает обычный путь.
 */
object AvatarStore {
    private const val DIR = "profile"
    private const val PREFIX = "avatar_"
    private const val MAX_SIDE = 512
    private const val QUALITY = 88

    suspend fun save(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: return@runCatching null

            val scaled = bitmap.scaleToMax(MAX_SIDE)
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            // Старые аватары больше не нужны — не копим мусор в памяти.
            dir.listFiles { file -> file.name.startsWith(PREFIX) }?.forEach { it.delete() }
            val target = File(dir, "$PREFIX${System.currentTimeMillis()}.jpg")

            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            target.absolutePath
        }.getOrNull()
    }

    fun delete(path: String) {
        if (path.isBlank()) return
        runCatching { File(path).delete() }
    }

    fun exists(path: String): Boolean = path.isNotBlank() && runCatching { File(path).isFile }.getOrDefault(false)

    private fun Bitmap.scaleToMax(maxSide: Int): Bitmap {
        val largest = maxOf(width, height)
        if (largest <= maxSide) return this
        val ratio = maxSide.toFloat() / largest
        return Bitmap.createScaledBitmap(
            this,
            (width * ratio).toInt().coerceAtLeast(1),
            (height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}
