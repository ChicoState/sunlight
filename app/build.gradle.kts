import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.variant.ScopedArtifacts
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.detekt)
  alias(libs.plugins.ktfmt)
}

android {
  namespace = "edu.sunlight.screentime"
  compileSdk = 36

  defaultConfig {
    applicationId = "edu.sunlight.screentime"
    minSdk = 29
    targetSdk = 36
    versionCode = 1
    versionName = "0.1.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  buildTypes {
    debug {
      enableUnitTestCoverage = true
      enableAndroidTestCoverage = true
    }
    release { isMinifyEnabled = false }
  }

  buildFeatures { compose = true }
}

abstract class CombinedCoverageReport : JacocoReport() {
  @get:Internal abstract val classJars: ListProperty<RegularFile>
  @get:Internal abstract val classFolders: ListProperty<Directory>
}

androidComponents {
  onVariants(selector().withBuildType("debug")) { variant ->
    val report =
        tasks.register<CombinedCoverageReport>("createDebugCombinedCoverageReport") {
          group = "verification"
          description =
              "Runs the debug JVM and connected Android tests and merges their JaCoCo coverage."
          dependsOn("createDebugUnitTestCoverageReport", "createDebugAndroidTestCoverageReport")
          executionData.from(
              layout.buildDirectory.file(
                  "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
              ),
              layout.buildDirectory.dir("outputs/code_coverage/debugAndroidTest/connected").map {
                it.asFileTree.matching { include("**/*.ec") }
              },
          )
          classDirectories.from(classJars, classFolders)
          variant.sources.java?.all?.let { sourceDirectories.from(it) }
          variant.sources.kotlin?.all?.let { sourceDirectories.from(it) }
          reports {
            html.outputLocation.set(layout.buildDirectory.dir("reports/coverage/combined/debug"))
            xml.required.set(true)
            xml.outputLocation.set(
                layout.buildDirectory.file("reports/coverage/combined/debug/report.xml")
            )
          }
        }
    variant.artifacts
        .forScope(ScopedArtifacts.Scope.PROJECT)
        .use(report)
        .toGet(
            ScopedArtifact.CLASSES,
            CombinedCoverageReport::classJars,
            CombinedCoverageReport::classFolders,
        )
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  debugImplementation(libs.androidx.compose.ui.tooling)

  testImplementation(libs.junit)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}

detekt {
  buildUponDefaultConfig = true
  allRules = false
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
  jvmTarget = "17"
  val javaVersion = System.getProperty("java.version")
  enabled = !javaVersion.startsWith("25")
}

tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach {
  jvmTarget = "17"
  val javaVersion = System.getProperty("java.version")
  enabled = !javaVersion.startsWith("25")
}
