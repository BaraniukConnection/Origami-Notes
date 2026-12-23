package com.origaminotes.app.ui.common

import android.content.Context
import android.util.Log
import android.widget.Toast
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

/** [launchLogged] on the IO dispatcher for work the user waits on: a toast says how it ended. */
fun CoroutineScope.launchReported(app: Context, what: String, block: suspend CoroutineScope.() -> String): Job = launch(Dispatchers.IO) {
    val message = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to $what", e)
        "Couldn't $what"
    }
    withContext(Dispatchers.Main) { Toast.makeText(app, message, Toast.LENGTH_LONG).show() }
}
