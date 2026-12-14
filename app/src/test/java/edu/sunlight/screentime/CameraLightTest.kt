package edu.sunlight.screentime

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraLightTest {
  @Test
  fun `a small sun spot in an otherwise dim frame can qualify with bright ambient light`() {
    val frame = ByteArray(640 * 480) { 110 }
    for (row in 238..241) {
      for (column in 318..321) frame[row * 640 + column] = 235.toByte()
    }

    val camera = cameraLightForFrame(ByteBuffer.wrap(frame), 640, 480, 640)
    assertEquals(LightCheck.BRIGHT, checkLight(camera, ambientLightAt(6_000f)))
    assertEquals(LightCheck.AMBIENT_DIM, checkLight(camera, ambientLightAt(2_000f)))
    assertEquals(LightCheck.CAMERA_DIM, checkLight(camera, AmbientLight.UNAVAILABLE))
  }

  @Test
  fun `bright slats in a dim frame do not qualify even in bright ambient light`() {
    val frame = ByteArray(100 * 100) { 50 }
    for (slat in 10..90 step 10) {
      for (row in slat..slat + 2) {
        for (column in 40..59) frame[row * 100 + column] = 235.toByte()
      }
    }

    val camera = cameraLightForFrame(ByteBuffer.wrap(frame), 100, 100, 100)
    assertEquals(LightCheck.CAMERA_DIM, checkLight(camera, ambientLightAt(6_000f)))
  }

  @Test
  fun `a large bright area against a darker foreground can qualify`() {
    val frame = ByteArray(100 * 100) { 50 }
    frame.fill(235.toByte(), toIndex = 1_000)

    assertEquals(CameraLight.HIGHLIGHT, cameraLightForFrame(ByteBuffer.wrap(frame), 100, 100, 100))
  }

  @Test
  fun `an isolated bright pixel does not pass`() {
    val frame = ByteArray(100 * 100) { 50 }
    frame[0] = 255.toByte()

    assertEquals(CameraLight.DIM, cameraLightForFrame(ByteBuffer.wrap(frame), 100, 100, 100))
  }

  @Test
  fun `a bright area just below one tenth of the frame falls short`() {
    val frame = ByteArray(100 * 100) { 50 }
    frame.fill(235.toByte(), toIndex = 999)

    assertEquals(CameraLight.DIM, cameraLightForFrame(ByteBuffer.wrap(frame), 100, 100, 100))
  }

  @Test
  fun `a slightly dimmer scene falls short`() {
    val frame = ByteArray(100 * 100) { 223.toByte() }

    assertEquals(CameraLight.DIM, cameraLightForFrame(ByteBuffer.wrap(frame), 100, 100, 100))
  }

  @Test
  fun `a broadly bright frame still passes`() {
    val frame = ByteArray(100 * 100) { 224.toByte() }

    assertEquals(CameraLight.BRIGHT, cameraLightForFrame(ByteBuffer.wrap(frame), 100, 100, 100))
  }

  @Test
  fun `padding bytes are excluded even when they are bright`() {
    val frame = ByteArray(4 + 20 * 9 + 10) { 255.toByte() }
    for (row in 0 until 10) {
      for (column in 0 until 10) frame[4 + row * 20 + column] = 50
    }
    val luma = ByteBuffer.wrap(frame).apply { position(4) }

    assertEquals(CameraLight.DIM, cameraLightForFrame(luma, 10, 10, 20))
  }
}
