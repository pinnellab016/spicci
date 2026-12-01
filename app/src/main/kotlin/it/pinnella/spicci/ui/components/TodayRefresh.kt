package it.pinnella.spicci.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps "today" fresh while a screen is open: when it comes back to the foreground and at every midnight
 * (the Home and the reports follow the current month at the end of a month; a month picked by the user stays).
 */
@Composable
fun TodayRefreshEffect(key: Any, refresh: () -> Unit, millisUntilTomorrow: () -> Long) {
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(key) {
        refresh()
        val midnight = scope.launch {
            while (true) {
                delay(millisUntilTomorrow())
                refresh()
            }
        }
        onPauseOrDispose { midnight.cancel() }
    }
}
