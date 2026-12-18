package com.example.image

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.local.ImageMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ProcessingParams(
    val mode: ImageMode = ImageMode.ORIGINAL,
    val contrast: Float = 1.0f,       // 0.4 .. 2.2
    val brightness: Float = 0.0f,     // -0.5 .. 0.5
    val saturation: Float = 1.0f,     // 0.0 .. 2.0
    val sharpness: Float = 0.0f,      // 0.0 .. 1.5
    val threshold: Float = 0.42f,     // 0.08 .. 0.90
    val removeBackground: Boolean = false,
    val bgTolerance: Float = 0.14f    // 0.04 .. 0.45
)

/**
 * Pure on-device Kotlin image processing engine for DrawMate.
 * All processing happens locally inside memory with zero uploads.
 */
object ImageProcessor {

    suspend fun process(source: Bitmap, params: ProcessingParams): Bitmap =
        withContext(Dispatchers.Default) {
            val w = source.width
            val h = source.height
            val pixelCount = w * h
            val srcPixels = IntArray(pixelCount)
            source.getPixels(srcPixels, 0, w, 0, 0, w, h)

            // Step 1: Apply brightness, contrast, saturation to working pixels
            val adjusted = applyColorAdjustments(srcPixels, params)

            // Step 2: Optional 3x3 unsharp sharpness pass
            val sharpened = if (params.sharpness > 0.02f) {
                applySharpness(adjusted, w, h, params.sharpness)
            } else {
                adjusted
            }

            // Step 3: Compute optional background removal alpha mask from border color
            val bgMask = if (params.removeBackground) {
                buildBackgroundAlphaMask(adjusted, w, h, params.bgTolerance)
            } else {
                null
            }

            // Step 4: Render target artistic/tracing mode
            val outputPixels = when (params.mode) {
                ImageMode.ORIGINAL -> sharpened
                ImageMode.GRAYSCALE -> toGrayscale(sharpened)
                ImageMode.BLACK_OUTLINES -> toSobelOutlines(
                    pixels = sharpened,
                    width = w,
                    height = h,
                    threshold = params.threshold,
                    whiteOnBlack = false,
                    transparentBackground = params.removeBackground
                )
                ImageMode.WHITE_OUTLINES -> toSobelOutlines(
                    pixels = sharpened,
                    width = w,
                    height = h,
                    threshold = params.threshold,
                    whiteOnBlack = true,
                    transparentBackground = params.removeBackground
                )
                ImageMode.PENCIL_SKETCH -> toPencilSketch(sharpened, w, h, params.threshold)
                ImageMode.SIMPLIFIED_OUTLINES -> toSimplifiedOutlines(sharpened, w, h, params.threshold)
            }

            // Apply background transparency if enabled (for Original/Grayscale/Pencil/Simplified)
            if (bgMask != null && params.mode != ImageMode.BLACK_OUTLINES && params.mode != ImageMode.WHITE_OUTLINES) {
                for (i in 0 until pixelCount) {
                    val alpha = bgMask[i]
                    outputPixels[i] = (alpha shl 24) or (outputPixels[i] and 0x00FFFFFF)
                }
            }

            Bitmap.createBitmap(outputPixels, w, h, Bitmap.Config.ARGB_8888)
        }

    /**
     * Generates 5 progressive guided drawing layers locally:
     * 0: Basic Shapes (heavy smooth simplified contours)
     * 1: Main Outlines (clean primary Sobel edges)
     * 2: Key Features (stronger contrast medium edges)
     * 3: Secondary Details (fine edges + subtle contours)
     * 4: Shading & Finish (graphite pencil sketch layer)
     */
    suspend fun generateGuidedStages(source: Bitmap, baseThreshold: Float): List<Bitmap> =
        withContext(Dispatchers.Default) {
            val w = source.width
            val h = source.height
            val pixels = IntArray(w * h)
            source.getPixels(pixels, 0, w, 0, 0, w, h)

            val lum = toLuminance(pixels)
            val coarseBlur = boxBlur(boxBlur(lum, w, h, radius = 6), w, h, radius = 5)
            val mediumBlur = boxBlur(lum, w, h, radius = 3)
            val fineBlur = boxBlur(lum, w, h, radius = 1)

            val stage0 = renderEdgesFromLum(
                coarseBlur, w, h,
                threshold = (baseThreshold * 1.15f).coerceIn(0.18f, 0.85f),
                strokeBoost = 1.6f,
                transparentBg = true,
                lineColor = Color.rgb(100, 181, 246) // Soft cyan guide lines for basic shapes
            )
            val stage1 = renderEdgesFromLum(
                mediumBlur, w, h,
                threshold = (baseThreshold * 1.05f).coerceIn(0.15f, 0.82f),
                strokeBoost = 1.3f,
                transparentBg = true,
                lineColor = Color.rgb(245, 242, 235) // Chalk white primary outlines
            )
            val stage2 = renderEdgesFromLum(
                fineBlur, w, h,
                threshold = (baseThreshold * 0.85f).coerceIn(0.12f, 0.78f),
                strokeBoost = 1.15f,
                transparentBg = true,
                lineColor = Color.rgb(242, 169, 59) // Warm amber feature lines
            )
            val stage3 = renderEdgesFromLum(
                lum, w, h,
                threshold = (baseThreshold * 0.62f).coerceIn(0.08f, 0.72f),
                strokeBoost = 1.05f,
                transparentBg = true,
                lineColor = Color.rgb(235, 232, 224)
            )
            val stage4 = toPencilSketch(pixels, w, h, baseThreshold)

            listOf(
                Bitmap.createBitmap(stage0, w, h, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(stage1, w, h, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(stage2, w, h, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(stage3, w, h, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(stage4, w, h, Bitmap.Config.ARGB_8888)
            )
        }

    private fun applyColorAdjustments(src: IntArray, params: ProcessingParams): IntArray {
        val out = IntArray(src.size)
        val c = params.contrast
        val b = params.brightness * 255f
        val s = params.saturation

        for (i in src.indices) {
            val p = src[i]
            val a = (p ushr 24) and 0xFF
            var r = ((p ushr 16) and 0xFF).toFloat()
            var g = ((p ushr 8) and 0xFF).toFloat()
            var bl = (p and 0xFF).toFloat()

            // Brightness + contrast around midpoint 128
            r = (r - 128f) * c + 128f + b
            g = (g - 128f) * c + 128f + b
            bl = (bl - 128f) * c + 128f + b

            // Saturation
            val gray = 0.299f * r + 0.587f * g + 0.114f * bl
            r = gray + (r - gray) * s
            g = gray + (g - gray) * s
            bl = gray + (bl - gray) * s

            val ri = r.roundToInt().coerceIn(0, 255)
            val gi = g.roundToInt().coerceIn(0, 255)
            val bi = bl.roundToInt().coerceIn(0, 255)
            out[i] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
        return out
    }

    private fun applySharpness(src: IntArray, w: Int, h: Int, amount: Float): IntArray {
        val out = src.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val center = src[idx]
                val a = (center ushr 24) and 0xFF
                val rC = (center ushr 16) and 0xFF
                val gC = (center ushr 8) and 0xFF
                val bC = center and 0xFF

                val n1 = src[idx - w]
                val n2 = src[idx + w]
                val n3 = src[idx - 1]
                val n4 = src[idx + 1]

                val lapR = rC * 4 - ((n1 ushr 16) and 0xFF) - ((n2 ushr 16) and 0xFF) - ((n3 ushr 16) and 0xFF) - ((n4 ushr 16) and 0xFF)
                val lapG = gC * 4 - ((n1 ushr 8) and 0xFF) - ((n2 ushr 8) and 0xFF) - ((n3 ushr 8) and 0xFF) - ((n4 ushr 8) and 0xFF)
                val lapB = bC * 4 - (n1 and 0xFF) - (n2 and 0xFF) - (n3 and 0xFF) - (n4 and 0xFF)

                val ri = (rC + lapR * amount * 0.6f).roundToInt().coerceIn(0, 255)
                val gi = (gC + lapG * amount * 0.6f).roundToInt().coerceIn(0, 255)
                val bi = (bC + lapB * amount * 0.6f).roundToInt().coerceIn(0, 255)
                out[idx] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }
        return out
    }

    private fun toGrayscale(src: IntArray): IntArray {
        val out = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            val a = (p ushr 24) and 0xFF
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val l = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            out[i] = (a shl 24) or (l shl 16) or (l shl 8) or l
        }
        return out
    }

    private fun toLuminance(src: IntArray): IntArray {
        val lum = IntArray(src.size)
        for (i in src.indices) {
            val p = src[i]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            lum[i] = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
        }
        return lum
    }

    private fun toSobelOutlines(
        pixels: IntArray,
        width: Int,
        height: Int,
        threshold: Float,
        whiteOnBlack: Boolean,
        transparentBackground: Boolean
    ): IntArray {
        val lum = boxBlur(toLuminance(pixels), width, height, radius = 1)
        val out = IntArray(pixels.size)
        val threshVal = (threshold * 220f).coerceIn(14f, 220f)
        val bgColor = if (transparentBackground) {
            Color.TRANSPARENT
        } else if (whiteOnBlack) {
            Color.BLACK
        } else {
            Color.WHITE
        }
        out.fill(bgColor)

        val fgR = if (whiteOnBlack) 255 else 18
        val fgG = if (whiteOnBlack) 255 else 18
        val fgB = if (whiteOnBlack) 255 else 20

        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val tl = lum[row - width + x - 1]
                val tc = lum[row - width + x]
                val tr = lum[row - width + x + 1]
                val ml = lum[row + x - 1]
                val mr = lum[row + x + 1]
                val bl = lum[row + width + x - 1]
                val bc = lum[row + width + x]
                val br = lum[row + width + x + 1]

                val gx = -tl + tr - 2 * ml + 2 * mr - bl + br
                val gy = -tl - 2 * tc - tr + bl + 2 * bc + br
                val mag = sqrt((gx * gx + gy * gy).toFloat())

                if (mag > threshVal) {
                    val strength = ((mag - threshVal) / (threshVal * 0.9f)).coerceIn(0f, 1f)
                    val alpha = if (transparentBackground) {
                        (strength * 255f).roundToInt().coerceIn(0, 255)
                    } else {
                        255
                    }
                    if (transparentBackground) {
                        out[row + x] = (alpha shl 24) or (fgR shl 16) or (fgG shl 8) or fgB
                    } else {
                        val r = if (whiteOnBlack) (strength * 255f).roundToInt() else (255 - strength * 240f).roundToInt()
                        val g = r
                        val b = r
                        out[row + x] = (255 shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
            }
        }
        return out
    }

    private fun renderEdgesFromLum(
        lum: IntArray,
        width: Int,
        height: Int,
        threshold: Float,
        strokeBoost: Float,
        transparentBg: Boolean,
        lineColor: Int
    ): IntArray {
        val out = IntArray(lum.size)
        out.fill(if (transparentBg) Color.TRANSPARENT else Color.WHITE)
        val threshVal = (threshold * 195f).coerceIn(12f, 200f)
        val lr = Color.red(lineColor)
        val lg = Color.green(lineColor)
        val lb = Color.blue(lineColor)

        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val gx = -lum[row - width + x - 1] + lum[row - width + x + 1] -
                    2 * lum[row + x - 1] + 2 * lum[row + x + 1] -
                    lum[row + width + x - 1] + lum[row + width + x + 1]
                val gy = -lum[row - width + x - 1] - 2 * lum[row - width + x] - lum[row - width + x + 1] +
                    lum[row + width + x - 1] + 2 * lum[row + width + x] + lum[row + width + x + 1]
                val mag = sqrt((gx * gx + gy * gy).toFloat()) * strokeBoost
                if (mag > threshVal) {
                    val strength = ((mag - threshVal) / (threshVal * 0.85f)).coerceIn(0f, 1f)
                    val a = (strength * 255f).roundToInt().coerceIn(0, 255)
                    out[row + x] = (a shl 24) or (lr shl 16) or (lg shl 8) or lb
                }
            }
        }
        return out
    }

    private fun toPencilSketch(pixels: IntArray, width: Int, height: Int, threshold: Float): IntArray {
        val gray = toLuminance(pixels)
        val inv = IntArray(gray.size) { 255 - gray[it] }
        val radius = (3 + (1f - threshold) * 7f).roundToInt().coerceIn(3, 10)
        val blurred = boxBlur(inv, width, height, radius = radius)
        val out = IntArray(gray.size)

        for (i in gray.indices) {
            val base = gray[i]
            val blend = blurred[i]
            val dodge = if (blend >= 254) {
                255
            } else {
                min(255, (base * 255) / (255 - blend))
            }
            // Slight graphite warmth and contrast curve
            val contrastVal = ((dodge - 128) * 1.18f + 128).roundToInt().coerceIn(0, 255)
            val r = contrastVal
            val g = contrastVal
            val b = (contrastVal * 0.98f).roundToInt().coerceIn(0, 255)
            out[i] = (255 shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    private fun toSimplifiedOutlines(pixels: IntArray, width: Int, height: Int, threshold: Float): IntArray {
        // Multi-pass blur smooths fine texture so only major contours remain
        val lum = toLuminance(pixels)
        val smooth = boxBlur(boxBlur(lum, width, height, radius = 4), width, height, radius = 3)
        val out = IntArray(pixels.size) { Color.WHITE }
        val threshVal = (threshold * 195f).coerceIn(18f, 200f)

        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val gx = -smooth[row - width + x - 1] + smooth[row - width + x + 1] -
                    2 * smooth[row + x - 1] + 2 * smooth[row + x + 1] -
                    smooth[row + width + x - 1] + smooth[row + width + x + 1]
                val gy = -smooth[row - width + x - 1] - 2 * smooth[row - width + x] - smooth[row - width + x + 1] +
                    smooth[row + width + x - 1] + 2 * smooth[row + width + x] + smooth[row + width + x + 1]
                val mag = sqrt((gx * gx + gy * gy).toFloat())
                if (mag > threshVal) {
                    val ink = 24
                    out[row + x] = (255 shl 24) or (ink shl 16) or (ink shl 8) or ink
                }
            }
        }
        return out
    }

    /**
     * Separable horizontal + vertical box blur for fast on-device performance.
     */
    private fun boxBlur(input: IntArray, w: Int, h: Int, radius: Int): IntArray {
        if (radius <= 0) return input
        val temp = IntArray(input.size)
        val out = IntArray(input.size)
        val window = radius * 2 + 1

        // Horizontal pass
        for (y in 0 until h) {
            val rowOffset = y * w
            var sum = input[rowOffset] * radius
            for (x in 0..radius.coerceAtMost(w - 1)) sum += input[rowOffset + x]
            for (x in 0 until w) {
                temp[rowOffset + x] = sum / window
                val left = (x - radius).coerceAtLeast(0)
                val right = (x + radius + 1).coerceAtMost(w - 1)
                sum += input[rowOffset + right] - input[rowOffset + left]
            }
        }

        // Vertical pass
        for (x in 0 until w) {
            var sum = temp[x] * radius
            for (y in 0..radius.coerceAtMost(h - 1)) sum += temp[y * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / window
                val top = (y - radius).coerceAtLeast(0)
                val bottom = (y + radius + 1).coerceAtMost(h - 1)
                sum += temp[bottom * w + x] - temp[top * w + x]
            }
        }
        return out
    }

    /**
     * Samples the four corners to estimate the backdrop color and produces a soft alpha cutout mask.
     * Ideal for photos on white/ivory paper, clean studio backdrops, or light scans.
     */
    private fun buildBackgroundAlphaMask(pixels: IntArray, w: Int, h: Int, tolerance: Float): IntArray {
        val sampleCoords = listOf(
            0, w - 1, (h - 1) * w, (h - 1) * w + (w - 1),
            w / 2, (h - 1) * w + w / 2, (h / 2) * w, (h / 2) * w + w - 1
        )
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (idx in sampleCoords) {
            val p = pixels[idx.coerceIn(0, pixels.lastIndex)]
            rSum += (p ushr 16) and 0xFF
            gSum += (p ushr 8) and 0xFF
            bSum += p and 0xFF
        }
        val bgR = rSum / sampleCoords.size
        val bgG = gSum / sampleCoords.size
        val bgB = bSum / sampleCoords.size

        val hardDist = (tolerance * 280f).coerceIn(10f, 160f)
        val softEdge = max(12f, hardDist * 0.45f)
        val mask = IntArray(pixels.size)

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val dist = (abs(r - bgR) + abs(g - bgG) + abs(b - bgB)) / 3f
            mask[i] = when {
                dist < hardDist -> 0
                dist > hardDist + softEdge -> 255
                else -> (((dist - hardDist) / softEdge) * 255f).roundToInt().coerceIn(0, 255)
            }
        }
        return mask
    }
}
