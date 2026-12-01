package com.origaminotes.app.ui.common

import android.util.Log
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val TAG = "OrigamiNotes"

/**
 * Launches a write that must not take the app down with it: a failure is logged as
 * "Failed to [what]" and the coroutine ends.
 *
 * ponytail: failures are still silent to the user. This is the one place to tell them from.
 */
fun CoroutineScope.launchLogged(
    what: String,
    context: CoroutineContext = EmptyCoroutineContext,
    block: suspend CoroutineScope.() -> Unit
): Job = launch(context) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to $what", e)
    }
}
