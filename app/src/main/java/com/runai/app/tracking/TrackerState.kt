package com.runai.app.tracking

import com.runai.app.data.RunRecord
import com.runai.app.data.Split
import com.runai.app.data.TrackPoint
import kotlinx.coroutines.flow.MutableStateFlow

enum class RunStatus { IDLE, RUNNING, PAUSED }

data class TrackerUi(
    val status: RunStatus = RunStatus.IDLE,
    val distanceM: Double = 0.0,
    val durationSec: Int = 0,
    val currentPace: Double? = null,
    val avgPace: Double? = null,
    val gpsAccuracy: Float = 0f,
    val route: List<TrackPoint> = emptyList(),
    val splits: List<Split> = emptyList()
)

/** Shared live state between the foreground service and the UI. */
object TrackerState {
    val ui = MutableStateFlow(TrackerUi())
    val finished = MutableStateFlow<RunRecord?>(null)
}
