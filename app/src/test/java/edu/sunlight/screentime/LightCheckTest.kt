package edu.sunlight.screentime

import org.junit.Assert.assertEquals
import org.junit.Test

class LightCheckTest {
  @Test
  fun `a bright camera image cannot pass before the initial sensor reading`() {
    assertEquals(
        LightCheck.WAITING_FOR_AMBIENT,
        checkLight(CameraLight.BRIGHT, AmbientLight.WAITING),
    )
  }

  @Test
  fun `a camera scene cannot pass at the old ambient threshold`() {
    assertEquals(LightCheck.AMBIENT_DIM, checkLight(CameraLight.BRIGHT, ambientLightAt(2_000f)))
  }

  @Test
  fun `a large bright area can pass only with enough ambient light`() {
    assertEquals(LightCheck.AMBIENT_DIM, checkLight(CameraLight.HIGHLIGHT, ambientLightAt(4_999f)))
    assertEquals(LightCheck.BRIGHT, checkLight(CameraLight.HIGHLIGHT, ambientLightAt(5_000f)))
  }

  @Test
  fun `a phone without an ambient sensor requires a broadly bright camera frame`() {
    assertEquals(LightCheck.CAMERA_DIM, checkLight(CameraLight.HIGHLIGHT, AmbientLight.UNAVAILABLE))
    assertEquals(LightCheck.BRIGHT, checkLight(CameraLight.BRIGHT, AmbientLight.UNAVAILABLE))
  }

  @Test
  fun `invalid sensor readings leave the ambient check pending`() {
    assertEquals(AmbientLight.WAITING, ambientLightAt(Float.NaN))
    assertEquals(AmbientLight.WAITING, ambientLightAt(Float.POSITIVE_INFINITY))
    assertEquals(AmbientLight.WAITING, ambientLightAt(-1f))
  }
}
