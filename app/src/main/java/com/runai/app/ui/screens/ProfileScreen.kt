package com.runai.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.runai.app.data.UserProfile
import com.runai.app.domain.Options
import com.runai.app.tracking.Announcer
import com.runai.app.ui.AppViewModel
import com.runai.app.ui.components.BgStyle
import com.runai.app.ui.components.ChipRow
import com.runai.app.ui.components.OrangeCard
import com.runai.app.ui.components.OrangeField
import com.runai.app.ui.components.PrimaryButton
import com.runai.app.ui.components.ScreenColumn
import com.runai.app.ui.components.ScreenHeader
import com.runai.app.ui.components.SmallLabel
import com.runai.app.ui.theme.DangerRed
import com.runai.app.ui.theme.GoodGreen
import com.runai.app.ui.theme.Orange
import com.runai.app.ui.theme.OrangeDark
import com.runai.app.ui.theme.OrangeLight

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black, checkedTrackColor = Orange, checkedBorderColor = Orange,
                uncheckedThumbColor = Orange, uncheckedTrackColor = Color(0xFF2A2A2A), uncheckedBorderColor = OrangeDark
            )
        )
    }
}

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val s = vm.store
    val p = vm.profile

    var name by remember { mutableStateOf(p.name) }
    var age by remember { mutableStateOf(p.age.toString()) }
    var weight by remember { mutableStateOf(p.weightKg.toString()) }
    var height by remember { mutableStateOf(p.heightCm.toString()) }
    var male by remember { mutableStateOf(p.male) }
    var level by remember { mutableStateOf(p.level) }
    var goal by remember { mutableStateOf(p.goal) }
    var days by remember { mutableStateOf(p.daysPerWeek.toString()) }
    var weekly by remember { mutableStateOf(p.weeklyGoalKm.toString()) }
    var diet by remember { mutableStateOf(p.diet) }
    var saved by remember { mutableStateOf(false) }

    var announce by remember { mutableStateOf(s.announceKm) }
    var aiVoice by remember { mutableStateOf(s.aiVoice) }
    var voiceLang by remember { mutableStateOf(s.voiceLang) }
    var aiLang by remember { mutableStateOf(s.aiLang) }

    var groq by remember { mutableStateOf(s.groqKey) }
    var orKey by remember { mutableStateOf(s.openRouterKey) }
    var groqModel by remember { mutableStateOf(s.groqModel) }
    var orModel by remember { mutableStateOf(s.openRouterModel) }

    val announcer = remember { Announcer(ctx, s) }
    DisposableEffect(Unit) { onDispose { announcer.shutdown() } }

    ScreenColumn(BgStyle.TRACK) {
        ScreenHeader("Profile", "Your body stats, voice and AI settings")

        OrangeCard {
            Text("About you", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            OrangeField(name, { name = it; saved = false }, "Name")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeField(age, { age = it; saved = false }, "Age", Modifier.weight(1f), KeyboardType.Number)
                OrangeField(weight, { weight = it; saved = false }, "Weight (kg)", Modifier.weight(1f), KeyboardType.Decimal)
                OrangeField(height, { height = it; saved = false }, "Height (cm)", Modifier.weight(1f), KeyboardType.Decimal)
            }
            SmallLabel("Sex (used for calorie formula)")
            ChipRow(listOf("Male", "Female"), if (male) "Male" else "Female") { male = it == "Male"; saved = false }
            SmallLabel("Level")
            ChipRow(Options.levels, level) { level = it; saved = false }
            SmallLabel("Goal")
            ChipRow(Options.goals, goal) { goal = it; saved = false }
            SmallLabel("Run days per week")
            ChipRow(listOf("2", "3", "4", "5", "6"), days) { days = it; saved = false }
            OrangeField(weekly, { weekly = it; saved = false }, "Weekly distance goal (km)", keyboardType = KeyboardType.Decimal)
            SmallLabel("Diet preference")
            ChipRow(Options.diets, diet) { diet = it; saved = false }
            PrimaryButton(if (saved) "Saved" else "Save profile", {
                vm.saveProfile(
                    UserProfile(
                        name = name.trim(),
                        age = age.toIntOrNull()?.coerceIn(10, 100) ?: 25,
                        weightKg = weight.toDoubleOrNull()?.coerceIn(30.0, 250.0) ?: 65.0,
                        heightCm = height.toDoubleOrNull()?.coerceIn(120.0, 230.0) ?: 170.0,
                        male = male, level = level, goal = goal,
                        daysPerWeek = days.toIntOrNull() ?: 3,
                        weeklyGoalKm = weekly.toDoubleOrNull()?.coerceIn(1.0, 300.0) ?: 15.0,
                        diet = diet
                    )
                )
                saved = true
            }, Modifier.fillMaxWidth())
        }

        OrangeCard {
            Text("Voice coach", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            SwitchRow("Announce every kilometre", announce) { announce = it; s.announceKm = it }
            SwitchRow("Add an AI motivation line", aiVoice) { aiVoice = it; s.aiVoice = it }
            SmallLabel("Voice language")
            ChipRow(listOf("Hindi", "English"), voiceLang) { voiceLang = it; s.voiceLang = it }
            PrimaryButton("Test voice", {
                announcer.speak(
                    "शाबाश! आपने 1 किलोमीटर पूरे कर लिए हैं। इस किलोमीटर में 5 मिनट 40 सेकंड लगे।",
                    "Great job! You have completed 1 kilometre. That kilometre took 5 minutes 40 seconds."
                )
            }, Modifier.fillMaxWidth(), outlined = true)
            Text(
                "No Hindi voice? Open phone Settings, search Text-to-speech, choose Google, and install Hindi voice data.",
                fontSize = 12.sp, color = OrangeLight
            )
        }

        OrangeCard {
            Text("AI settings", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "Paste a free key from console.groq.com (API Keys) and/or openrouter.ai (Keys). RunAI tries Groq first, then OpenRouter. Keys stay only on this phone.",
                fontSize = 13.sp, color = OrangeLight
            )
            OrangeField(groq, { groq = it; s.groqKey = it }, "Groq API key", password = true)
            OrangeField(orKey, { orKey = it; s.openRouterKey = it }, "OpenRouter API key", password = true)
            OrangeField(groqModel, { groqModel = it; s.groqModel = it }, "Groq model")
            OrangeField(orModel, { orModel = it; s.openRouterModel = it }, "OpenRouter model (use a :free model)")
            SmallLabel("Language of written AI replies")
            ChipRow(listOf("English", "Hindi"), aiLang) { aiLang = it; s.aiLang = it }
            PrimaryButton("Test AI connection", { vm.testAi() }, Modifier.fillMaxWidth(), enabled = !vm.aiTest.loading)
            when {
                vm.aiTest.loading -> Text("Testing...", color = OrangeLight)
                vm.aiTest.error.isNotBlank() -> Text(vm.aiTest.error, color = DangerRed, fontSize = 13.sp)
                vm.aiTest.text.isNotBlank() -> Text("Connected: ${vm.aiTest.text}", color = GoodGreen, fontWeight = FontWeight.SemiBold)
            }
        }

        Text(
            "RunAI gives general fitness and nutrition guidance. It is not medical advice.",
            fontSize = 12.sp, color = OrangeLight
        )
    }
}
