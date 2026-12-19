package com.datepe.photoanalyzer.analysis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import com.datepe.photoanalyzer.model.FaceSignals
import com.datepe.photoanalyzer.model.Measurements
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The photo, turned upright and resized: [bitmap] for measuring and showing, [uploadJpeg] for the AI. */
class LoadedPhoto(
    /** Upright (EXIF applied), longest side at most 1600 px. */
    val bitmap: Bitmap,
    /** The photo's real upright size in pixels, before resizing. */
    val originalWidth: Int,
    val originalHeight: Int,
    /** JPEG, longest side at most 1280 px, quality 85: what is sent to the backend. */
    val uploadJpeg: ByteArray,
)

/**
 * Everything measured on the phone: light, sharpness and where the faces are.
 * The maths lives in [ImageMath]; this class only reads the file, makes the grey copy and runs ML Kit.
 *
 * Fairness: faces are found with ML Kit face DETECTION only (where a face is and how it is held),
 * never recognition or identification. No face's brightness is measured: a face's exposure is
 * judged only by blown-out / crushed pixels and contrast, so darker skin is never marked down
 * for being darker.
 */
class DeviceAnalyzer(private val context: Context) {

    /** Reads [uri], applies the EXIF rotation and resizes. Throws IllegalArgumentException for unreadable files. */
    suspend fun load(uri: Uri): LoadedPhoto = withContext(Dispatchers.IO) {
        try {
            val decoded = if (Build.VERSION.SDK_INT >= 28) decodeWithImageDecoder(uri) else decodeWithBitmapFactory(uri)
            LoadedPhoto(
                bitmap = decoded.bitmap,
                originalWidth = decoded.originalWidth,
                originalHeight = decoded.originalHeight,
                uploadJpeg = uploadJpegOf(decoded.bitmap),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException(UNREADABLE, e)
        }
    }

    /** Light, sharpness and ML Kit face detection on [photo]. Never fails: if ML Kit fails, the face list is empty. */
    suspend fun measure(photo: LoadedPhoto): Measurements {
        val grey = withContext(Dispatchers.Default) { greyCopy(photo.bitmap) }
        val faces = detectFaces(photo.bitmap)
        return withContext(Dispatchers.Default) {
            Measurements(
                width = photo.originalWidth,
                height = photo.originalHeight,
                sharpness = ImageMath.sharpness(grey),
                meanLuma = ImageMath.meanLuma(grey),
                contrast = ImageMath.contrast(grey),
                clippedHighlights = ImageMath.clippedHighlights(grey),
                clippedShadows = ImageMath.clippedShadows(grey),
                faces = faces
                    .map { face -> faceSignals(face, photo.bitmap, grey) }
                    .filter { it.box.area >= MIN_FACE_AREA }
                    .sortedByDescending { it.box.area },
            )
        }
    }

    // --- measuring -----------------------------------------------------------------------------

    /**
     * A grey copy whose longest side is exactly [ANALYSIS_SIDE] px. The size is fixed because
     * sharpness numbers are only comparable between photos measured at the same size.
     */
    private fun greyCopy(bitmap: Bitmap): LumaImage {
        val size = ImageMath.sizeWithLongestSide(bitmap.width, bitmap.height, ANALYSIS_SIDE)
        val small = Bitmap.createScaledBitmap(bitmap, size.width, size.height, true)
        val pixels = IntArray(size.width * size.height)
        small.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
        if (small !== bitmap) small.recycle()
        return LumaImage.fromArgb(pixels, size.width, size.height)
    }

    /** What one detected face looks like: its box, how the head is held, and the light inside the box. */
    private fun faceSignals(face: Face, bitmap: Bitmap, grey: LumaImage): FaceSignals {
        val r = face.boundingBox
        val box = ImageMath.fractionBox(r.left, r.top, r.right, r.bottom, bitmap.width, bitmap.height)
        val area = ImageMath.pixelRect(box, grey.width, grey.height)
        return FaceSignals(
            box = box,
            yaw = face.headEulerAngleY,
            pitch = face.headEulerAngleX,
            roll = face.headEulerAngleZ,
            smiling = face.smilingProbability,
            leftEyeOpen = face.leftEyeOpenProbability,
            rightEyeOpen = face.rightEyeOpenProbability,
            sharpness = ImageMath.sharpness(grey, area),
            clippedHighlights = ImageMath.clippedHighlights(grey, area),
            clippedShadows = ImageMath.clippedShadows(grey, area),
            contrast = ImageMath.contrast(grey, area),
            // Deliberately no brightness of the face here (fairness, see the class note).
        )
    }

    /**
     * Runs ML Kit face detection. If the first pass finds nothing, a second pass looks for smaller
     * faces (someone a few steps away) before deciding there is no face. Returns an empty list if
     * detection fails, so the rest of the report still works.
     */
    private suspend fun detectFaces(bitmap: Bitmap): List<Face> =
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            detectWith(FACE_OPTIONS, image).ifEmpty { detectWith(FAR_FACE_OPTIONS, image) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Face detection failed; carrying on without faces", e)
            emptyList()
        }

    private suspend fun detectWith(options: FaceDetectorOptions, image: InputImage): List<Face> {
        val detector = FaceDetection.getClient(options)
        try {
            return detector.process(image).await()
        } finally {
            detector.close()
        }
    }

    // --- loading -------------------------------------------------------------------------------

    private class Decoded(val bitmap: Bitmap, val originalWidth: Int, val originalHeight: Int)

    /** Android 9+: ImageDecoder applies the EXIF rotation itself and can decode straight to the target size. */
    @RequiresApi(28)
    private fun decodeWithImageDecoder(uri: Uri): Decoded {
        var originalWidth = 0
        var originalHeight = 0
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            originalWidth = info.size.width // already upright
            originalHeight = info.size.height
            val target = ImageMath.sizeWithin(originalWidth, originalHeight, DISPLAY_MAX_SIDE)
            decoder.setTargetSize(target.width, target.height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // pixels must be readable
        }
        return Decoded(asArgb8888(bitmap), originalWidth, originalHeight)
    }

    /** Android 8.x: decode at a power-of-two shrink, then rotate/flip by the EXIF tag and resize. */
    private fun decodeWithBitmapFactory(uri: Uri): Decoded {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { UNREADABLE }

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageMath.sampleSize(bounds.outWidth, bounds.outHeight, DISPLAY_MAX_SIDE)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IllegalArgumentException(UNREADABLE)

        val upright = rotateUpright(raw, orientation)
        val target = ImageMath.sizeWithin(upright.width, upright.height, DISPLAY_MAX_SIDE)
        val resized = Bitmap.createScaledBitmap(upright, target.width, target.height, true)

        // Rotating by 90 or 270 degrees swaps width and height.
        val swapsSides = orientation in SIDE_SWAPPING_ORIENTATIONS
        return Decoded(
            bitmap = asArgb8888(resized),
            originalWidth = if (swapsSides) bounds.outHeight else bounds.outWidth,
            originalHeight = if (swapsSides) bounds.outWidth else bounds.outHeight,
        )
    }

    /** Turns [bitmap] upright according to the EXIF orientation tag. */
    private fun rotateUpright(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap // already upright
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** The measuring code reads ARGB_8888 pixels; HDR or 16-bit photos may decode to another format. */
    private fun asArgb8888(bitmap: Bitmap): Bitmap =
        if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)

    /** The copy sent to the backend: longest side at most [UPLOAD_MAX_SIDE], JPEG quality [UPLOAD_QUALITY]. */
    private fun uploadJpegOf(bitmap: Bitmap): ByteArray {
        val size = ImageMath.sizeWithin(bitmap.width, bitmap.height, UPLOAD_MAX_SIDE)
        val small = Bitmap.createScaledBitmap(bitmap, size.width, size.height, true)
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, UPLOAD_QUALITY, out)
        if (small !== bitmap) small.recycle()
        return out.toByteArray()
    }

    private companion object {
        const val TAG = "DeviceAnalyzer"
        const val UNREADABLE = "This file isn't a photo the app can read."

        /** Longest side of the bitmap kept in memory and shown on screen. */
        const val DISPLAY_MAX_SIDE = 1600

        /** Longest side of the grey copy every measurement is taken on. */
        const val ANALYSIS_SIDE = 800

        const val UPLOAD_MAX_SIDE = 1280
        const val UPLOAD_QUALITY = 85

        /** Faces under 0.2% of the photo are ignored (specks in the background). A main face a little far away is kept, and the scoring marks it as small. */
        const val MIN_FACE_AREA = 0.002f

        val SIDE_SWAPPING_ORIENTATIONS = setOf(
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_TRANSVERSE,
            ExifInterface.ORIENTATION_ROTATE_270,
        )

        /** Face detection only: smiling / eyes-open estimates and head angles, no landmarks or contours. */
        val FACE_OPTIONS: FaceDetectorOptions = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setMinFaceSize(0.03f) // heads down to 3% of the photo's width, so faces a little far away are still found
            .build()

        /** The second pass, only when the first finds nothing: smaller heads, down to 1.5% of the width. */
        val FAR_FACE_OPTIONS: FaceDetectorOptions = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setMinFaceSize(0.015f)
            .build()
    }
}

/** Waits for an ML Kit / Play services Task without blocking a thread. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            error != null -> continuation.resumeWithException(error)
            task.isCanceled -> continuation.resumeWithException(IllegalStateException("Task was cancelled"))
            else -> continuation.resume(task.result)
        }
    }
}
