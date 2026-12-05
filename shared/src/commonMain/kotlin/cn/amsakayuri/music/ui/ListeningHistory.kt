package cn.amsakayuri.music.ui

data class ListeningHistoryEntry(
    val track: DashboardTrack,
    val playCount: Int,
    val listenedMs: Long,
    val lastPlayedLabel: String,
)

data class ListeningHistoryState(
    val entries: List<ListeningHistoryEntry> = emptyList(),
    val listeningMinutesByDay: List<Int> = emptyList(),
    val durationStatistics: ListeningDurationStatistics = ListeningDurationStatistics(),
    val genreDurations: List<ListeningGenreDuration> = emptyList(),
)

data class ListeningGenreDuration(val genre: String?, val listenedMs: Long)

data class ListeningDurationComparison(val currentMs: Long = 0, val previousMs: Long = 0)

data class ListeningDurationStatistics(
    val day: ListeningDurationComparison = ListeningDurationComparison(),
    val week: List<ListeningDurationComparison> = List(7) { ListeningDurationComparison() },
    val month: List<ListeningDurationComparison> = emptyList(),
)
