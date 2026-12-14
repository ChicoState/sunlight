package edu.sunlight.screentime

private const val MINIMUM_AMBIENT_LUX = 5_000f

internal enum class AmbientLight {
  UNAVAILABLE,
  WAITING,
  DIM,
  BRIGHT,
}

internal enum class LightCheck(val status: String) {
  WAITING_FOR_AMBIENT("Measuring the light around you…"),
  AMBIENT_DIM("The light around you is too dim. Try stepping outside."),
  CAMERA_DIM("Too dim. Try aiming the front camera toward a brighter area."),
  BRIGHT("Bright enough. Hold steady for $REQUIRED_BRIGHT_SECONDS seconds."),
}

internal fun ambientLightAt(lux: Float): AmbientLight =
    when {
      !lux.isFinite() || lux < 0f -> AmbientLight.WAITING
      lux < MINIMUM_AMBIENT_LUX -> AmbientLight.DIM
      else -> AmbientLight.BRIGHT
    }

internal fun checkLight(camera: CameraLight, ambient: AmbientLight): LightCheck =
    when (ambient) {
      AmbientLight.WAITING -> LightCheck.WAITING_FOR_AMBIENT
      AmbientLight.DIM -> LightCheck.AMBIENT_DIM
      AmbientLight.BRIGHT ->
          if (camera == CameraLight.DIM) LightCheck.CAMERA_DIM else LightCheck.BRIGHT
      AmbientLight.UNAVAILABLE ->
          if (camera == CameraLight.BRIGHT) LightCheck.BRIGHT else LightCheck.CAMERA_DIM
    }
