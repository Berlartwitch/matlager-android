package no.berlar.matlager.data

import no.berlar.matlager.language.*

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File

class PhotoStore(private val context: Context) {
    val directory = File(context.filesDir, "images").apply { mkdirs() }
    fun file(name: String?): File? = name?.takeIf { it.matches(Regex("[a-zA-Z0-9_-]{1,100}\\.jpg")) }?.let { File(directory, it) }
    fun cameraUri(): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", File(dir, "capture-${newId()}.jpg"))
    }

    /** Decode bounds first; copy pixels into private storage instead of retaining a temporary URI grant. */
    fun import(uri: Uri): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        requireNotNull(context.contentResolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { Words.COULD_NOT_READ_PHOTO() }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = requireNotNull(context.contentResolver.openInputStream(uri)).use {
            requireNotNull(BitmapFactory.decodeStream(it, null, options)) { Words.COULD_NOT_OPEN_PHOTO() }
        }
        val orientation = context.contentResolver.openInputStream(uri)?.use {
            runCatching { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(1)
        } ?: 1
        val matrix = Matrix().apply {
            when (orientation) {
                2 -> setScale(-1f, 1f)
                3 -> setRotate(180f)
                4 -> setScale(1f, -1f)
                5 -> { setRotate(90f); postScale(-1f, 1f) }
                6 -> setRotate(90f)
                7 -> { setRotate(-90f); postScale(-1f, 1f) }
                8 -> setRotate(-90f)
            }
        }
        val bitmap = if (matrix.isIdentity) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val name = "${newId()}.jpg"
        try {
            File(directory, name).outputStream().use { require(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) { Words.COULD_NOT_SAVE_PHOTO() } }
        } catch (e: Exception) { File(directory, name).delete(); throw e }
        finally { if (bitmap !== decoded) decoded.recycle(); bitmap.recycle() }
        return name
    }
}
