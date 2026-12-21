package com.runai.app.domain

import com.runai.app.data.RunRecord
import com.runai.app.data.UserProfile
import kotlin.math.roundToInt

object Prompts {
    private fun langRule(lang: String): String =
        if (lang == "Hindi")
            "Reply in simple Hindi written in Devanagari script. Keep numbers as digits and units as 'km'."
        else
            "Reply in clear, simple English."

    fun profileLine(p: UserProfile): String =
        "name=${p.name.ifBlank { "runner" }}, age=${p.age}, sex=${if (p.male) "male" else "female"}, " +
            "weight=${Fmt.f1(p.weightKg)} kg, height=${p.heightCm.roundToInt()} cm, level=${p.level}, " +
            "goal=${p.goal}, run days per week=${p.daysPerWeek}, diet=${p.diet}"

    fun loadLine(l: LoadStats): String =
        "this week ${Fmt.f1(l.thisWeekKm)} km (${l.runsThisWeek} runs), last week ${Fmt.f1(l.lastWeekKm)} km, " +
            "average of previous 4 weeks ${Fmt.f1(l.avgPrev4Km)} km, longest run ${Fmt.f1(l.longestRunKm)} km, " +
            "load ratio (last 7 days vs previous 4-week average) ${l.acwr?.let { Fmt.f("%.2f", it) } ?: "not enough history"}, " +
            "status=${l.headline}, average pace ${Fmt.pace(l.avgPaceSec)} /km"

    fun system(p: UserProfile, l: LoadStats, lang: String): String = """
You are RunAI Coach, a friendly and practical running, fitness and nutrition coach inside a mobile running app. You discuss training, pacing, recovery, injuries (general guidance only) and diet.

RULES
- Use only the numbers given here. Never invent statistics about the user's runs.
- You are not a doctor. Never diagnose. If symptoms include swelling, pain at night or at rest, inability to bear weight, numbness or tingling, a sudden sharp pain or pop, or pain lasting more than 2 weeks, tell the user to see a doctor or physiotherapist.
- Never recommend crash diets or eating below safe minimums.
- Keep answers short: small paragraphs and "- " bullet points. No tables. Use **bold** for key points.
- ${langRule(lang)}

USER PROFILE: ${profileLine(p)}
TRAINING STATS (calculated by the app): ${loadLine(l)}
""".trimIndent()

    fun runAnalysis(run: RunRecord, all: List<RunRecord>): String {
        val splits = run.splits.joinToString(", ") { "km${it.km}=${Fmt.pace(it.seconds.toDouble())}" }
        val fade = Calc.fadePercent(run.splits) ?: "n/a"
        val prev = all.filter { it.startTime < run.startTime }.take(5)
        val prevLine = if (prev.isEmpty()) "no earlier runs"
        else prev.joinToString("; ") { "${Fmt.km(it.distanceM)} km at ${Fmt.pace(it.avgPaceSecPerKm)}/km" }
        return """
Analyze the run I just finished.
Distance: ${Fmt.km(run.distanceM)} km. Time: ${Fmt.duration(run.durationSec)}. Average pace: ${Fmt.pace(run.avgPaceSecPerKm)} /km.
Km splits (pace per km): ${splits.ifBlank { "none, run was under 1 km" }}
Pace change, first half vs second half: $fade
My earlier runs: $prevLine
Give: 1) a one-line verdict, 2) pacing analysis, 3) what to do in my next run, 4) one recovery tip. Maximum 140 words.
""".trimIndent()
    }

    fun insight(): String =
        "Give me a 2-sentence insight about my training this week and one clear next action. Maximum 50 words."

    fun loadQuestion(l: LoadStats): String = """
Based on my numbers, is my current training load safe? Should I run more, less or the same next week? Give a simple 7-day outline and aim for about ${Fmt.f1(l.nextWeekTargetKm)} km next week. Maximum 160 words.
""".trimIndent()

    fun trainingPlan(goal: String, level: String, days: Int, weeks: Int, l: LoadStats): String = """
Create a $weeks-week running plan.
Goal: $goal. Level: $level. Running days per week: $days.
My recent load (calculated by the app): ${loadLine(l)}.
HARD LIMITS: Week 1 total distance must not exceed ${Fmt.f1(l.nextWeekTargetKm)} km. Increase weekly distance by at most 10% per week. Every 4th week is a recovery week (about 20% less). Include rest days and one strength or mobility session per week.
FORMAT: For each week a heading like "## Week 1 (total 12 km)", then one bullet per day Monday to Sunday such as "- Mon: Easy run 4 km" or "- Tue: Rest". Maximum 10 words per bullet. End with 3 short tips.
""".trimIndent()

    fun dietPlan(c: CalorieTarget, p: UserProfile, diet: String): String = """
Make a 1-day sample meal plan for me. Diet preference: $diet. Cuisine: Indian, everyday budget-friendly foods.
Daily targets (calculated by the app): ${c.kcal} kcal, protein ${c.proteinG} g, carbs ${c.carbsG} g, fat ${c.fatG} g. Goal: ${p.goal}. I run ${p.daysPerWeek} days per week.
Include breakfast, mid-morning, lunch, evening snack, dinner, plus a pre-run snack and a post-run recovery option. Give approximate kcal and protein for each meal and keep the total within 100 kcal of the target. Then give 3 easy food swaps and one hydration tip. End with one line saying this is general guidance, not medical advice.
""".trimIndent()

    fun injury(area: String, severity: Int, duration: String, flags: List<String>, t: Triage): String = """
I have pain. Area: $area. Pain level: $severity/10. Duration: $duration. Warning signs ticked: ${if (flags.isEmpty()) "none" else flags.joinToString(", ")}.
The app's safety check says: ${t.title}.
${if (t.level == TriageLevel.URGENT || t.level == TriageLevel.DOCTOR)
    "Do NOT suggest returning to running. Clearly tell me to see a doctor or physiotherapist, what to tell them, and safe things to do until then."
else
    "Give general guidance only: common causes (not a diagnosis), what to do for the next 3 to 7 days, simple mobility and strengthening ideas, and clear criteria for when I can resume running and when I must see a doctor."}
Maximum 170 words.
""".trimIndent()
}
