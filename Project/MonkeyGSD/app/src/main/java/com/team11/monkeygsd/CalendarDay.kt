package com.team11.monkeygsd

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import java.time.ZoneId

internal data class CalendarDay(val today: LocalDate, val zone: ZoneId) {
    companion object {
        fun current(): CalendarDay {
            val zone = ZoneId.systemDefault()
            return CalendarDay(LocalDate.now(zone), zone)
        }
    }
}

/** Refresh on midnight, clock/time-zone changes, and returning to the app. */
@Composable
internal fun rememberCalendarDay(): CalendarDay {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var calendar by remember { mutableStateOf(CalendarDay.current()) }

    DisposableEffect(context, owner) {
        fun refresh() { calendar = CalendarDay.current() }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { refresh() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        owner.lifecycle.addObserver(observer)
        refresh()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    return calendar
}
