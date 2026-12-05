package cn.amsakayuri.music.playback

import cn.amsakayuri.music.ui.DashboardTrack
import cn.amsakayuri.music.ui.ListeningDurationComparison
import cn.amsakayuri.music.ui.ListeningDurationStatistics
import cn.amsakayuri.music.ui.ListeningGenreDuration
import cn.amsakayuri.music.ui.ListeningHistoryEntry
import cn.amsakayuri.music.ui.ListeningHistoryState
import com.google.gson.Gson
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ChannelResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select

class DesktopListeningHistory(
    private val file: Path = historyFile(),
    resolveGenre: (suspend (Long) -> String?)? = null,
) {
    private class TrackTotals(
        val id: Long,
        var title: String,
        var artist: String,
        var album: String,
        var coverUrl: String?,
        var durationMs: Long,
        var listenedMs: Long = 0,
        var playCount: Int = 0,
        var lastPlayedAt: Long = 0,
        var genre: String? = null,
        var genreResolved: Boolean = false,
    )

    private class HistoryData(
        val tracks: MutableMap<Long, TrackTotals> = mutableMapOf(),
        val daily: MutableMap<String, Long> = mutableMapOf(),
    )

    private sealed interface Event {
        data class Playback(val id: Long, val track: DashboardTrack, val sample: ListeningProgressSample, val timestamp: Long) : Event
        data class Genre(val id: Long, val name: String?) : Event
    }

    private val gson = Gson()
    private val updates = Channel<Event>(Channel.UNLIMITED)
    private val history = MutableStateFlow(ListeningHistoryState())
    val state = history.asStateFlow()
    private val genreRequests = resolveGenre?.let { Channel<Long>(Channel.UNLIMITED) }
    private val genreWorker = if (resolveGenre == null || genreRequests == null) null else {
        CoroutineScope(Dispatchers.IO).launch {
            for (id in genreRequests) {
                try {
                    updates.trySend(Event.Genre(id, resolveGenre(id)))
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // Temporary failures are retried the next time the history opens.
                }
                delay(500)
            }
        }
    }
    private val writer = CoroutineScope(Dispatchers.IO).launch { recordHistory() }

    internal fun record(track: DashboardTrack, sample: ListeningProgressSample, timestamp: Long = System.currentTimeMillis()) {
        val id = track.neteaseId?.takeIf { it > 0 } ?: return
        updates.trySend(Event.Playback(id, track, sample, timestamp))
    }

    fun close() {
        genreWorker?.cancel()
        genreRequests?.cancel()
        updates.close()
        runBlocking { writer.join() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun recordHistory() {
        val data = load()
        if (genreRequests != null) {
            data.tracks.values.filter { it.id > 0 && !it.genreResolved && it.listenedMs > 0 }
                .sortedByDescending { it.listenedMs }.forEach { genreRequests.trySend(it.id) }
        }
        var publishedDay = LocalDate.now()
        publish(data, publishedDay)
        var dirty = false
        var pendingPublish = false
        var lastPublished = System.nanoTime()
        var lastSaved = lastPublished
        while (true) {
            val waitMs = if (dirty || pendingPublish) 1_000L else {
                val nextDay = publishedDay.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
                (nextDay.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1L)
            }
            val received = select<ChannelResult<Event>?> {
                updates.onReceiveCatching { it }
                onTimeout(waitMs) { null }
            }
            if (received?.isClosed == true) break
            val event = received?.getOrNull()
            if (event != null) {
                when (event) {
                    is Event.Playback -> recordPlayback(data, event)
                    is Event.Genre -> data.tracks[event.id]?.let { totals ->
                        totals.genre = event.name
                        totals.genreResolved = true
                    }
                }
                dirty = true
                pendingPublish = true
            }
            val now = System.nanoTime()
            val today = LocalDate.now()
            if (today != publishedDay || (pendingPublish && now - lastPublished >= 1_000_000_000L)) {
                publish(data, today)
                publishedDay = today
                pendingPublish = false
                lastPublished = now
            }
            if (dirty && now - lastSaved >= 5_000_000_000L) {
                dirty = !save(data)
                lastSaved = now
            }
        }
        if (pendingPublish) publish(data, LocalDate.now())
        if (dirty) save(data)
    }

    private fun recordPlayback(data: HistoryData, event: Event.Playback) {
        val track = event.track
        val totals = data.tracks.getOrPut(event.id) {
            genreRequests?.trySend(event.id)
            TrackTotals(event.id, track.title, track.artist, track.album, track.coverUrl, track.durationMs)
        }
        if (event.sample.newPlay) {
            totals.title = track.title
            totals.artist = track.artist
            totals.album = track.album
            totals.coverUrl = track.coverUrl
            totals.durationMs = track.durationMs
            totals.playCount++
        }
        totals.listenedMs += event.sample.durationMs
        totals.lastPlayedAt = event.timestamp
        val day = Instant.ofEpochMilli(event.timestamp).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        data.daily.merge(day, event.sample.durationMs, Long::plus)
    }

    private fun publish(data: HistoryData, today: LocalDate) {
        val days = (6L downTo 0L).map { daysAgo ->
            ((data.daily[today.minusDays(daysAgo).toString()] ?: 0L) / 60_000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
        val entries = data.tracks.values.sortedByDescending { it.lastPlayedAt }.map { item ->
            ListeningHistoryEntry(
                DashboardTrack(item.title, item.artist, durationMs = item.durationMs,
                    neteaseId = item.id, coverUrl = item.coverUrl, album = item.album),
                item.playCount, item.listenedMs, formatter.format(Instant.ofEpochMilli(item.lastPlayedAt)),
            )
        }
        val genreDurations = data.tracks.values
            .filter { it.listenedMs > 0 }
            .groupingBy { it.genre }
            .fold(0L) { total, item -> total + item.listenedMs }
            .map { (genre, duration) -> ListeningGenreDuration(genre, duration) }
        history.value = ListeningHistoryState(entries, days, listeningDurationStatistics(data.daily, today), genreDurations)
    }

    private fun load(): HistoryData = runCatching {
        Files.newBufferedReader(file).use { gson.fromJson(it, HistoryData::class.java) }
    }.getOrNull() ?: HistoryData()

    private fun save(data: HistoryData): Boolean = runCatching {
        val parent = file.toAbsolutePath().parent
        Files.createDirectories(parent)
        val pending = Files.createTempFile(parent, "history-", ".tmp")
        try {
            Files.newBufferedWriter(pending).use { gson.toJson(data, it) }
            Files.move(pending, file, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(pending)
        }
        true
    }.getOrDefault(false)
}

internal fun listeningDurationStatistics(daily: Map<String, Long>, today: LocalDate): ListeningDurationStatistics {
    fun duration(date: LocalDate) = daily[date.toString()] ?: 0L
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val month = today.withDayOfMonth(1)
    val lastMonth = month.minusMonths(1)
    return ListeningDurationStatistics(
        day = ListeningDurationComparison(duration(today), duration(today.minusDays(1))),
        week = List(7) { index ->
            val date = monday.plusDays(index.toLong())
            ListeningDurationComparison(duration(date), duration(date.minusWeeks(1)))
        },
        month = List(month.lengthOfMonth()) { index ->
            val day = index + 1
            ListeningDurationComparison(
                duration(month.withDayOfMonth(day)),
                if (day <= lastMonth.lengthOfMonth()) duration(lastMonth.withDayOfMonth(day)) else 0L,
            )
        },
    )
}

private fun historyFile(): Path {
    val directory = System.getenv("LOCALAPPDATA")?.takeIf(String::isNotBlank)?.let(Path::of)
        ?: Path.of(System.getProperty("user.home"), "AppData", "Local")
    return directory.resolve("YuriLyric").resolve("listening-history.json")
}
