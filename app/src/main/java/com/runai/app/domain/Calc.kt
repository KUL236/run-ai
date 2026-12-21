package com.runai.app.domain

import com.runai.app.data.RunRecord
import com.runai.app.data.Split
import com.runai.app.data.UserProfile
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

object Options {
    val goals = listOf("Lose weight", "General fitness", "5K", "10K", "Half marathon")
    val levels = listOf("Beginner", "Intermediate", "Advanced")
    val diets = listOf("Vegetarian", "Eggetarian", "Non-vegetarian", "Vegan")
}

object Fmt {
    fun f(pattern: String, vararg args: Any?): String = String.format(Locale.US, pattern, *args)
    fun f1(v: Double): String = f("%.1f", v)
    fun km(meters: Double): String = f("%.2f", meters / 1000.0)

    fun pace(sec: Double?): String {
        if (sec == null || sec.isNaN() || sec.isInfinite() || sec <= 0.0 || sec >= 3600.0) return "--:--"
        val s = sec.roundToInt()
        return f("%d:%02d", s / 60, s % 60)
    }

    fun duration(sec: Int): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) f("%d:%02d:%02d", h, m, s) else f("%02d:%02d", m, s)
    }

    fun date(ts: Long): String =
        SimpleDateFormat("EEE, d MMM  HH:mm", Locale.getDefault()).format(Date(ts))
}

enum class LoadLevel { NO_DATA, LOW, OK, CAUTION, HIGH }

data class LoadStats(
    val thisWeekKm: Double,
    val lastWeekKm: Double,
    val avgPrev4Km: Double,
    val acwr: Double?,
    val longestRunKm: Double,
    val runsThisWeek: Int,
    val avgPaceSec: Double?,
    val level: LoadLevel,
    val headline: String,
    val advice: String,
    val nextWeekTargetKm: Double
)

data class CalorieTarget(
    val bmr: Int,
    val tdee: Int,
    val kcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val note: String
)

enum class TriageLevel { URGENT, DOCTOR, REST, MANAGE }

data class Triage(val level: TriageLevel, val title: String, val message: String)

object Calc {
    private const val DAY = 86_400_000L

    fun startOfWeek(now: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        val sinceMonday = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday = 0
        c.add(Calendar.DAY_OF_YEAR, -sinceMonday)
        return c.timeInMillis
    }

    fun loadStats(runs: List<RunRecord>, now: Long): LoadStats {
        val ws = startOfWeek(now)
        fun kmBetween(from: Long, to: Long): Double =
            runs.filter { it.startTime in from until to }.sumOf { it.distanceM } / 1000.0

        val thisWeek = kmBetween(ws, now + 1)
        val lastWeek = kmBetween(ws - 7 * DAY, ws)
        val prev4 = (1..4).map { kmBetween(ws - it * 7 * DAY, ws - (it - 1) * 7 * DAY) }
        val avgPrev4 = prev4.average()
        val acute = kmBetween(now - 7 * DAY, now + 1)
        val chronic = kmBetween(now - 35 * DAY, now - 7 * DAY) / 4.0
        val acwr = if (chronic >= 1.0) acute / chronic else null
        val rampTooFast = lastWeek > 1.0 && thisWeek > lastWeek * 1.10
        val longest = (runs.maxOfOrNull { it.distanceM } ?: 0.0) / 1000.0
        val runsThisWeek = runs.count { it.startTime >= ws }

        val recent = runs.filter { it.startTime >= now - 28 * DAY && it.distanceM >= 100.0 }
        val recentKm = recent.sumOf { it.distanceM } / 1000.0
        val avgPace = if (recentKm > 0.5) recent.sumOf { it.durationSec }.toDouble() / recentKm else null

        val level = when {
            runs.isEmpty() -> LoadLevel.NO_DATA
            acwr != null && acwr > 1.5 -> LoadLevel.HIGH
            (acwr != null && acwr > 1.3) || rampTooFast -> LoadLevel.CAUTION
            acwr != null && acwr < 0.8 -> LoadLevel.LOW
            else -> LoadLevel.OK
        }
        val base = max(thisWeek, lastWeek)
        val target = when {
            level == LoadLevel.NO_DATA || base < 1.0 -> 6.0
            level == LoadLevel.HIGH -> base * 0.8
            level == LoadLevel.CAUTION -> base
            else -> base * 1.10
        }
        val targetRounded = Math.round(target * 10.0) / 10.0

        val (headline, advice) = when (level) {
            LoadLevel.NO_DATA -> "No runs yet" to
                "Record your first run. Start with easy 2 to 3 km runs, three days a week."
            LoadLevel.HIGH -> "Danger zone" to
                "Your last 7 days are much heavier than your usual weeks. Take an easy or rest day and cut next week by about 20%."
            LoadLevel.CAUTION -> "Go easy" to
                "You are ramping up fast. Keep the next runs easy and do not add distance this week."
            LoadLevel.LOW -> "Under-training" to
                "Your recent load is lower than usual. Add one easy run or a few extra km, slowly."
            LoadLevel.OK -> "Sweet spot" to
                "Your load is balanced. You can increase weekly distance by up to 10%."
        }
        return LoadStats(
            thisWeekKm = thisWeek, lastWeekKm = lastWeek, avgPrev4Km = avgPrev4, acwr = acwr,
            longestRunKm = longest, runsThisWeek = runsThisWeek, avgPaceSec = avgPace,
            level = level, headline = headline, advice = advice, nextWeekTargetKm = targetRounded
        )
    }

    fun streak(runs: List<RunRecord>, now: Long): Int {
        fun dayKey(ts: Long): Long = (ts + TimeZone.getDefault().getOffset(ts)) / DAY
        val days = runs.map { dayKey(it.startTime) }.toSet()
        var d = dayKey(now)
        if (d !in days) d -= 1
        var n = 0
        while (d in days) {
            n++
            d--
        }
        return n
    }

    /** Describes whether the runner slowed down or sped up in the second half. */
    fun fadePercent(splits: List<Split>): String? {
        if (splits.size < 2) return null
        val half = splits.size / 2
        val first = splits.take(half).map { it.seconds }.average()
        val second = splits.takeLast(half).map { it.seconds }.average()
        val pct = (second - first) / first * 100.0
        return when {
            pct > 3.0 -> "second half ${Fmt.f1(pct)}% slower (fading)"
            pct < -3.0 -> "second half ${Fmt.f1(-pct)}% faster (negative split)"
            else -> "even pacing"
        }
    }

    /** Mifflin-St Jeor BMR + activity factor. Numbers are computed here, AI only explains them. */
    fun calories(p: UserProfile): CalorieTarget {
        val bmr = 10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + (if (p.male) 5 else -161)
        val factor = when {
            p.daysPerWeek <= 3 -> 1.375
            p.daysPerWeek <= 5 -> 1.55
            else -> 1.725
        }
        val tdee = bmr * factor
        val lose = p.goal == "Lose weight"
        val floor = max(bmr, if (p.male) 1500.0 else 1200.0)
        val kcal = max(if (lose) tdee * 0.85 else tdee, floor)
        val protein = p.weightKg * (if (lose) 1.8 else 1.6)
        val fat = kcal * 0.25 / 9.0
        val carbs = max(0.0, (kcal - protein * 4 - fat * 9) / 4.0)
        val note = if (p.age < 18)
            "You are under 18. Please plan nutrition with a doctor or dietitian."
        else
            "Estimates only. If you have a medical condition, are pregnant or have had disordered eating, talk to a doctor or dietitian first."
        return CalorieTarget(
            bmr = bmr.roundToInt(), tdee = tdee.roundToInt(), kcal = kcal.roundToInt(),
            proteinG = protein.roundToInt(), fatG = fat.roundToInt(), carbsG = carbs.roundToInt(), note = note
        )
    }

    fun triage(severity: Int, duration: String, redFlags: List<String>): Triage = when {
        redFlags.isNotEmpty() -> Triage(
            TriageLevel.URGENT, "See a doctor or physiotherapist",
            "You ticked warning signs (${redFlags.joinToString(", ").lowercase()}). Stop running until a professional checks it."
        )
        severity >= 7 -> Triage(
            TriageLevel.DOCTOR, "Get it checked soon",
            "Pain this strong should be assessed by a doctor or physio. Do not run on it."
        )
        duration == "Over 2 weeks" && severity >= 3 -> Triage(
            TriageLevel.DOCTOR, "Persistent pain: get it checked",
            "Pain that lasts more than 2 weeks needs a professional opinion."
        )
        severity >= 4 -> Triage(
            TriageLevel.REST, "Rest and reduce load",
            "Skip hard runs for a few days. Walking or cycling is fine if it is pain-free. If it is not better in 3 to 5 days, see a physio."
        )
        else -> Triage(
            TriageLevel.MANAGE, "Mild: manage it carefully",
            "Short easy runs are okay only if pain stays at 3/10 or less and does not get worse during or after the run."
        )
    }
}
