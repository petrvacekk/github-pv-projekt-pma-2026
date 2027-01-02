package com.example.ownly

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

object PhotoStorage {
    private fun directory(context: Context) = File(context.filesDir, "clothing_photos")

    suspend fun save(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val folder = directory(context)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Cannot create photo directory")
        val file = File(folder, UUID.randomUUID().toString())
        var saved = false
        try {
            openStream(context, uri).use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            // Validate the actual copy, since the provider may have changed since preview.
            decode(context, Uri.fromFile(file), 256).recycle()
            saved = true
            file.name
        } finally {
            if (!saved) file.delete()
        }
    }

    suspend fun delete(context: Context, fileName: String?) {
        if (fileName.isNullOrBlank() || File(fileName).name != fileName || fileName == "..") return
        withContext(Dispatchers.IO) {
            File(directory(context), fileName).delete()
        }
    }

    fun showPlaceholder(image: ImageView) {
        image.contentDescription = null
        image.scaleType = ImageView.ScaleType.CENTER
        image.setImageResource(R.drawable.ic_photo_placeholder)
    }

    suspend fun showStoredPhoto(image: ImageView, fileName: String?, crop: Boolean = false) {
        showPlaceholder(image)
        if (fileName != null) {
            val context = image.context
            val uri = withContext(Dispatchers.IO) { Uri.fromFile(File(directory(context), fileName)) }
            showPreview(image, uri, crop)
        }
    }

    suspend fun showPreview(image: ImageView, uri: Uri, crop: Boolean = false): Boolean {
        val context = image.context
        val size = maxOf(image.width, image.height, image.layoutParams.width, image.layoutParams.height)
        val bitmap = withContext(Dispatchers.IO) {
            try {
                decode(context, uri, size)
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        } ?: return false
        image.scaleType = if (crop) {
            ImageView.ScaleType.CENTER_CROP
        } else {
            ImageView.ScaleType.FIT_CENTER
        }
        image.setImageBitmap(bitmap)
        image.contentDescription = context.getString(R.string.clothing_photo)
        return true
    }

    private fun openStream(context: Context, uri: Uri) =
        context.contentResolver.openInputStream(uri) ?: throw IOException("Photo unavailable")

    private fun sampleSize(width: Int, height: Int, target: Int): Int {
        if (width <= 0 || height <= 0 || target <= 0) throw IOException("Invalid photo dimensions")
        var sample = 1
        while (maxOf(width, height) / sample >= target * 2) sample *= 2
        return sample
    }

    private fun decode(context: Context, uri: Uri, target: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies EXIF orientation and rejects incomplete images.
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height, target))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }

        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(context, uri).use { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = sampleSize(options.outWidth, options.outHeight, target)
        options.inJustDecodeBounds = false
        val orientation = openStream(context, uri).use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
        val bitmap = openStream(context, uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Invalid photo")
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        if (matrix.isIdentity) return bitmap
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
