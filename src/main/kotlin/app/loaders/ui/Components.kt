package app.loaders.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import java.io.File

/** Spacing scale from the Android design system. */
object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

object Specs {
    val ContentMaxWidth = 900.dp
    val DialogMaxWidth = 520.dp
}

val Gold: Color @Composable get() = MaterialTheme.colorScheme.secondary
val GoldDeep: Color @Composable get() = MaterialTheme.colorScheme.secondaryContainer
val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSecondary
val Bg: Color @Composable get() = MaterialTheme.colorScheme.background
val Card: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
val CardHi: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
val TextMain: Color @Composable get() = MaterialTheme.colorScheme.onSurface
val TextDim: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Danger: Color @Composable get() = MaterialTheme.colorScheme.error
val Good: Color @Composable get() = MaterialTheme.colorScheme.tertiary

fun ltr(value: String): String = "\u2066" + value + "\u2069"

@Composable
fun LoadersCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), MaterialTheme.shapes.large),
    ) {
        Column(Modifier.padding(Space.md)) { content() }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = Space.xs, top = Space.md, bottom = Space.xs),
    )
}

@Composable
fun NavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.md, vertical = Space.sm),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(Space.sm))
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = Space.md, vertical = Space.sm),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                checkedTrackColor = MaterialTheme.colorScheme.secondary,
            ),
        )
    }
}

@Composable
fun Divider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
fun StatusBadge(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.16f), shape = PillShape) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = Space.sm, vertical = 4.dp),
        )
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val value = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(3.dp)),
    ) {
        if (value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value)
                    .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(3.dp)),
            )
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Space.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (subtitle != null) {
            Spacer(Modifier.height(Space.xxs))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
        }
    }
}


/**
 * Video thumbnail. [remote] is the image the probe reported, shown while the
 * download is still running; the file yt-dlp writes next to the video is the
 * fallback and the one that stays after a restart.
 */
@Composable
fun Thumb(
    path: String?,
    modifier: Modifier = Modifier,
    remote: androidx.compose.ui.graphics.ImageBitmap? = null,
) {
    val painter = remember(path, remote) {
        if (remote != null) return@remember BitmapPainter(remote)
        if (path.isNullOrBlank()) null else runCatching {
            val file = File(path)
            if (!file.isFile) null else BitmapPainter(
                org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap(),
            )
        }.getOrNull()
    }
    Box(
        modifier = modifier.background(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            RoundedCornerShape(8.dp),
        ),
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
            )
        }
    }
}




/**
 * Digit size for the count inside the activity indicator.
 *
 * The morphing polygon is at its narrowest 18x14dp inside the 30dp slot (measured
 * on the real render), so the digits are sized to clear that state at 1x and to
 * scale with it: 15sp for one glyph, 13sp for two, 9sp for "99+". Anything
 * larger pokes out of the shape for a frame or two while it rotates.
 */
fun badgeFontSize(label: String): androidx.compose.ui.unit.TextUnit = when {
    label.length > 2 -> 9.sp
    label.length > 1 -> 13.sp
    else -> 15.sp
}

/**
 * The Downloads slot in the rail: the Material 3 LoadingIndicator alone while the
 * queue is running. No count inside it, and the slot keeps its 30dp width so the
 * rail labels do not shift when the shape appears or disappears.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadsActivityBadge(count: Int, modifier: Modifier = Modifier, slot: Dp = 30.dp) {
    Box(modifier.size(slot), contentAlignment = Alignment.Center) {
        LoadingIndicator(
            modifier = Modifier.size(slot),
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

/**
 * A confirmation dialog for anything destructive. The cancel button is the
 * default focus, Escape closes it, and the confirm button is styled as the
 * destructive one.
 */
@Composable
fun LoadersConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cancelFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { cancelFocus.requestFocus() }
    // A dialog window is its own composition root, so carry the app's colours in explicitly.
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    androidx.compose.ui.window.DialogWindow(
        onCloseRequest = onDismiss,
        title = title,
        resizable = false,
        state = androidx.compose.ui.window.rememberDialogState(width = 420.dp, height = 220.dp),
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(Space.lg)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(Space.sm))
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.focusRequester(cancelFocus),
                        ) { Text(cancelLabel) }
                        Spacer(Modifier.width(Space.sm))
                        Button(
                            onClick = onConfirm,
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                        ) { Text(confirmLabel) }
                    }
                }
            }
        }
    }
}

/**
 * A thin scrollbar that matches the app: themed thumb, no track, hidden until the
 * content actually scrolls, drawn over the list so nothing shifts when it appears.
 */
@Composable
fun LoadersScrollbar(adapter: androidx.compose.foundation.v2.ScrollbarAdapter, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val style = androidx.compose.foundation.ScrollbarStyle(
        minimalHeight = 28.dp,
        thickness = 6.dp,
        shape = RoundedCornerShape(3.dp),
        hoverDurationMillis = 220,
        unhoverColor = scheme.onSurfaceVariant.copy(alpha = 0.25f),
        hoverColor = scheme.secondary.copy(alpha = 0.75f),
    )
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalScrollbarStyle provides style,
    ) {
        androidx.compose.foundation.VerticalScrollbar(
            adapter = adapter,
            modifier = modifier.width(8.dp).padding(vertical = 2.dp),
        )
    }
}
