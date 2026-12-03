package com.origaminotes.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.origaminotes.app.ui.common.launchLogged

/** Id of whatever this widget was pointed at. Absent until the user picks something. */
private val TargetIdKey = longPreferencesKey("target_id")

/** What a given widget asks the app to pick. Carried in the intent that opens the picker. */
enum class WidgetPickKind { NOTE, FOLDER }

private const val EXTRA_PICK_KIND = "com.origaminotes.app.extra.PICK_KIND"
private const val EXTRA_WIDGET_ID = "com.origaminotes.app.extra.WIDGET_ID"

/** A widget waiting to be told what to show. */
data class WidgetPickRequest(val kind: WidgetPickKind, val appWidgetId: Int)

/** The request a widget's "tap to choose" sent, if this intent carries one. */
fun Intent.widgetPickRequest(): WidgetPickRequest? {
    val kind = WidgetPickKind.entries.firstOrNull { it.name == getStringExtra(EXTRA_PICK_KIND) } ?: return null
    val appWidgetId = getIntExtra(EXTRA_WIDGET_ID, -1).takeIf { it > 0 } ?: return null
    return WidgetPickRequest(kind, appWidgetId)
}

/**
 * Points the widget [request] came from at [targetId] and redraws it.
 *
 * On the application scope, not the caller's: the next thing the user does is leave for the home
 * screen, which would cancel a screen-scoped update mid-write.
 */
fun setWidgetTarget(context: Context, request: WidgetPickRequest, targetId: Long) {
    val appContext = context.applicationContext
    containerOf(appContext).appScope.launchLogged("set the target of widget ${request.appWidgetId}") {
        val glanceId = GlanceAppWidgetManager(appContext).getGlanceIdBy(request.appWidgetId)
        updateAppWidgetState(appContext, glanceId) { prefs -> prefs[TargetIdKey] = targetId }
        refreshWidgets(appContext)
    }
}

/** Target id stored for this widget, or null when nothing has been picked yet. */
internal suspend fun targetIdOf(context: Context, id: GlanceId): Long? =
    getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[TargetIdKey]
        ?.takeIf { it > 0L }

/**
 * Frame shared by the two single-item widgets: a header that re-opens the picker, and either
 * the content or a prompt to choose.
 *
 * Picking happens in the app rather than in a widget configuration activity, so the dialogs built
 * for folder assignment and note linking are reused instead of written twice.
 */
@Composable
internal fun OneItemFrame(
    heading: String,
    appWidgetId: Int,
    kind: WidgetPickKind,
    hasTarget: Boolean,
    emptyHint: String,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val pick = actionStartActivity(pickIntent(context, kind, appWidgetId))

    WidgetSurface {
        // Tapping the heading re-opens the picker, which is the only way to retarget a widget
        // once placed.
        WidgetHeading(heading, GlanceModifier.fillMaxWidth().clickable(pick))
        Spacer(GlanceModifier.height(8.dp))

        if (hasTarget) {
            content()
        } else {
            // Covers both "never picked" and "the target has since been deleted".
            Text(
                text = emptyHint,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                modifier = GlanceModifier.fillMaxSize().clickable(pick)
            )
        }
    }
}

private fun pickIntent(context: Context, kind: WidgetPickKind, appWidgetId: Int) =
    openAppIntent(context).apply {
        action = "pick_${kind.name}_$appWidgetId"
        putExtra(EXTRA_PICK_KIND, kind.name)
        putExtra(EXTRA_WIDGET_ID, appWidgetId)
    }
