package com.origaminotes.app.feature.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.origaminotes.app.R
import com.origaminotes.app.ui.theme.OrigamiAccents
import com.origaminotes.app.ui.theme.OxygenAccent

/** One headline feature and the sentence explaining what to do with it. */
private data class ReleaseItem(val title: String, val detail: String)

/** The release's one line about itself, under the version. */
private const val Tagline = "One of the largest so far."

private val NewForYou = listOf(
    ReleaseItem("Draw", "Express yourself on canvas."),
    ReleaseItem("Whiteboard", "A way to organise deep thoughts."),
    ReleaseItem("Inserts", "Now add to your text: images, video, sound, table, quote, code snippet.")
)

private val Updated = listOf(
    ReleaseItem("New design with Vision 2 [Sour Apple]", "Smooth and beautiful animations."),
    ReleaseItem("Writing experience", "More intuitive, more comfortable."),
    ReleaseItem("Branches", "Drag and drop on the go, without assign mode."),
    ReleaseItem(
        "Task note",
        "Importance set with colour, not size. Text adapts to size changes. Change place and size by hand, in the order that suits you."
    )
)

private val Fixes = listOf(
    "And more fixes, QoL and small updates to make a better note app"
)

/**
 * Shown once per version. Not a route: it covers the app on first launch and is dismissed for
 * good, so it never needs a back stack entry of its own.
 */
@Composable
fun WhatsNewScreen(onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(Modifier.height(40.dp))
                Text(
                    "What's new",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Version ${stringResource(R.string.app_version)}",
                    color = OrigamiAccents.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(Tagline, color = OrigamiAccents.colors.inkMuted, fontSize = 14.sp)

                Spacer(Modifier.height(28.dp))
                SectionHeading(Icons.Default.AutoAwesome, "New for you")
                Spacer(Modifier.height(12.dp))
                NewForYou.forEachIndexed { index, item ->
                    FeatureCard(index + 1, item)
                    Spacer(Modifier.height(10.dp))
                }

                Spacer(Modifier.height(20.dp))
                SectionHeading(Icons.Default.Upgrade, "Updated")
                Spacer(Modifier.height(12.dp))
                Updated.forEachIndexed { index, item ->
                    FeatureCard(index + 1, item)
                    Spacer(Modifier.height(10.dp))
                }

                Spacer(Modifier.height(20.dp))
                SectionHeading(Icons.Default.BuildCircle, "Fixed")
                Spacer(Modifier.height(12.dp))
                Fixes.forEach { fix ->
                    FixRow(fix)
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(24.dp))
            }

            // Outside the scroll: the way out must not depend on reaching the bottom.
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OxygenAccent,
                    contentColor = OrigamiAccents.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .height(52.dp)
            ) {
                Text("Got it", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionHeading(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = OrigamiAccents.ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label.uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )
    }
}

@Composable
private fun FeatureCard(number: Int, item: ReleaseItem) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(OxygenAccent.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    number.toString(),
                    color = OrigamiAccents.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column {
                Text(
                    item.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (item.detail.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.detail,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FixRow(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .background(OxygenAccent, CircleShape)
        )
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}
