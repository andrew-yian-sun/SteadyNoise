package com.steady.noise

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalTime
import java.time.ZonedDateTime

/** Plays from [start] to [end] (minutes after midnight) on [days] (1 = Monday). */
data class NoiseSchedule(
    val on: Boolean = false,
    val start: Int = 22 * 60,
    val end: Int = 7 * 60,
    val days: Set<Int> = (1..7).toSet(),
) {
    fun nextStart(now: ZonedDateTime): ZonedDateTime? =
        (0L..7L).asSequence()
            .map { now.toLocalDate().plusDays(it) }
            .filter { it.dayOfWeek.value in days }
            .map { it.atTime(LocalTime.of(start / 60, start % 60)).atZone(now.zone) }
            .firstOrNull { it.isAfter(now) }

    companion object {
        fun from(prefs: Preferences): NoiseSchedule {
            val standard = NoiseSchedule()
            return NoiseSchedule(
                prefs[UserPrefs.scheduleOn] ?: standard.on,
                (prefs[UserPrefs.scheduleStart] ?: standard.start).coerceIn(0, 1439),
                (prefs[UserPrefs.scheduleEnd] ?: standard.end).coerceIn(0, 1439),
                prefs[UserPrefs.scheduleDays]?.mapNotNull { it.digitToIntOrNull() }?.toSet() ?: standard.days,
            )
        }
    }
}

/** The next moment strictly after [now] when the clock reads [minuteOfDay]. */
fun nextClockTime(minuteOfDay: Int, now: ZonedDateTime): ZonedDateTime =
    (0L..2L).asSequence()
        .map { now.toLocalDate().plusDays(it).atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)).atZone(now.zone) }
        .first { it.isAfter(now) }

object ScheduleAlarm {
    fun arm(context: Context, schedule: NoiseSchedule) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context, 0, Intent(context, ScheduleReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val next = if (schedule.on) schedule.nextStart(ZonedDateTime.now()) else null
        if (next == null) {
            manager.cancel(pending)
            return
        }
        val at = next.toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    fun saved(context: Context): NoiseSchedule =
        NoiseSchedule.from(runBlocking { context.settingsDataStore.data.first() })
}

/** Runs at the scheduled time. */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val schedule = ScheduleAlarm.saved(context)
        ScheduleAlarm.arm(context, schedule)
        if (!schedule.on) return
        val end = nextClockTime(schedule.end, ZonedDateTime.now()).toInstant().toEpochMilli()
        context.startForegroundService(
            Intent(context, NoiseService::class.java)
                .setAction(NoiseService.ACTION_START_SAVED)
                .putExtra(NoiseService.EXTRA_END_WALL, end),
        )
    }
}

/** Sets the alarm again after a restart, app update or clock change, which all clear or shift it. */
class RearmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            -> ScheduleAlarm.arm(context, ScheduleAlarm.saved(context))
        }
    }
}

/** Lets Lamplighter move the stop time while noise is playing. Does nothing otherwise. */
class ControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NoiseService.ACTION_SET_END) {
            NoiseService.running?.changeEnd(intent.getLongExtra(NoiseService.EXTRA_END_WALL, 0L))
        }
    }
}
