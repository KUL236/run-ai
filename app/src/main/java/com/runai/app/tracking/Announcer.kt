package com.runai.app.tracking

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import com.runai.app.data.Storage
import java.util.Locale

/** Text-to-speech wrapper. Speaks Hindi (if the voice is installed) or English. */
class Announcer(context: Context, private val store: Storage) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var hindiOk = false
    private var pending: Triple<String, String, Boolean>? = null

    val voiceIsHindi: Boolean get() = store.voiceLang == "Hindi" && hindiOk

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val t = tts
                if (t != null) {
                    hindiOk = t.isLanguageAvailable(Locale("hi", "IN")) >= TextToSpeech.LANG_AVAILABLE
                    store.hindiAvailable = hindiOk
                    t.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    ready = true
                    pending?.let { doSpeak(it.first, it.second, it.third) }
                    pending = null
                }
            }
        }
    }

    fun speak(hi: String, en: String, queue: Boolean = false) {
        if (!ready) {
            pending = Triple(hi, en, queue)
            return
        }
        doSpeak(hi, en, queue)
    }

    /** Speak a single text already written in the right language (used for AI lines). */
    fun speakText(text: String, queue: Boolean = true) {
        if (!ready) return
        doSpeak(text, text, queue)
    }

    private fun doSpeak(hi: String, en: String, queue: Boolean) {
        val t = tts ?: return
        val hindi = voiceIsHindi
        t.setLanguage(if (hindi) Locale("hi", "IN") else Locale.ENGLISH)
        t.speak(
            if (hindi) hi else en,
            if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH,
            null,
            "u" + System.nanoTime()
        )
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}

object Phrases {
    private fun hiDur(sec: Int): String {
        val m = sec / 60
        val s = sec % 60
        return if (m > 0) "$m मिनट $s सेकंड" else "$s सेकंड"
    }

    private fun enDur(sec: Int): String {
        val m = sec / 60
        val s = sec % 60
        return if (m > 0) "$m minutes $s seconds" else "$s seconds"
    }

    const val startHi = "दौड़ शुरू हो गई है। अपनी रफ़्तार पर ध्यान दें और सुरक्षित रहें।"
    const val startEn = "Run started. Keep a steady pace and stay safe."
    const val pauseHi = "दौड़ रोक दी गई है।"
    const val pauseEn = "Run paused."
    const val resumeHi = "दौड़ फिर से शुरू हो गई है।"
    const val resumeEn = "Run resumed."
    const val shortHi = "दौड़ बहुत छोटी थी, इसलिए सेव नहीं की गई।"
    const val shortEn = "The run was too short, so it was not saved."

    fun kmHi(km: Int, splitSec: Int, totalSec: Int, faster: Boolean?): String {
        val tip = when (faster) {
            true -> "पिछले किलोमीटर से तेज़ रहे, बहुत बढ़िया!"
            false -> "थोड़ी रफ़्तार बनाए रखें, आप कर सकते हैं।"
            null -> "ऐसे ही लगातार दौड़ते रहें।"
        }
        return "शाबाश! आपने $km किलोमीटर पूरे कर लिए हैं। इस किलोमीटर में ${hiDur(splitSec)} लगे। " +
            "कुल समय ${hiDur(totalSec)} हुआ है। $tip"
    }

    fun kmEn(km: Int, splitSec: Int, totalSec: Int, faster: Boolean?): String {
        val tip = when (faster) {
            true -> "Faster than the last kilometre, nice work!"
            false -> "Hold your rhythm, you can do it."
            null -> "Keep it steady."
        }
        return "Great job! You have completed $km kilometres. That kilometre took ${enDur(splitSec)}. " +
            "Total time ${enDur(totalSec)}. $tip"
    }

    fun finishHi(distM: Double, durSec: Int, avgPaceSec: Int): String {
        val km = (distM / 1000).toInt()
        val m = (distM % 1000).toInt()
        return "दौड़ पूरी हुई! आपने $km किलोमीटर और $m मीटर दौड़ा। कुल समय ${hiDur(durSec)}। " +
            "औसत गति ${hiDur(avgPaceSec)} प्रति किलोमीटर। बहुत बढ़िया काम!"
    }

    fun finishEn(distM: Double, durSec: Int, avgPaceSec: Int): String {
        val km = (distM / 1000).toInt()
        val m = (distM % 1000).toInt()
        return "Run complete! You covered $km kilometres and $m metres in ${enDur(durSec)}. " +
            "Average pace ${enDur(avgPaceSec)} per kilometre. Great work!"
    }
}
