package com.runai.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.runai.app.domain.Calc
import com.runai.app.domain.Fmt
import com.runai.app.domain.Options
import com.runai.app.domain.TriageLevel
import com.runai.app.ui.AppViewModel
import com.runai.app.ui.components.AiResultCard
import com.runai.app.ui.components.BgStyle
import com.runai.app.ui.components.CheckRow
import com.runai.app.ui.components.ChipRow
import com.runai.app.ui.components.OrangeCard
import com.runai.app.ui.components.PrimaryButton
import com.runai.app.ui.components.ScreenColumn
import com.runai.app.ui.components.ScreenHeader
import com.runai.app.ui.components.SmallLabel
import com.runai.app.ui.components.StatTile
import com.runai.app.ui.components.levelColor
import com.runai.app.ui.goTab
import com.runai.app.ui.theme.DangerRed
import com.runai.app.ui.theme.GoodGreen
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeDark
import com.runai.app.ui.theme.OrangeLight
import com.runai.app.ui.theme.WarnAmber
import kotlin.math.roundToInt

@Composable
fun PlanScreen(vm: AppViewModel, nav: NavController) {
    var tab by remember { mutableStateOf("Load") }
    ScreenColumn(BgStyle.TRACK) {
        ScreenHeader("Plan", "Load check, training, diet and injuries")
        ChipRow(listOf("Load", "Training", "Diet", "Injury"), tab) { tab = it }
        when (tab) {
            "Load" -> LoadTab(vm)
            "Training" -> TrainingTab(vm)
            "Diet" -> DietTab(vm, nav)
            else -> InjuryTab(vm)
        }
    }
}

@Composable
private fun LoadTab(vm: AppViewModel) {
    val l = remember(vm.runs) { Calc.loadStats(vm.runs, System.currentTimeMillis()) }
    OrangeCard {
        Text("Load status", fontSize = 13.sp, color = OrangeLight, fontWeight = FontWeight.SemiBold)
        Text(l.headline, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = levelColor(l.level))
        Text(l.advice)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile("This week", "${Fmt.f1(l.thisWeekKm)} km", Modifier.weight(1f), 22.sp)
        StatTile("Last week", "${Fmt.f1(l.lastWeekKm)} km", Modifier.weight(1f), 22.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile("Load ratio", l.acwr?.let { Fmt.f("%.2f", it) } ?: "--", Modifier.weight(1f), 22.sp)
        StatTile("Next week target", "${Fmt.f1(l.nextWeekTargetKm)} km", Modifier.weight(1f), 22.sp)
    }
    Text(
        "These numbers are calculated on your phone. Load ratio compares your last 7 days with your average week over the 4 weeks before. 0.8 to 1.3 is the sweet spot.",
        fontSize = 12.sp, color = OrangeLight
    )
    AiResultCard(
        title = "Is my training safe?",
        result = vm.loadAdvice,
        hint = "Ask the AI coach to explain these numbers and plan your next 7 days.",
        actionLabel = "Analyse with AI",
        onAction = { vm.askLoad() }
    )
}

@Composable
private fun TrainingTab(vm: AppViewModel) {
    val p = vm.profile
    var goal by remember { mutableStateOf(p.goal) }
    var level by remember { mutableStateOf(p.level) }
    var days by remember { mutableStateOf(p.daysPerWeek.coerceIn(2, 6).toString()) }
    var weeks by remember { mutableStateOf("6") }
    OrangeCard {
        Text("Build your plan", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        SmallLabel("Goal")
        ChipRow(Options.goals, goal) { goal = it }
        SmallLabel("Level")
        ChipRow(Options.levels, level) { level = it }
        SmallLabel("Run days per week")
        ChipRow(listOf("2", "3", "4", "5", "6"), days) { days = it }
        SmallLabel("Plan length (weeks)")
        ChipRow(listOf("4", "6", "8"), weeks) { weeks = it }
        PrimaryButton(
            "Generate plan",
            { vm.generatePlan(goal, level, days.toInt(), weeks.toInt()) },
            Modifier.fillMaxWidth(), enabled = !vm.trainingPlan.loading
        )
    }
    AiResultCard(
        title = "Your training plan",
        result = vm.trainingPlan,
        hint = "Your plan will appear here. Weekly distance is capped using your real running history."
    )
}

@Composable
private fun DietTab(vm: AppViewModel, nav: NavController) {
    val p = vm.profile
    val c = remember(p) { Calc.calories(p) }
    var diet by remember { mutableStateOf(p.diet) }
    OrangeCard {
        Text("Your daily target", fontSize = 13.sp, color = OrangeLight, fontWeight = FontWeight.SemiBold)
        Text("${c.kcal} kcal", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
        Text("Maintenance ${c.tdee} kcal, resting ${c.bmr} kcal", color = OrangeLight, fontSize = 13.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile("Protein", "${c.proteinG} g", Modifier.weight(1f), 22.sp)
        StatTile("Carbs", "${c.carbsG} g", Modifier.weight(1f), 22.sp)
        StatTile("Fat", "${c.fatG} g", Modifier.weight(1f), 22.sp)
    }
    Text(c.note, fontSize = 12.sp, color = OrangeLight)
    TextButton(onClick = { nav.goTab("profile") }) {
        Text("Update weight, height and goal in Profile", color = OrangeLight)
    }
    OrangeCard {
        SmallLabel("Diet preference")
        ChipRow(Options.diets, diet) { diet = it }
        PrimaryButton(
            "Generate Indian meal plan", { vm.generateDiet(diet) },
            Modifier.fillMaxWidth(), enabled = !vm.dietPlan.loading
        )
    }
    AiResultCard(
        title = "Your meal plan",
        result = vm.dietPlan,
        hint = "Your one-day meal plan will appear here, matched to your calories and macros."
    )
}

private val redFlagOptions = listOf(
    "Swelling or bruising",
    "Pain at night or at rest",
    "Cannot put weight on it",
    "Numbness or tingling",
    "Sudden sharp pain or a pop"
)

@Composable
private fun InjuryTab(vm: AppViewModel) {
    var area by remember { mutableStateOf("Knee") }
    var severity by remember { mutableStateOf(3f) }
    var duration by remember { mutableStateOf("Under 3 days") }
    val flags = remember { mutableStateListOf<String>() }
    val sev = severity.roundToInt()
    val t = Calc.triage(sev, duration, flags.toList())
    val tColor = when (t.level) {
        TriageLevel.URGENT, TriageLevel.DOCTOR -> DangerRed
        TriageLevel.REST -> WarnAmber
        TriageLevel.MANAGE -> GoodGreen
    }

    OrangeCard {
        Text("Where does it hurt?", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        ChipRow(listOf("Knee", "Shin", "Ankle or foot", "Calf", "Hamstring", "Hip", "Lower back", "Other"), area) { area = it }
        SmallLabel("Pain level: $sev / 10")
        Slider(
            value = severity, onValueChange = { severity = it }, valueRange = 1f..10f, steps = 8,
            colors = SliderDefaults.colors(
                thumbColor = Orange, activeTrackColor = Orange, inactiveTrackColor = Color(0xFF4A2A10),
                activeTickColor = Color.Black, inactiveTickColor = OrangeDark
            )
        )
        SmallLabel("How long?")
        ChipRow(listOf("Under 3 days", "3 to 14 days", "Over 2 weeks"), duration) { duration = it }
        SmallLabel("Any of these?")
        redFlagOptions.forEach { f ->
            CheckRow(f, f in flags) { on -> if (on) flags.add(f) else flags.remove(f) }
        }
    }

    OrangeCard {
        Text("Safety check", fontSize = 13.sp, color = OrangeLight, fontWeight = FontWeight.SemiBold)
        Text(t.title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = tColor)
        Text(t.message)
        PrimaryButton(
            "Get AI guidance",
            { vm.checkInjury(area, sev, duration, flags.toList(), t) },
            Modifier.fillMaxWidth(), enabled = !vm.injuryAdvice.loading
        )
    }
    AiResultCard(
        title = "AI guidance",
        result = vm.injuryAdvice,
        hint = "General guidance appears here. It is not a diagnosis."
    )
    Text(
        "RunAI gives general information only. It cannot diagnose an injury. If you are worried, see a doctor or physiotherapist.",
        fontSize = 12.sp, color = OrangeLight
    )
}
