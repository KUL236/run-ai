package com.runai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.runai.app.data.AiResult
import com.runai.app.domain.Fmt
import com.runai.app.ui.AppViewModel
import com.runai.app.ui.components.AiResultCard
import com.runai.app.ui.components.BackHeader
import com.runai.app.ui.components.BgStyle
import com.runai.app.ui.components.OrangeCard
import com.runai.app.ui.components.PrimaryButton
import com.runai.app.ui.components.RouteCanvas
import com.runai.app.ui.components.ScreenColumn
import com.runai.app.ui.components.StatTile
import com.runai.app.ui.theme.DangerRed
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeLight
import kotlin.math.min

@Composable
fun RunDetailScreen(vm: AppViewModel, nav: NavController, id: Long) {
    val run = vm.runs.firstOrNull { it.id == id }
    var confirmDelete by remember { mutableStateOf(false) }

    ScreenColumn(BgStyle.TRACK) {
        BackHeader("Run details") { nav.popBackStack() }
        if (run == null) {
            OrangeCard { Text("This run could not be found.") }
            return@ScreenColumn
        }
        Text(Fmt.date(run.startTime), color = OrangeLight)

        OrangeCard { RouteCanvas(run.points, Modifier.fillMaxWidth().height(230.dp)) }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Distance", "${Fmt.km(run.distanceM)} km", Modifier.weight(1f), 20.sp)
            StatTile("Time", Fmt.duration(run.durationSec), Modifier.weight(1f), 20.sp)
            StatTile("Avg /km", Fmt.pace(run.avgPaceSecPerKm), Modifier.weight(1f), 20.sp)
        }

        val ai = vm.runAi[run.id] ?: AiResult(text = run.aiSummary)
        AiResultCard(
            title = "AI Coach analysis",
            result = ai,
            hint = "Get feedback on your pacing and what to do next.",
            actionLabel = "Analyse with AI",
            onAction = { vm.analyzeRun(run.id) }
        )

        if (run.splits.isNotEmpty()) {
            OrangeCard {
                Text("Kilometre splits", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                val fastest = run.splits.minOf { it.seconds }.coerceAtLeast(1)
                run.splits.forEach { s ->
                    val frac = min(1f, fastest.toFloat() / s.seconds.coerceAtLeast(1)).coerceAtLeast(0.3f)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Km ${s.km}", Modifier.width(52.dp), fontSize = 13.sp)
                        Box(Modifier.weight(1f)) {
                            Box(
                                Modifier.fillMaxWidth(frac).height(10.dp)
                                    .clip(RoundedCornerShape(50)).background(Orange)
                            )
                        }
                        Text(Fmt.pace(s.seconds.toDouble()), Modifier.width(48.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        PrimaryButton("Delete run", { confirmDelete = true }, Modifier.fillMaxWidth(), outlined = true)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Color(0xFF1A1410),
            titleContentColor = Orange,
            textContentColor = OrangeLight,
            title = { Text("Delete this run?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteRun(id)
                    nav.popBackStack()
                }) { Text("Delete", color = DangerRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = OrangeLight) }
            }
        )
    }
}
