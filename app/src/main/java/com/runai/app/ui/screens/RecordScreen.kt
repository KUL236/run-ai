package com.runai.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.runai.app.domain.Fmt
import com.runai.app.tracking.RunStatus
import com.runai.app.tracking.TrackerState
import com.runai.app.tracking.TrackerUi
import com.runai.app.tracking.TrackingService
import com.runai.app.ui.AppViewModel
import com.runai.app.ui.components.BgStyle
import com.runai.app.ui.components.OrangeCard
import com.runai.app.ui.components.PrimaryButton
import com.runai.app.ui.components.RouteCanvas
import com.runai.app.ui.components.ScreenColumn
import com.runai.app.ui.components.ScreenHeader
import com.runai.app.ui.components.StatTile
import com.runai.app.ui.theme.DangerRed
import com.runai.app.ui.theme.GoodGreen
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeLight
import com.runai.app.ui.theme.WarnAmber

@Composable
fun RecordScreen(vm: AppViewModel, nav: NavController) {
    val ctx = LocalContext.current
    val ui by TrackerState.ui.collectAsStateWithLifecycle()
    val finished by TrackerState.finished.collectAsStateWithLifecycle()
    var permMsg by remember { mutableStateOf<String?>(null) }
    var confirmFinish by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            permMsg = null
            TrackingService.send(ctx, TrackingService.ACTION_START)
        } else {
            permMsg = "Precise location permission is needed to record runs. Please allow it and try again."
        }
    }

    fun startRun() {
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            TrackingService.send(ctx, TrackingService.ACTION_START)
        } else {
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
            launcher.launch(perms.toTypedArray())
        }
    }

    // When a run finishes, refresh history, start the AI analysis and open the details page.
    LaunchedEffect(finished) {
        val run = finished
        if (run != null) {
            TrackerState.finished.value = null
            vm.onRunFinished(run)
            nav.navigate("run/${run.id}")
        }
    }

    // keep the screen awake while recording
    val view = LocalView.current
    DisposableEffect(ui.status) {
        view.keepScreenOn = ui.status != RunStatus.IDLE
        onDispose { view.keepScreenOn = false }
    }

    ScreenColumn(BgStyle.ROAD) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Record", if (ui.status == RunStatus.IDLE) "Ready when you are" else if (ui.status == RunStatus.PAUSED) "Paused" else "Recording")
            GpsChip(ui)
        }

        OrangeCard {
            RouteCanvas(ui.route, Modifier.fillMaxWidth().height(220.dp))
        }

        OrangeCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Fmt.km(ui.distanceM), fontSize = 76.sp, fontWeight = FontWeight.ExtraBold, color = Orange)
                Text("kilometres", color = OrangeLight, fontSize = 15.sp)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Time", Fmt.duration(ui.durationSec), Modifier.weight(1f), 22.sp)
            StatTile("Pace /km", Fmt.pace(ui.currentPace), Modifier.weight(1f), 22.sp)
            StatTile("Avg /km", Fmt.pace(ui.avgPace), Modifier.weight(1f), 22.sp)
        }

        when (ui.status) {
            RunStatus.IDLE -> PrimaryButton("Start run", { startRun() }, Modifier.fillMaxWidth(), height = 66.dp)
            RunStatus.RUNNING -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton("Pause", { TrackingService.send(ctx, TrackingService.ACTION_PAUSE) }, Modifier.weight(1f), outlined = true, height = 66.dp)
                PrimaryButton("Finish", { confirmFinish = true }, Modifier.weight(1f), height = 66.dp)
            }
            RunStatus.PAUSED -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton("Resume", { TrackingService.send(ctx, TrackingService.ACTION_RESUME) }, Modifier.weight(1f), height = 66.dp)
                PrimaryButton("Finish", { confirmFinish = true }, Modifier.weight(1f), outlined = true, height = 66.dp)
            }
        }

        permMsg?.let { Text(it, color = DangerRed, fontSize = 13.sp) }

        if (ui.splits.isNotEmpty()) {
            OrangeCard {
                Text("Kilometre splits", fontWeight = FontWeight.Bold)
                ui.splits.takeLast(5).reversed().forEach {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Km ${it.km}")
                        Text("${Fmt.pace(it.seconds.toDouble())} /km", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (ui.status == RunStatus.IDLE) {
            OrangeCard {
                val s = vm.store
                Text("Voice coach", fontWeight = FontWeight.Bold)
                Text(
                    if (s.announceKm)
                        "After every kilometre you will hear your time and pace in ${s.voiceLang}" +
                            (if (s.aiVoice && s.hasAnyKey()) ", plus a motivating line from the AI coach." else ".")
                    else "Kilometre announcements are off. Turn them on in Profile.",
                    color = OrangeLight, fontSize = 14.sp
                )
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            containerColor = Color(0xFF1A1410),
            titleContentColor = Orange,
            textContentColor = OrangeLight,
            title = { Text("Finish this run?") },
            text = { Text("It will be saved to your history and analysed by the AI coach.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    TrackingService.send(ctx, TrackingService.ACTION_STOP)
                }) { Text("Finish", color = Orange, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }) { Text("Keep going", color = OrangeLight) }
            }
        )
    }
}

@Composable
private fun GpsChip(ui: TrackerUi) {
    val (label, color) = when {
        ui.status == RunStatus.IDLE -> "GPS ready" to OrangeLight
        ui.gpsAccuracy <= 0f -> "Searching GPS" to WarnAmber
        ui.gpsAccuracy <= 10f -> "GPS excellent" to GoodGreen
        ui.gpsAccuracy <= 20f -> "GPS good" to GoodGreen
        else -> "GPS weak" to WarnAmber
    }
    val shape = RoundedCornerShape(50)
    Text(
        label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(shape).background(Color(0xAA000000)).border(1.dp, color, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
