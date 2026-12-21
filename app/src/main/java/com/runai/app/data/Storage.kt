package com.runai.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Simple on-device storage: runs as a JSON file, settings in SharedPreferences. */
class Storage(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("runai_prefs", Context.MODE_PRIVATE)
    private val runsFile: File get() = File(app.filesDir, "runs.json")

    companion object {
        private val lock = Any()
    }

    // ---------- Runs ----------
    fun loadRuns(): List<RunRecord> {
        synchronized(lock) {
            if (!runsFile.exists()) return emptyList()
            return try {
                val arr = JSONArray(runsFile.readText())
                (0 until arr.length())
                    .map { runFromJson(arr.getJSONObject(it)) }
                    .sortedByDescending { it.startTime }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    fun addRun(run: RunRecord) {
        synchronized(lock) {
            val list = loadRuns().toMutableList()
            list.add(run)
            writeRuns(list)
        }
    }

    fun deleteRun(id: Long) {
        synchronized(lock) { writeRuns(loadRuns().filter { it.id != id }) }
    }

    fun setRunSummary(id: Long, text: String) {
        synchronized(lock) {
            writeRuns(loadRuns().map { if (it.id == id) it.copy(aiSummary = text) else it })
        }
    }

    private fun writeRuns(list: List<RunRecord>) {
        val arr = JSONArray()
        list.forEach { arr.put(runToJson(it)) }
        val tmp = File(app.filesDir, "runs.json.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(runsFile)) {
            runsFile.writeText(arr.toString())
            tmp.delete()
        }
    }

    private fun runToJson(r: RunRecord): JSONObject {
        val pts = JSONArray()
        r.points.forEach { pts.put(JSONArray().put(it.lat).put(it.lon).put(it.time).put(it.acc.toDouble())) }
        val sp = JSONArray()
        r.splits.forEach { sp.put(JSONArray().put(it.km).put(it.seconds)) }
        return JSONObject()
            .put("id", r.id)
            .put("start", r.startTime)
            .put("dur", r.durationSec)
            .put("dist", r.distanceM)
            .put("pts", pts)
            .put("splits", sp)
            .put("ai", r.aiSummary)
    }

    private fun runFromJson(o: JSONObject): RunRecord {
        val pa = o.getJSONArray("pts")
        val pts = (0 until pa.length()).map {
            val p = pa.getJSONArray(it)
            TrackPoint(p.getDouble(0), p.getDouble(1), p.getLong(2), p.getDouble(3).toFloat())
        }
        val sa = o.getJSONArray("splits")
        val splits = (0 until sa.length()).map {
            val s = sa.getJSONArray(it)
            Split(s.getInt(0), s.getInt(1))
        }
        return RunRecord(
            id = o.getLong("id"),
            startTime = o.getLong("start"),
            durationSec = o.getInt("dur"),
            distanceM = o.getDouble("dist"),
            points = pts,
            splits = splits,
            aiSummary = o.optString("ai", "")
        )
    }

    // ---------- Profile ----------
    fun loadProfile(): UserProfile {
        val d = UserProfile()
        return UserProfile(
            name = prefs.getString("p_name", d.name) ?: d.name,
            age = prefs.getInt("p_age", d.age),
            weightKg = prefs.getFloat("p_weight", d.weightKg.toFloat()).toDouble(),
            heightCm = prefs.getFloat("p_height", d.heightCm.toFloat()).toDouble(),
            male = prefs.getBoolean("p_male", d.male),
            level = prefs.getString("p_level", d.level) ?: d.level,
            goal = prefs.getString("p_goal", d.goal) ?: d.goal,
            daysPerWeek = prefs.getInt("p_days", d.daysPerWeek),
            weeklyGoalKm = prefs.getFloat("p_weekly", d.weeklyGoalKm.toFloat()).toDouble(),
            diet = prefs.getString("p_diet", d.diet) ?: d.diet
        )
    }

    fun saveProfile(p: UserProfile) {
        prefs.edit()
            .putString("p_name", p.name)
            .putInt("p_age", p.age)
            .putFloat("p_weight", p.weightKg.toFloat())
            .putFloat("p_height", p.heightCm.toFloat())
            .putBoolean("p_male", p.male)
            .putString("p_level", p.level)
            .putString("p_goal", p.goal)
            .putInt("p_days", p.daysPerWeek)
            .putFloat("p_weekly", p.weeklyGoalKm.toFloat())
            .putString("p_diet", p.diet)
            .apply()
    }

    // ---------- Settings ----------
    var groqKey: String
        get() = prefs.getString("groq_key", "") ?: ""
        set(v) = prefs.edit().putString("groq_key", v.trim()).apply()

    var openRouterKey: String
        get() = prefs.getString("or_key", "") ?: ""
        set(v) = prefs.edit().putString("or_key", v.trim()).apply()

    var groqModel: String
        get() = prefs.getString("groq_model", "llama-3.3-70b-versatile") ?: "llama-3.3-70b-versatile"
        set(v) = prefs.edit().putString("groq_model", v.trim()).apply()

    var openRouterModel: String
        get() = prefs.getString("or_model", "meta-llama/llama-3.3-70b-instruct:free")
            ?: "meta-llama/llama-3.3-70b-instruct:free"
        set(v) = prefs.edit().putString("or_model", v.trim()).apply()

    /** "Hindi" or "English" - language of the spoken kilometre announcements. */
    var voiceLang: String
        get() = prefs.getString("voice_lang", "Hindi") ?: "Hindi"
        set(v) = prefs.edit().putString("voice_lang", v).apply()

    var announceKm: Boolean
        get() = prefs.getBoolean("announce_km", true)
        set(v) = prefs.edit().putBoolean("announce_km", v).apply()

    var aiVoice: Boolean
        get() = prefs.getBoolean("ai_voice", true)
        set(v) = prefs.edit().putBoolean("ai_voice", v).apply()

    /** "English" or "Hindi" - language of written AI replies. */
    var aiLang: String
        get() = prefs.getString("ai_lang", "English") ?: "English"
        set(v) = prefs.edit().putString("ai_lang", v).apply()

    var hindiAvailable: Boolean
        get() = prefs.getBoolean("hindi_ok", true)
        set(v) = prefs.edit().putBoolean("hindi_ok", v).apply()

    var trainingPlan: String
        get() = prefs.getString("plan_training", "") ?: ""
        set(v) = prefs.edit().putString("plan_training", v).apply()

    var dietPlan: String
        get() = prefs.getString("plan_diet", "") ?: ""
        set(v) = prefs.edit().putString("plan_diet", v).apply()

    fun hasAnyKey(): Boolean = groqKey.isNotBlank() || openRouterKey.isNotBlank()
}
