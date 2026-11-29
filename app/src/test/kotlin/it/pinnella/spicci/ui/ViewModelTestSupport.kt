package it.pinnella.spicci.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Cancels the ViewModels and WAITS until their coroutines are over. Cancelling alone is not
 * enough: a database read still running on an IO thread resumes towards Dispatchers.Main later,
 * and if that happens while the test resets Main the test fails ("Dispatchers.Main is used
 * concurrently with setting it"). Call it before closing the database and resetting Main.
 */
fun stopViewModels(viewModels: Collection<ViewModel>) = runBlocking {
    withTimeout(10_000) {
        viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
    }
}
