package com.runai.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.runai.app.ai.AiClient
import com.runai.app.data.AiResult
import com.runai.app.data.ChatMsg
import com.runai.app.data.RunRecord
import com.runai.app.data.Storage
import com.runai.app.data.UserProfile
import com.runai.app.domain.Calc
import com.runai.app.domain.LoadStats
import com.runai.app.domain.Prompts
import com.runai.app.domain.Triage
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val store = Storage(app)

    var runs by mutableStateOf(store.loadRuns())
        private set
    var profile by mutableStateOf(store.loadProfile())
        private set

    var insight by mutableStateOf(AiResult())
        private set
    var loadAdvice by mutableStateOf(AiResult())
        private set
    var trainingPlan by mutableStateOf(AiResult(text = store.trainingPlan))
        private set
    var dietPlan by mutableStateOf(AiResult(text = store.dietPlan))
        private set
    var injuryAdvice by mutableStateOf(AiResult())
        private set
    var aiTest by mutableStateOf(AiResult())
        private set
    var runAi by mutableStateOf<Map<Long, AiResult>>(emptyMap())
        private set

    val chat = mutableStateListOf<ChatMsg>()
    var chatBusy by mutableStateOf(false)
        private set

    // ------------------------------------------------------------ helpers
    private fun load(): LoadStats = Calc.loadStats(runs, System.currentTimeMillis())
    private fun system(): String = Prompts.system(profile, load(), store.aiLang)

    private fun friendly(e: Throwable): String {
        val m = e.message ?: "Unknown error"
        return if (m.startsWith("No API key")) m
        else "Could not get a reply from the AI service. Check your internet connection and the API keys in Profile.\n\nDetails:\n$m"
    }

    private fun launchAi(
        system: String,
        user: String,
        maxTokens: Int,
        set: (AiResult) -> Unit,
        onOk: (String) -> Unit = {}
    ) {
        set(AiResult(loading = true))
        viewModelScope.launch {
            val r = AiClient.chat(store, system, listOf("user" to user), maxTokens)
            r.onSuccess {
                set(AiResult(text = it))
                onOk(it)
            }
            r.onFailure { set(AiResult(error = friendly(it))) }
        }
    }

    // ------------------------------------------------------------ data
    fun refreshRuns() {
        runs = store.loadRuns()
    }

    fun saveProfile(p: UserProfile) {
        store.saveProfile(p)
        profile = p
    }

    fun deleteRun(id: Long) {
        store.deleteRun(id)
        refreshRuns()
    }

    fun onRunFinished(run: RunRecord) {
        refreshRuns()
        if (store.hasAnyKey()) analyzeRun(run.id)
    }

    // ------------------------------------------------------------ AI features
    fun analyzeRun(id: Long) {
        val run = runs.firstOrNull { it.id == id } ?: return
        launchAi(system(), Prompts.runAnalysis(run, runs), 600, { runAi = runAi + (id to it) }) { text ->
            store.setRunSummary(id, text)
            refreshRuns()
        }
    }

    fun askInsight() {
        launchAi(system(), Prompts.insight(), 150, { insight = it })
    }

    fun askLoad() {
        launchAi(system(), Prompts.loadQuestion(load()), 500, { loadAdvice = it })
    }

    fun generatePlan(goal: String, level: String, days: Int, weeks: Int) {
        launchAi(system(), Prompts.trainingPlan(goal, level, days, weeks, load()), 2200, { trainingPlan = it }) {
            store.trainingPlan = it
        }
    }

    fun generateDiet(diet: String) {
        val c = Calc.calories(profile)
        launchAi(system(), Prompts.dietPlan(c, profile, diet), 1200, { dietPlan = it }) {
            store.dietPlan = it
        }
    }

    fun checkInjury(area: String, severity: Int, duration: String, flags: List<String>, t: Triage) {
        launchAi(system(), Prompts.injury(area, severity, duration, flags, t), 600, { injuryAdvice = it })
    }

    fun testAi() {
        launchAi("You are a connection test.", "Reply with exactly: AI connection OK", 20, { aiTest = it })
    }

    fun sendChat(text: String) {
        val t = text.trim()
        if (t.isEmpty() || chatBusy) return
        chat.add(ChatMsg(true, t))
        chatBusy = true
        val history = chat.filter { !it.isError }
            .takeLast(12)
            .map { (if (it.fromUser) "user" else "assistant") to it.text }
            .dropWhile { it.first == "assistant" }
        viewModelScope.launch {
            val r = AiClient.chat(store, system(), history, 700)
            r.onSuccess { chat.add(ChatMsg(false, it)) }
            r.onFailure { chat.add(ChatMsg(false, friendly(it), isError = true)) }
            chatBusy = false
        }
    }
}
