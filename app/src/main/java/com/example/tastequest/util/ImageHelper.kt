package com.example.tastequest.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import androidx.core.content.FileProvider
import com.example.tastequest.R
import com.google.firebase.storage.FirebaseStorage
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object ImageHelper {
    private const val MAX_DIMENSION = 1280
    private val cacheSizeKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L).toInt()
    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeKb.coerceAtLeast(2048)) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val imageDecoder = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun createCameraTempFile(context: Context): Pair<File, Uri> {
        val tempDir = File(context.cacheDir, "camera_temp").apply { mkdirs() }
        val tempFile = File(tempDir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    fun persistImageFromUri(context: Context, sourceUri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION, MAX_DIMENSION)
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            } ?: return null

            val orientation = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val rotated = rotateBitmapIfNeeded(decoded, orientation)
            if (rotated !== decoded) decoded.recycle()

            val photosDir = File(context.filesDir, "food_photos").apply { mkdirs() }
            val destFile = File(photosDir, "food_${System.currentTimeMillis()}.jpg")
            FileOutputStream(destFile).use { out ->
                rotated.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            rotated.recycle()
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun persistImageFromFile(context: Context, sourceFile: File): String? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        return persistImageFromUri(context, Uri.fromFile(sourceFile))
    }

    fun loadFoodPhoto(path: String, imageView: ImageView, reqSize: Int = 360) {
        if (path.isBlank()) {
            imageView.setTag(null)
            showPlaceholder(imageView)
            return
        }
        val cacheKey = "${path}_$reqSize"
        imageView.setTag(cacheKey)

        bitmapCache.get(cacheKey)?.let { cached ->
            imageView.scaleType = ImageView.ScaleType.CENTER_CROP
            imageView.setImageBitmap(cached)
            return
        }

        showPlaceholder(imageView)

        if (path.startsWith("http://") || path.startsWith("https://")) {
            imageDecoder.execute {
                val bitmap = decodeUrlBitmap(path, reqSize, reqSize)
                if (bitmap != null) {
                    bitmapCache.put(cacheKey, bitmap)
                }
                mainHandler.post {
                    if (imageView.tag == cacheKey) {
                        if (bitmap != null) {
                            imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                            imageView.setImageBitmap(bitmap)
                        } else {
                            showPlaceholder(imageView)
                        }
                    }
                }
            }
            return
        }

        val file = File(path)
        if (!file.exists()) {
            showPlaceholder(imageView)
            return
        }

        imageDecoder.execute {
            val bitmap = decodeSampledFile(file.absolutePath, reqSize, reqSize)
            if (bitmap != null) {
                bitmapCache.put(cacheKey, bitmap)
            }
            mainHandler.post {
                if (imageView.tag == cacheKey) {
                    if (bitmap != null) {
                        imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                        imageView.setImageBitmap(bitmap)
                    } else {
                        showPlaceholder(imageView)
                    }
                }
            }
        }
    }

    fun uploadPhotoToFirebaseStorage(
        localPath: String,
        userId: String,
        onComplete: (String?) -> Unit
    ) {
        if (localPath.isBlank() || localPath.startsWith("http://") || localPath.startsWith("https://")) {
            onComplete(localPath)
            return
        }
        val file = File(localPath)
        if (!file.exists() || file.length() == 0L) {
            onComplete(localPath)
            return
        }
        try {
            val sanitizedUserId = userId.replace("@", "_at_").replace(".", "_dot_")
            val storageRef = FirebaseStorage.getInstance().reference
                .child("food_photos/$sanitizedUserId/photo_${System.currentTimeMillis()}.jpg")
            val uploadTask = storageRef.putFile(Uri.fromFile(file))
            uploadTask.addOnSuccessListener {
                storageRef.downloadUrl.addOnSuccessListener { downloadUri ->
                    onComplete(downloadUri.toString())
                }.addOnFailureListener {
                    onComplete(localPath)
                }
            }.addOnFailureListener {
                onComplete(localPath)
            }
        } catch (_: Exception) {
            onComplete(localPath)
        }
    }

    private fun decodeUrlBitmap(urlStr: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val connection = URL(urlStr).openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.doInput = true
            connection.connect()
            connection.inputStream.use { input ->
                val original = BitmapFactory.decodeStream(input) ?: return null
                val sampleSize = calculateInSampleSize(original.width, original.height, reqWidth, reqHeight)
                if (sampleSize > 1) {
                    val scaledWidth = original.width / sampleSize
                    val scaledHeight = original.height / sampleSize
                    val scaled = Bitmap.createScaledBitmap(original, scaledWidth, scaledHeight, true)
                    if (scaled !== original) original.recycle()
                    scaled
                } else {
                    original
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun showPlaceholder(imageView: ImageView) {
        imageView.scaleType = ImageView.ScaleType.CENTER
        imageView.setImageResource(R.drawable.ic_food_placeholder)
    }

    private fun decodeSampledFile(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
            }
            BitmapFactory.decodeFile(path, options)
        } catch (_: Exception) {
            null
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
