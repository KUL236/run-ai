package com.runai.app.data

data class TrackPoint(val lat: Double, val lon: Double, val time: Long, val acc: Float)

data class Split(val km: Int, val seconds: Int)

data class RunRecord(
    val id: Long,
    val startTime: Long,
    val durationSec: Int,
    val distanceM: Double,
    val points: List<TrackPoint>,
    val splits: List<Split>,
    val aiSummary: String = ""
) {
    val avgPaceSecPerKm: Double?
        get() = if (distanceM >= 50.0) durationSec / (distanceM / 1000.0) else null
}

data class UserProfile(
    val name: String = "",
    val age: Int = 25,
    val weightKg: Double = 65.0,
    val heightCm: Double = 170.0,
    val male: Boolean = true,
    val level: String = "Beginner",
    val goal: String = "General fitness",
    val daysPerWeek: Int = 3,
    val weeklyGoalKm: Double = 15.0,
    val diet: String = "Vegetarian"
)

data class AiResult(
    val loading: Boolean = false,
    val text: String = "",
    val error: String = ""
)

data class ChatMsg(val fromUser: Boolean, val text: String, val isError: Boolean = false)
