package io.github.bennypepper.webserviceapp.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.net.toUri
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PhotoFileHelper {
    private const val MAX_DIM = 1024
    private const val JPEG_QUALITY = 85

    /**
     * Decodes, downscales, and writes a picked content URI as a compact JPEG inside app-private storage.
     * Works with zero storage permissions when paired with Android's PickVisualMedia contract.
     */
    fun copyPickedPhotoToPrivateFile(context: Context, uri: Uri, persistent: Boolean): File? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > MAX_DIM || bounds.outHeight / sampleSize > MAX_DIM) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return null

            val targetDir = if (persistent) {
                File(context.filesDir, "student_photos").apply { mkdirs() }
            } else {
                File(context.cacheDir, "upload_tmp").apply { mkdirs() }
            }

            val outFile = File(targetDir, "photo_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
            }
            bitmap.recycle()
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun toMultipartPart(file: File): MultipartBody.Part {
        val body = file.asRequestBody("image/jpeg".toMediaType())
        return MultipartBody.Part.createFormData("foto", file.name, body)
    }

    fun deleteLocalPhotoIfManaged(context: Context, photoUri: String) {
        if (!photoUri.startsWith("file://")) return
        val path = photoUri.toUri().path ?: return
        val file = File(path)
        val managedRoot = File(context.filesDir, "student_photos").canonicalPath
        if (file.exists() && file.canonicalPath.startsWith(managedRoot)) {
            file.delete()
        }
    }
}
