package com.runai.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.runai.app.domain.Calc
import com.runai.app.domain.Fmt
import com.runai.app.ui.AppViewModel
import com.runai.app.ui.components.AiResultCard
import com.runai.app.ui.components.BackHeader
import com.runai.app.ui.components.BgStyle
import com.runai.app.ui.components.OrangeCard
import com.runai.app.ui.components.PrimaryButton
import com.runai.app.ui.components.RunRow
import com.runai.app.ui.components.ScreenColumn
import com.runai.app.ui.components.ScreenHeader
import com.runai.app.ui.components.StatTile
import com.runai.app.ui.components.levelColor
import com.runai.app.ui.goTab
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeLight

@Composable
fun HomeScreen(vm: AppViewModel, nav: NavController) {
    val load = remember(vm.runs) { Calc.loadStats(vm.runs, System.currentTimeMillis()) }
    val streak = remember(vm.runs) { Calc.streak(vm.runs, System.currentTimeMillis()) }
    val totalKm = vm.runs.sumOf { it.distanceM } / 1000.0
    val goal = vm.profile.weeklyGoalKm.coerceAtLeast(1.0)
    val progress = (load.thisWeekKm / goal).toFloat().coerceIn(0f, 1f)

    ScreenColumn(BgStyle.TRACK) {
        ScreenHeader(
            title = if (vm.profile.name.isBlank()) "Ready to run?" else "Hey ${vm.profile.name}!",
            subtitle = "Every kilometre counts."
        )

        OrangeCard {
            Text("This week", fontSize = 13.sp, color = OrangeLight, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                ProgressRing(progress)
                Column {
                    Text("${Fmt.f1(load.thisWeekKm)} km", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text("of ${Fmt.f1(goal)} km weekly goal", color = OrangeLight, fontSize = 13.sp)
                    Text("${load.runsThisWeek} runs so far", fontSize = 14.sp)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Streak", "$streak d", Modifier.weight(1f))
            StatTile("Total", "${Fmt.f1(totalKm)} km", Modifier.weight(1f), 22.sp)
            StatTile("Runs", "${vm.runs.size}", Modifier.weight(1f))
        }

        OrangeCard {
            Text("Training status", fontSize = 13.sp, color = OrangeLight, fontWeight = FontWeight.SemiBold)
            Text(load.headline, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = levelColor(load.level))
            Text(load.advice)
        }

        AiResultCard(
            title = "AI Coach insight",
            result = vm.insight,
            hint = "Get a quick read on your week from your AI coach.",
            actionLabel = "Ask AI Coach",
            onAction = { vm.askInsight() }
        )

        PrimaryButton("Start a run", { nav.goTab("record") }, Modifier.fillMaxWidth(), height = 60.dp)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Recent runs", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (vm.runs.isNotEmpty()) {
                TextButton(onClick = { nav.navigate("history") }) { Text("See all", color = OrangeLight) }
            }
        }
        if (vm.runs.isEmpty()) {
            OrangeCard {
                Text("No runs yet", fontWeight = FontWeight.Bold)
                Text("Tap Start a run. Your first kilometre will be announced out loud.", color = OrangeLight)
            }
        } else {
            vm.runs.take(5).forEach { r -> RunRow(r) { nav.navigate("run/${r.id}") } }
        }
    }
}

@Composable
private fun ProgressRing(progress: Float) {
    Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2f
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(Color(0xFF3A2410), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            if (progress > 0f) {
                drawArc(Orange, -90f, 360f * progress, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Text("${(progress * 100).toInt()}%", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun HistoryScreen(vm: AppViewModel, nav: NavController) {
    ScreenColumn(BgStyle.TRACK) {
        BackHeader("All runs") { nav.popBackStack() }
        if (vm.runs.isEmpty()) {
            OrangeCard { Text("No runs yet.") }
        } else {
            vm.runs.forEach { r -> RunRow(r) { nav.navigate("run/${r.id}") } }
        }
    }
}
