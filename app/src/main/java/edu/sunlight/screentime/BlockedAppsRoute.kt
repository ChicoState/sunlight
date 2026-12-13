package edu.sunlight.screentime

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REFRESH_MILLIS = 1_000L
private const val ICON_SIZE_PX = 96

/** Stateful wrapper that connects [BlockedAppsPage] to DataStore, PackageManager and Settings. */
@Suppress("FunctionNaming")
@Composable
internal fun BlockedAppsRoute(night: Boolean, io: CoroutineDispatcher = Dispatchers.IO) {
  val context = LocalContext.current
  val repository = remember { context.appLockRepository }
  val settings by repository.settings.collectAsState(initial = null)
  var apps by remember { mutableStateOf<List<LaunchableApp>?>(null) }
  var now by remember { mutableStateOf(Instant.now()) }
  var accessEnabled by remember { mutableStateOf(isAppLockServiceEnabled(context)) }
  val scope = rememberCoroutineScope()
  LaunchedEffect(Unit) { apps = withContext(io) { loadLaunchableApps(context) } }
  LaunchedEffect(Unit) {
    // Settings can change outside the app (Accessibility) and lock state changes with time.
    while (isActive) {
      now = Instant.now()
      accessEnabled = isAppLockServiceEnabled(context)
      delay(REFRESH_MILLIS)
    }
  }
  val current = settings ?: return
  val zone = ZoneId.systemDefault()
  val status = AppLockPolicy.status(current, now, zone)

  BlockedAppsPage(
      state =
          BlockedAppsState(
              settings = current,
              statusText = appLockStatusText(status, zone),
              locked = status is AppLockStatus.Locked,
              accessEnabled = accessEnabled,
              apps = apps,
          ),
      night = night,
      actions = blockedAppsActions(context, repository, scope, current, apps.orEmpty()),
      appIcon = { packageName -> AppIcon(packageName, io) },
  )
}

private fun blockedAppsActions(
    context: Context,
    repository: AppLockRepository,
    scope: CoroutineScope,
    current: AppLockSettings,
    apps: List<LaunchableApp>,
): BlockedAppsActions {
  fun save(edit: suspend (Instant) -> Unit) {
    scope.launch {
      edit(Instant.now())
      AppLockScheduler.schedule(context, repository.current(), Instant.now())
    }
  }
  fun savePackages(update: (selected: Set<String>, launchable: Set<String>) -> Set<String>) {
    val launchable = apps.map { it.packageName }.toSet()
    save { now ->
      repository.updatePackages(now) { selected ->
        AppSelection.sanitize(update(selected, launchable), launchable, emptySet())
      }
    }
  }
  return BlockedAppsActions(
      onToggleEnabled = { enabled -> save { repository.setEnabled(enabled, it) } },
      onChooseLockTime = {
        showLockTimePicker(context, current.lockTime) { time ->
          save { repository.setLockTime(time, it) }
        }
      },
      onToggleApp = { packageName, checked ->
        savePackages { selected, _ ->
          if (checked) selected + packageName else selected - packageName
        }
      },
      onSelectAll = { select ->
        savePackages { selected, launchable ->
          AppSelection.selectAll(selected, launchable, select)
        }
      },
      onOpenAccessibilitySettings = {
        context.openSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
      },
      onOpenAppInfo = {
        context.openSettings(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
        )
      },
      onEmergencyUnlock = { scope.launch { repository.recordEmergencyUnlock(Instant.now()) } },
  )
}

@Suppress("FunctionNaming")
@Composable
private fun AppIcon(packageName: String, io: CoroutineDispatcher) {
  val context = LocalContext.current
  val bitmap by
      produceState<android.graphics.Bitmap?>(null, packageName) {
        value = withContext(io) { loadAppIcon(context, packageName, ICON_SIZE_PX) }
      }
  bitmap?.let {
    // The adjacent label names the app, so the icon is decorative.
    Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
  }
}

private fun Context.openSettings(intent: Intent) {
  try {
    startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    startActivity(Intent(Settings.ACTION_SETTINGS))
  }
}
