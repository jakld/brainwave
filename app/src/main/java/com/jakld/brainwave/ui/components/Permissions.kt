package com.jakld.brainwave.ui.components

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.runtime.rememberUpdatedState
import com.jakld.brainwave.ui.LocalGraph
import com.jakld.brainwave.ui.LocalSettings
import kotlinx.coroutines.launch
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.jakld.brainwave.R
import com.jakld.brainwave.reminders.Notifications
import com.jakld.brainwave.reminders.RescheduleWorker

/**
 * Asks for the notification permission with an explanation first, only when a reminder needs it,
 * and only once: after that the tasks banner and the settings screen offer the way to turn it on.
 */
class NotificationPermission internal constructor(private val start: () -> Unit, private val requestNow: () -> Unit) {
    fun ensure() = start()

    /** Straight to the system prompt (or the app's notification settings once it was denied). */
    fun request() = requestNow()
}

@Composable
fun rememberNotificationPermission(): NotificationPermission {
    val context = LocalContext.current
    val graph = LocalGraph.current
    val seen = LocalSettings.current.notificationRationaleSeen
    val activity = context as? Activity
    var rationale by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Reminders planned while the permission was missing get their alarms now.
        if (granted) RescheduleWorker.enqueue(context)
    }
    val request = {
        val denied = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && seen && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !denied) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else openNotificationSettings(context)
    }
    if (rationale) {
        ConfirmDialog(
            title = stringResource(R.string.permission_title),
            message = stringResource(R.string.permission_message),
            confirmLabel = stringResource(R.string.action_allow),
            dismissLabel = stringResource(R.string.action_not_now),
            destructive = false,
            onConfirm = request,
            onDismiss = {
                rationale = false
                graph.appScope.launch { graph.settings.setNotificationRationaleSeen() }
            },
        )
    }
    val seenNow by rememberUpdatedState(seen)
    val requestNow by rememberUpdatedState(request)
    return remember {
        NotificationPermission(
            start = { if (!seenNow && !Notifications.permitted(context)) rationale = true },
            requestNow = { requestNow() },
        )
    }
}

fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
