package edu.sunlight.screentime

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Checks front-camera frames and ambient light while the activity is resumed. Camera analysis runs
 * in the background. Sensor readings and check results are handled on the main thread.
 */
internal class SunlightCamera(
    private val activity: ComponentActivity,
    private val onLightReading: (LightCheck) -> Unit,
) {
  private val sensors by lazy { activity.getSystemService(SensorManager::class.java) }
  private var ambientListener: SensorEventListener? = null
  private var cameraProvider: ProcessCameraProvider? = null
  private var analysisExecutor: ExecutorService? = null
  @Volatile private var generation = 0

  fun start() {
    stop()
    val request = generation
    var ambient = AmbientLight.WAITING
    if (
        !listenForAmbientLight { lux ->
          if (request != generation) return@listenForAmbientLight
          val reading = ambientLightAt(lux)
          if (reading != ambient) {
            ambient = reading
            if (reading != AmbientLight.BRIGHT) {
              onLightReading(checkLight(CameraLight.DIM, reading))
            }
          }
        }
    ) {
      ambient = AmbientLight.UNAVAILABLE
    }
    val executor = Executors.newSingleThreadExecutor().also { analysisExecutor = it }
    val mainExecutor = ContextCompat.getMainExecutor(activity)
    val providerFuture = ProcessCameraProvider.getInstance(activity)
    providerFuture.addListener(
        {
          if (request != generation) return@addListener
          val provider = providerFuture.get()
          cameraProvider = provider
          val analysis =
              ImageAnalysis.Builder()
                  .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                  .build()
          analysis.setAnalyzer(executor) { frame ->
            try {
              if (request == generation) {
                val luma = frame.planes[0]
                val cameraLight =
                    cameraLightForFrame(luma.buffer, frame.width, frame.height, luma.rowStride)
                mainExecutor.execute {
                  if (request == generation) onLightReading(checkLight(cameraLight, ambient))
                }
              }
            } finally {
              frame.close()
            }
          }
          provider.unbindAll()
          provider.bindToLifecycle(activity, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
        },
        mainExecutor,
    )
  }

  fun stop() {
    generation++
    ambientListener?.let { sensors?.unregisterListener(it) }
    ambientListener = null
    cameraProvider?.unbindAll()
    cameraProvider = null
    analysisExecutor?.shutdown()
    analysisExecutor = null
  }

  private fun listenForAmbientLight(onReading: (Float) -> Unit): Boolean {
    val manager = sensors
    val sensor = manager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    if (manager == null || sensor == null) return false
    val listener =
        object : SensorEventListener {
          override fun onSensorChanged(event: SensorEvent) {
            onReading(event.values[0])
          }

          override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
    val registered = manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    if (registered) ambientListener = listener
    return registered
  }
}
