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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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


/** Video thumbnail written by yt-dlp next to the file. Silent when there is none. */
@Composable
fun Thumb(path: String?, modifier: Modifier = Modifier) {
    val painter = remember(path) {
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
 * The activity indicator the phone shows on the Downloads tab: the Material 3
 * expressive loading indicator, a shape that keeps morphing between a circle and
 * a few polygons while it spins, with the running count in the middle. It
 * replaces the icon only while something is downloading.
 */
@Composable
fun ActivityMorph(count: Int, modifier: Modifier = Modifier, size: Dp = 30.dp) {
    val transition = rememberInfiniteTransition(label = "downloads_activity")
    val cycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart),
        label = "morph",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )
    val ringColor = MaterialTheme.colorScheme.secondary
    val countColor = if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSecondary
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.0.dp.toPx()
            val radius = (this.size.minDimension - stroke) / 2f
            val shapes = intArrayOf(0, 4, 3, 6, 5)
            val position = cycle * shapes.size
            val index = position.toInt() % shapes.size
            val local = position - position.toInt()
            val morph = smoothStep(((local - 0.35f) / 0.65f).coerceIn(0f, 1f))
            val from = polygonRadii(shapes[index], radius)
            val to = polygonRadii(shapes[(index + 1) % shapes.size], radius)
            val path = androidx.compose.ui.graphics.Path()
            val samples = from.size
            val spinRad = Math.toRadians(spin.toDouble()).toFloat()
            for (k in 0 until samples) {
                val value = from[k] + (to[k] - from[k]) * morph
                val angle = (k.toFloat() / samples) * (2.0 * Math.PI).toFloat() + spinRad
                val x = this.size.width / 2f + value * kotlin.math.cos(angle)
                val y = this.size.height / 2f + value * kotlin.math.sin(angle)
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(
                path = path,
                color = ringColor,
                style = Stroke(
                    width = stroke,
                    cap = StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
        }
        Text(
            text = if (count > 99) "99+" else count.toString(),
            color = countColor,
            fontSize = if (count > 99) 8.sp else 11.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private fun smoothStep(t: Float): Float = t * t * (3f - 2f * t)

/**
 * Radius of a regular polygon (or a circle when sides == 0) sampled around the
 * circle, then softened so the corners come out rounded like the Material shape.
 */
private fun polygonRadii(sides: Int, radius: Float, samples: Int = 96): FloatArray {
    val raw = FloatArray(samples)
    if (sides <= 0) {
        raw.fill(radius)
        return raw
    }
    val step = (2.0 * Math.PI) / sides
    val apothem = kotlin.math.cos(Math.PI / sides)
    for (k in 0 until samples) {
        val theta = (k.toDouble() / samples) * 2.0 * Math.PI
        val wrapped = ((theta % step) + step) % step
        val r = radius * apothem / kotlin.math.cos(wrapped - step / 2.0)
        raw[k] = r.toFloat()
    }
    val window = 7
    val smooth = FloatArray(samples)
    for (k in 0 until samples) {
        var sum = 0f
        for (o in -window..window) sum += raw[((k + o) % samples + samples) % samples]
        smooth[k] = sum / (2 * window + 1)
    }
    return smooth
}
