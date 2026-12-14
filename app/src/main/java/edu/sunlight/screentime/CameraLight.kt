package edu.sunlight.screentime

import java.nio.ByteBuffer

private const val UNSIGNED_BYTE_MASK = 0xff
private const val MEAN_LIGHT_THRESHOLD = 224
private const val HIGHLIGHT_THRESHOLD = 235
private const val HIGHLIGHT_PIXEL_DIVISOR = 10
private const val HIGHLIGHT_SURROUND_DIVISOR = 25
private const val MIN_HIGHLIGHT_SURROUND_RADIUS = 2

internal enum class CameraLight {
  DIM,
  HIGHLIGHT,
  BRIGHT,
}

/** Classifies the Y plane of a YUV_420_888 frame, whose Y pixel stride is always one. */
internal fun cameraLightForFrame(
    luma: ByteBuffer,
    width: Int,
    height: Int,
    rowStride: Int,
): CameraLight {
  val pixels = width * height
  if (pixels == 0) return CameraLight.DIM

  val start = luma.position()
  val horizontalRadius =
      (width / HIGHLIGHT_SURROUND_DIVISOR).coerceAtLeast(MIN_HIGHLIGHT_SURROUND_RADIUS)
  val verticalRadius =
      (height / HIGHLIGHT_SURROUND_DIVISOR).coerceAtLeast(MIN_HIGHLIGHT_SURROUND_RADIUS)
  val verticalOffset = verticalRadius * rowStride
  val interiorRows = verticalRadius until height - verticalRadius
  val interiorColumns = horizontalRadius until width - horizontalRadius
  var highlights = 0
  var hasCompactHighlight = false
  var total = 0L
  for (row in 0 until height) {
    val rowStart = start + row * rowStride
    for (column in 0 until width) {
      val index = rowStart + column
      val value = lumaAt(luma, index)
      total += value
      if (value < HIGHLIGHT_THRESHOLD) continue

      highlights++
      if (!hasCompactHighlight && row in interiorRows && column in interiorColumns) {
        hasCompactHighlight =
            isCompactHighlight(luma, index, rowStride, horizontalRadius, verticalOffset)
      }
    }
  }
  return when {
    total >= MEAN_LIGHT_THRESHOLD.toLong() * pixels -> CameraLight.BRIGHT
    hasCompactHighlight || highlights.toLong() * HIGHLIGHT_PIXEL_DIVISOR >= pixels ->
        CameraLight.HIGHLIGHT
    else -> CameraLight.DIM
  }
}

// A bright 2×2 core rules out single-pixel noise. A dim surround in both axes screens out streaks.
private fun isCompactHighlight(
    luma: ByteBuffer,
    index: Int,
    rowStride: Int,
    horizontalRadius: Int,
    verticalOffset: Int,
): Boolean =
    lumaAt(luma, index + 1) >= HIGHLIGHT_THRESHOLD &&
        lumaAt(luma, index + rowStride) >= HIGHLIGHT_THRESHOLD &&
        lumaAt(luma, index + rowStride + 1) >= HIGHLIGHT_THRESHOLD &&
        lumaAt(luma, index - horizontalRadius) < HIGHLIGHT_THRESHOLD &&
        lumaAt(luma, index + horizontalRadius) < HIGHLIGHT_THRESHOLD &&
        lumaAt(luma, index - verticalOffset) < HIGHLIGHT_THRESHOLD &&
        lumaAt(luma, index + verticalOffset) < HIGHLIGHT_THRESHOLD

private fun lumaAt(luma: ByteBuffer, index: Int): Int =
    luma.get(index).toInt() and UNSIGNED_BYTE_MASK
