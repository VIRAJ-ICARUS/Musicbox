
package com.musicbox.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.musicbox.player.ui.theme.MusicboxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.random.Random

/* ---------- MusicBox palette ---------- */

private val Bg = Color(0xFF050816)
private val FaceTop = Color(0xFF27343F)
private val FaceBottom = Color(0xFF1A232C)
private val Violet = Color(0xFF9D00FF)
private val VioletHi = Color(0xFFC27DFF)
private val VioletTop = Color(0xFFB44DFF)
private val VioletBottom = Color(0xFF7A00CC)
private val Pink = Color(0xFFFF0054)
private val Green = Color(0xFF50C878)
private val TextMain = Color(0xFFEEF3F8)
private val TextDim = Color(0xFF8A9BAB)
private val Face = Brush.linearGradient(listOf(FaceTop, FaceBottom))
private val VioletBrush = Brush.linearGradient(listOf(VioletTop, VioletBottom))
private val GreenBrush = Brush.linearGradient(
    listOf(Color(0xFF7BE0A0), Color(0xFF3AA863))
)

private val UiFont = FontFamily.Default
private val Lcd = FontFamily.Monospace

/* ---------- Icon paths ---------- */

private const val PLAY = "M8 5v14l11-7z"
private const val PAUSE = "M6 5h4v14H6zM14 5h4v14h-4z"
private const val PREV = "M6 6h2v12H6zM9.5 12L18 18V6z"
private const val NEXT = "M16 6h2v12h-2zM14.5 12L6 18V6z"
private const val SHUFFLE = "M10.59 9.17L5.41 4 4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 17.96 7.46 20 9.5V4h-5.5zm.33 9.41l-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 2.04-3.13-3.13z"
private const val REPEAT = "M7 7h10v3l4-4-4-4v3H5v6h2V7zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2v4z"
private const val HEART = "M12 21l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.18L12 21z"
private const val SEARCH = "M15.5 14h-.79l-.28-.27A6.471 6.471 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z"
private const val CHEVRON_DOWN = "M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6z"
private const val PERSON = "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"

private val EmptyTrack = Track(0L, "Nothing playing", "Add some music", "", 0)

private fun fmt(s: Int) =
    "${s / 60}:${(s % 60).toString().padStart(2, '0')}"

private fun plural(n: Int, w: String) =
    "$n $w" + if (n == 1) "" else "s"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/* ---------- Neumorphic shapes ---------- */

private fun Modifier.neuRaised(
    corner: Dp = 18.dp,
    depth: Dp = 5.dp
): Modifier =
    this.drawBehind {
        val r = corner.toPx()
        val d = depth.toPx()

        drawIntoCanvas { c ->
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

            p.color = FaceBottom.toArgb()
            p.setShadowLayer(d * 2f, d, d, 0xB3000000.toInt())
            c.nativeCanvas.drawRoundRect(
                0f, 0f, size.width, size.height, r, r, p
            )

            p.setShadowLayer(d * 1.6f, -d * 0.8f, -d * 0.8f, 0x1A8FA6C0)
            c.nativeCanvas.drawRoundRect(
                0f, 0f, size.width, size.height, r, r, p
            )
        }
    }.background(Face, RoundedCornerShape(corner))

private fun Modifier.neuPressed(corner: Dp = 18.dp): Modifier =
    this.drawBehind {
        val r = corner.toPx()
        val shape = Path().apply {
            addRoundRect(
                RoundRect(
                    0f, 0f, size.width, size.height,
                    CornerRadius(r, r)
                )
            )
        }

        drawPath(shape, Color(0xFF0A0F1B))

        clipPath(shape) {
            drawRect(
                Brush.linearGradient(
                    listOf(Color(0xCC000000), Color.Transparent),
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.4f, size.height * 1.2f)
                )
            )

            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color(0x228FA6C0)),
                    start = Offset(size.width * 0.6f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
        }
    }

/* ---------- Small building blocks ---------- */

@Composable
private fun Ico(
    d: String,
    tint: Color,
    box: Dp = 22.dp,
    outline: Boolean = false
) {
    val path = remember(d) {
        PathParser().parsePathString(d).toPath()
    }

    Canvas(Modifier.size(box)) {
        val s = this.size.width / 24f

        withTransform({ scale(s, s, Offset.Zero) }) {
            if (outline) {
                drawPath(path, tint, style = Stroke(width = 2f))
            } else {
                drawPath(path, tint)
            }
        }
    }
}

@Composable
private fun Logo(box: Dp) {
    Canvas(Modifier.size(box).clip(CircleShape)) {
        val w = this.size.width

        drawCircle(
            Brush.verticalGradient(listOf(VioletTop, Color(0xFF6A00C8)))
        )

        drawOval(
            Color.White.copy(alpha = 0.28f),
            topLeft = Offset(w * 0.22f, w * 0.08f),
            size = Size(w * 0.56f, w * 0.34f)
        )

        val p = Path().apply {
            moveTo(w * .20f, w * .50f)
            lineTo(w * .28f, w * .50f)
            cubicTo(w * .30f, w * .50f, w * .31f, w * .56f, w * .33f, w * .56f)
            cubicTo(w * .37f, w * .56f, w * .37f, w * .27f, w * .41f, w * .27f)
            cubicTo(w * .47f, w * .27f, w * .49f, w * .72f, w * .55f, w * .72f)
            cubicTo(w * .61f, w * .72f, w * .62f, w * .43f, w * .66f, w * .43f)
            cubicTo(w * .69f, w * .43f, w * .69f, w * .50f, w * .72f, w * .50f)
            lineTo(w * .80f, w * .50f)
        }

        drawPath(
            p,
            Color.White,
            style = Stroke(
                width = w * 0.045f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

data class CoverSpec(
    val seed: Long,
    val label: String,
    val path: String?
)

private fun Track.cover() =
    CoverSpec(id, title, coverPath)

@Composable
private fun Cover(
    spec: CoverSpec,
    modifier: Modifier,
    corner: Dp = 10.dp,
    letter: TextUnit = 18.sp
) {
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        spec.path
    ) {
        value = spec.path?.let { p ->
            withContext(Dispatchers.IO) {
                CoverCache.load(p)
            }
        }
    }

    val h1 = 255f + ((spec.seed * 47L) % 50L).toFloat()
    val h2 = 270f + ((spec.seed * 29L) % 40L).toFloat()

    Box(
        modifier
            .neuRaised(corner, 3.dp)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.hsv(h1, 0.7f, 0.75f),
                        Color.hsv(h2, 0.8f, 0.35f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap

        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                spec.label.firstOrNull()?.uppercase() ?: "♪",
                color = Color.White.copy(alpha = 0.75f),
                fontWeight = FontWeight.ExtraBold,
                fontSize = letter
            )
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    kind: Int = 0,
    onClick: () -> Unit
) {
    val brush = when (kind) {
        1 -> VioletBrush
        2 -> GreenBrush
        else -> Face
    }

    val ink = when (kind) {
        1 -> Color.White
        2 -> Bg
        else -> TextMain
    }

    Box(
        Modifier
            .neuRaised(22.dp, 3.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(brush)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label.uppercase(),
            color = ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp
        )
    }
}

@Composable
private fun RoundIcon(
    d: String,
    on: Boolean = false,
    badge: Boolean = false,
    box: Dp = 42.dp,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(box)
            .then(
                if (on) Modifier.neuPressed(box / 2)
                else Modifier.neuRaised(box / 2, 3.dp)
            )
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Ico(d, if (on) Green else TextDim, box * 0.5f)

        if (badge) {
            Text(
                "1",
                color = Green,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 8.dp)
            )
        }
    }
}

@Composable
private fun PlayOrb(
    playing: Boolean,
    box: Dp,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(box)
            .neuRaised(box / 2, 4.dp)
            .clip(CircleShape)
            .background(VioletBrush)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawOval(
                Color.White.copy(alpha = 0.22f),
                topLeft = Offset(
                    this.size.width * 0.18f,
                    this.size.height * 0.07f
                ),
                size = Size(
                    this.size.width * 0.64f,
                    this.size.height * 0.4f
                )
            )
        }

        Ico(
            if (playing) PAUSE else PLAY,
            Color.White,
            box * 0.5f
        )
    }
}

@Composable
private fun Heart(on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Ico(
            HEART,
            if (on) Pink else TextDim,
            20.dp,
            outline = !on
        )
    }
}

@Composable
private fun MoreButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(18.dp)) {
            val r = this.size.width * 0.09f

            listOf(0.2f, 0.5f, 0.8f).forEach {
                drawCircle(
                    TextDim,
                    r,
                    Offset(this.size.width / 2f, this.size.height * it)
                )
            }
        }
    }
}

@Composable
private fun ProgressBar(frac: Float) {
    val f = if (frac.isNaN()) 0f else frac.coerceIn(0f, 1f)

    Box(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .neuPressed(5.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth(f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(5.dp))
                .background(Violet)
        )
    }
}

/* ---------- Dialogs ---------- */

private data class MenuItem(
    val label: String,
    val danger: Boolean = false,
    val action: () -> Unit
)

@Composable
private fun Panel(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .neuRaised(26.dp, 6.dp)
                .clip(RoundedCornerShape(26.dp))
                .padding(20.dp),
            content = content
        )
    }
}

@Composable
private fun MenuPanel(
    title: String,
    items: List<MenuItem>,
    onDismiss: () -> Unit
) {
    Panel(onDismiss) {
        Text(
            title,
            color = TextMain,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(8.dp))

        Column(
            Modifier
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
        ) {
            items.forEach { m ->
                Text(
                    m.label,
                    color = if (m.danger) Pink else TextMain,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onDismiss()
                            m.action()
                        }
                        .padding(horizontal = 8.dp, vertical = 13.dp)
                )
            }
        }
    }
}

@Composable
private fun NamePanel(
    title: String,
    initial: String,
    okLabel: String,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
    }

    Panel(onDismiss) {
        Text(
            title,
            color = TextMain,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(Modifier.height(14.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .neuPressed(20.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = TextMain,
                    fontSize = 15.sp,
                    fontFamily = UiFont
                ),
                cursorBrush = SolidColor(VioletHi),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
            )
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Cancel", 0, onDismiss)

            PillButton(okLabel, 1) {
                if (text.isNotBlank()) {
                    onDone(text.trim().take(100))
                }
            }
        }
    }
}

@Composable
private fun ConfirmPanel(
    message: String,
    label: String,
    onYes: () -> Unit,
    onDismiss: () -> Unit
) {
    Panel(onDismiss) {
        Text(message, color = TextMain, fontSize = 15.sp)

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Cancel", 0, onDismiss)
            PillButton(label, 1) {
                onDismiss()
                onYes()
            }
        }
    }
}

@Composable
private fun AccountPanel(
    account: Account?,
    configured: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    Panel(onDismiss) {
        Text(
            "Account",
            color = TextMain,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(Modifier.height(10.dp))

        if (account != null) {
            Text(
                account.name,
                color = TextMain,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Text(account.email, color = TextDim, fontSize = 13.sp)

            Spacer(Modifier.height(16.dp))

            PillButton("Sign out", 0) {
                onDismiss()
                onSignOut()
            }
        } else {
            Text(
                if (configured) {
                    "Sign in to see your Google account here."
                } else {
                    "Google sign-in isn't set up in this build yet."
                },
                color = TextDim,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(16.dp))

            if (configured) {
                PillButton("Sign in with Google", 1) {
                    onDismiss()
                    onSignIn()
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            "Your songs and playlists are stored on this phone only.",
            color = TextDim,
            fontSize = 12.sp,
            textAlign = TextAlign.Start
        )
    }
}

/* ---------- Screens ---------- */

@Composable
private fun TopBar(
    query: String,
    onQuery: (String) -> Unit,
    account: Account?,
    onAddSongs: () -> Unit,
    onAccount: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Logo(34.dp)

            Text(
                "MusicBox",
                color = TextMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(Modifier.weight(1f))

            PillButton("Add songs", kind = 1, onClick = onAddSongs)

            Box(
                Modifier
                    .size(38.dp)
                    .neuRaised(19.dp, 3.dp)
                    .clip(CircleShape)
                    .clickable { onAccount() },
                contentAlignment = Alignment.Center
            ) {
                val initial = account?.name?.firstOrNull()?.uppercase()

                if (initial != null) {
                    Text(
                        initial,
                        color = TextMain,
                        fontWeight = FontWeight.ExtraBold
                    )
                } else {
                    Ico(PERSON, TextDim, 20.dp)
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .neuPressed(24.dp)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Ico(SEARCH, TextDim, 18.dp)

            Spacer(Modifier.width(10.dp))

            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        "Search songs, artists, albums",
                        color = TextDim,
                        fontSize = 14.sp
                    )
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TextMain,
                        fontSize = 14.sp,
                        fontFamily = UiFont
                    ),
                    cursorBrush = SolidColor(VioletHi),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/* ---------- Track rows ---------- */

@Composable
private fun TrackRow(
    t: Track,
    current: Boolean,
    liked: Boolean,
    onClick: () -> Unit,
    onLike: () -> Unit,
    onMore: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Cover(
            t.cover(),
            Modifier.size(48.dp)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(
                t.title,
                color = TextMain,
                maxLines = 1
            )

            Text(
                t.artist,
                color = TextDim,
                maxLines = 1
            )
        }

        Heart(liked, onLike)

        if (t.seconds > 0) {
            Text(
                fmt(t.seconds),
                color = TextDim
            )
        }

        if (onRemove != null && !current) {
            Text(
                "×",
                color = TextDim,
                modifier = Modifier
                    .clickable { onRemove() }
                    .padding(horizontal = 12.dp)
            )
        } else {
            MoreButton(onMore)
        }
    }
}

@Composable
private fun TrackList(
    title: String,
    sub: String,
    list: List<Track>,
    current: Track,
    liked: Set<Long>,
    empty: String,
    onBack: (() -> Unit)?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onPick: (Int) -> Unit,
    onLike: (Long) -> Unit,
    onMore: (Track) -> Unit,
    extras: List<Pair<String, () -> Unit>> = emptyList(),
    showActions: Boolean = true,
    onRemove: ((Int) -> Unit)? = null
) {
    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 8.dp
        ),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            if (onBack != null) {
                Text(
                    "‹ Back",
                    color = VioletHi,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { onBack() }
                        .padding(vertical = 6.dp)
                )
            }

            Text(
                title,
                color = TextMain,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(sub, color = TextDim, fontSize = 13.sp)

            if (showActions && list.isNotEmpty()) {
                Row(
                    Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PillButton("Play", kind = 1, onClick = onPlay)
                    PillButton("Shuffle", kind = 2, onClick = onShuffle)
                }
            }

            if (extras.isNotEmpty()) {
                Row(
                    Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    extras.forEach { (label, action) ->
                        PillButton(label, 0, action)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (list.isEmpty()) {
                Text(
                    empty,
                    color = TextDim,
                    modifier = Modifier.padding(vertical = 28.dp)
                )
            }
        }

        itemsIndexed(list) { i, t ->
            TrackRow(
                t = t,
                current = t.id == current.id,
                liked = t.id in liked,
                onClick = { onPick(i) },
                onLike = { onLike(t.id) },
                onMore = { onMore(t) },
                onRemove = if (onRemove != null) {
                    { onRemove(i) }
                } else {
                    null
                }
            )
        }
    }
}

private data class GridCard(
    val cover: CoverSpec,
    val name: String,
    val sub: String
)

@Composable
private fun CardGrid(
    title: String,
    cards: List<GridCard>,
    empty: String,
    action: Pair<String, () -> Unit>? = null,
    onOpen: (Int) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            title,
            color = TextMain,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        if (action != null) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                PillButton(action.first, 1, action.second)
            }
        }

        if (cards.isEmpty()) {
            Text(empty, color = TextDim, modifier = Modifier.padding(16.dp))
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(cards.indices.toList()) { i ->
                val card = cards[i]

                Column(
                    Modifier
                        .neuRaised(22.dp, 5.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onOpen(i) }
                        .padding(12.dp)
                ) {
                    Cover(
                        card.cover,
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        14.dp,
                        34.sp
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        card.name,
                        color = TextMain,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        card.sub,
                        color = TextDim,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    t: Track,
    dur: Int,
    playing: Boolean,
    pos: Int,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .neuRaised(24.dp, 5.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable { onOpen() }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(t.cover(), Modifier.size(46.dp))

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    t.title,
                    color = TextMain,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    t.artist,
                    color = TextDim,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }

            PlayOrb(playing, 46.dp, onToggle)

            Spacer(Modifier.width(8.dp))

            RoundIcon(NEXT, box = 38.dp, onClick = onNext)
        }

        Spacer(Modifier.height(10.dp))

        ProgressBar(pos.toFloat() / max(dur, 1))
    }
}

@Composable
private fun BottomNav(
    tab: String,
    onTab: (String) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .neuRaised(26.dp, 5.dp)
            .clip(RoundedCornerShape(26.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("Songs", "Albums", "Artists", "Playlists", "Queue").forEach { name ->
            val sel = name == tab

            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .then(
                        if (sel) Modifier.background(VioletBrush)
                        else Modifier
                    )
                    .clickable { onTab(name) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    name,
                    color = if (sel) Color.White else TextDim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun NowPlaying(
    t: Track,
    dur: Int,
    playing: Boolean,
    pos: Int,
    shuffle: Boolean,
    repeat: Int,
    liked: Boolean,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onSeek: (Int) -> Unit,
    onLike: () -> Unit
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val safeDur = max(dur, 1)

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg.copy(alpha = 0.97f))
            .padding(horizontal = 26.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .size(42.dp)
                    .neuRaised(21.dp, 3.dp)
                    .clip(CircleShape)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Ico(CHEVRON_DOWN, TextDim, 22.dp)
            }
        }

        Spacer(Modifier.weight(1f))

        Cover(
            t.cover(),
            Modifier
                .fillMaxWidth(0.82f)
                .aspectRatio(1f),
            28.dp,
            72.sp
        )

        Spacer(Modifier.height(30.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    t.title,
                    color = TextMain,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(t.artist, color = TextDim, fontSize = 14.sp)
            }

            Heart(liked, onLike)
        }

        Spacer(Modifier.height(14.dp))

        Slider(
            value = (drag ?: pos.toFloat()).coerceIn(
                0f,
                safeDur.toFloat()
            ),
            onValueChange = { drag = it },
            onValueChangeFinished = {
                drag?.let { onSeek(it.toInt()) }
                drag = null
            },
            valueRange = 0f..safeDur.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = VioletHi,
                activeTrackColor = Violet,
                inactiveTrackColor = Color(0xFF0A0F1B)
            )
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                fmt((drag ?: pos.toFloat()).toInt()),
                color = Green,
                fontFamily = Lcd,
                fontSize = 13.sp
            )

            Text(
                fmt(dur),
                color = Green,
                fontFamily = Lcd,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(24.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            RoundIcon(SHUFFLE, on = shuffle, onClick = onShuffle)
            RoundIcon(PREV, box = 48.dp, onClick = onPrev)
            PlayOrb(playing, 76.dp, onToggle)
            RoundIcon(NEXT, box = 48.dp, onClick = onNext)
            RoundIcon(
                REPEAT,
                on = repeat > 0,
                badge = repeat == 2,
                onClick = onRepeat
            )
        }

        Spacer(Modifier.weight(1.2f))
    }
}

/* ---------- Overlays ---------- */

private sealed interface Overlay {
    data class SongMenu(val track: Track) : Overlay
    data class PickPlaylist(val track: Track) : Overlay
    data class NewPlaylist(val withTrack: Track?) : Overlay
    data class RenamePlaylist(val playlist: Playlist) : Overlay
    data class Confirm(
        val message: String,
        val label: String,
        val onYes: () -> Unit
    ) : Overlay

    object Account : Overlay
    object AddMenu : Overlay
}

private sealed interface CoverTarget {
    data class OfTrack(val id: Long) : CoverTarget
    data class OfAlbum(val name: String) : CoverTarget
    data class OfPlaylist(val id: Long) : CoverTarget
}

private data class Detail(
    val kind: String,
    val key: String
)

/* ---------- Main activity ---------- */

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        val auth: AuthBackend = NoAuth

        setContent {
            MusicboxTheme {
                MusicBoxApp(auth)
            }
        }
    }
}

/* ---------- Main application ---------- */

@Composable
fun MusicBoxApp(auth: AuthBackend = NoAuth) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val store = remember { LibraryStore(appContext) }
    val playback = remember { Playback(appContext) }

    DisposableEffect(Unit) {
        onDispose {
            playback.release()
        }
    }

    /* Saved data */

    var library by remember { mutableStateOf<List<Track>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var liked by remember { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(Unit) {
        val d = withContext(Dispatchers.IO) {
            store.load()
        }

        library = d.tracks
        playlists = d.playlists
        liked = d.liked
    }

    fun commit() {
        store.saveAsync(LibraryData(library, playlists, liked))
    }

    /* Screen state */

    var tab by remember { mutableStateOf("Songs") }
    var query by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var banner by remember { mutableStateOf<String?>(null) }
    var full by remember { mutableStateOf(false) }
    var account by remember { mutableStateOf(auth.cached()) }

    /* Playback state */

    var queue by remember { mutableStateOf<List<Track>>(emptyList()) }
    var qi by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableIntStateOf(0) }
    var shuffle by remember { mutableStateOf(false) }
    var repeat by remember { mutableIntStateOf(0) }

    val cur = queue.getOrNull(qi) ?: EmptyTrack
    val hasTrack = cur.id != 0L

    val dur = if (cur.seconds > 0) {
        cur.seconds
    } else {
        max(playback.durationMs / 1000, 1)
    }

    fun flash(msg: String) {
        banner = msg

        scope.launch {
            delay(2400)

            if (banner == msg) {
                banner = null
            }
        }
    }

    /* Playback functions */

    fun loadAt(
        i: Int,
        play: Boolean = true,
        startSec: Int = 0
    ) {
        val t = queue.getOrNull(i) ?: return

        qi = i
        pos = startSec

        playback.skipTo(i, startSec * 1000, play)

        playing = play
    }

    fun startQueue(list: List<Track>, i: Int) {
        if (list.isEmpty()) return

        queue = if (shuffle) {
            listOf(list[i]) +
                    list.filterIndexed { idx, _ -> idx != i }.shuffled()
        } else {
            list
        }

        val startIndex = if (shuffle) 0 else i

        qi = startIndex
        pos = 0

        playback.setQueue(queue, startIndex)

        playing = true
    }

    fun enqueueTrack(track: Track, playNext: Boolean) {
        if (!hasTrack || queue.isEmpty()) {
            queue = listOf(track)
            qi = 0
            pos = 0

            playback.setQueue(queue, 0)

            playing = true
            return
        }

        val insertAt = if (playNext) {
            qi + 1
        } else {
            queue.size
        }

        queue = queue.toMutableList().apply {
            add(insertAt, track)
        }

        playback.addToQueue(track, insertAt)

        flash(
            if (playNext) {
                "Playing next: ${track.title}"
            } else {
                "Added to queue: ${track.title}"
            }
        )
    }

    fun playAll(list: List<Track>, sh: Boolean) {
        if (list.isEmpty()) return

        shuffle = sh

        startQueue(
            list,
            if (sh) Random.nextInt(list.size) else 0
        )
    }

    fun next(auto: Boolean = false) {
        if (queue.isEmpty()) return

        when {
            auto && repeat == 2 -> loadAt(qi)

            qi + 1 < queue.size -> loadAt(qi + 1)

            repeat == 1 -> loadAt(0)

            auto -> {
                playing = false
                pos = 0
            }

            else -> {}
        }
    }

    fun prev() {
        if (queue.isEmpty()) return

        if (pos > 3 || (qi == 0 && repeat != 1)) {
            playback.seekTo(0)
            pos = 0
        } else {
            loadAt(
                if (qi == 0) queue.size - 1 else qi - 1
            )
        }
    }

    fun toggle() {
        if (queue.isEmpty()) return

        if (playing) {
            playback.pause()
            playing = false
        } else if (playback.hasMedia) {
            playback.resume()
            playing = true
        } else {
            loadAt(qi, true, pos)
        }
    }

    fun seek(sec: Int) {
        pos = sec
        playback.seekTo(sec * 1000)
    }

    /* Keep playback state connected */

    SideEffect {
        playback.setRepeatMode(repeat)

        playback.onTrackChanged = { index ->
            qi = index
            pos = 0
        }

        playback.onEnded = {
            playing = false
            pos = 0
        }

        playback.onError = {
            flash(it)
            playing = false
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(400)

            playing = playback.wantsPlay

            if (playback.wantsPlay) {
                pos = playback.positionMs / 1000
            }
        }
    }

    /* Library edits */

    fun toggleLike(id: Long) {
        liked = if (id in liked) {
            liked - id
        } else {
            liked + id
        }

        commit()
    }

    fun createPlaylist(
        name: String,
        ids: List<Long> = emptyList()
    ): Playlist {
        val p = Playlist(store.newId(), name, ids)

        playlists = playlists + p

        commit()

        return p
    }

    fun addToPlaylist(pid: Long, ids: List<Long>) {
        playlists = playlists.map { p ->
            if (p.id == pid) {
                p.copy(
                    trackIds = p.trackIds +
                            ids.filter { it !in p.trackIds }
                )
            } else {
                p
            }
        }

        commit()

        flash(
            "Added to ${
                playlists.firstOrNull { it.id == pid }?.name ?: "playlist"
            }"
        )
    }

    fun removeFromPlaylist(pid: Long, trackId: Long) {
        playlists = playlists.map { p ->
            if (p.id == pid) {
                p.copy(
                    trackIds = p.trackIds.filter { it != trackId }
                )
            } else {
                p
            }
        }

        commit()
    }

    fun deleteTrack(t: Track) {
        val wasCurrent = cur.id == t.id

        library = library.filter { it.id != t.id }

        playlists = playlists.map { p ->
            p.copy(
                trackIds = p.trackIds.filter { it != t.id }
            )
        }

        liked = liked - t.id

        val idx = queue.indexOfFirst { it.id == t.id }

        if (idx >= 0) {
            queue = queue.filterIndexed { i, _ ->
                i != idx
            }

            if (idx < qi) {
                qi--
            }
        }

        if (wasCurrent) {
            playback.stop()
            playing = false
            pos = 0

            qi = qi.coerceAtMost(
                (queue.size - 1).coerceAtLeast(0)
            )
        }

        scope.launch(Dispatchers.IO) {
            t.uri?.path?.let {
                File(it).delete()
            }
        }

        commit()

        flash("Deleted ${t.title}")
    }

    fun applyCover(target: CoverTarget, path: String) {
        when (target) {
            is CoverTarget.OfTrack -> {
                library = library.map {
                    if (it.id == target.id) {
                        it.copy(coverPath = path)
                    } else {
                        it
                    }
                }
            }

            is CoverTarget.OfAlbum -> {
                library = library.map {
                    if (it.album == target.name) {
                        it.copy(coverPath = path)
                    } else {
                        it
                    }
                }
            }

            is CoverTarget.OfPlaylist -> {
                playlists = playlists.map {
                    if (it.id == target.id) {
                        it.copy(coverPath = path)
                    } else {
                        it
                    }
                }
            }
        }

        queue = queue.map { q ->
            library.firstOrNull { it.id == q.id } ?: q
        }

        commit()

        flash("Cover updated")
    }

    /* Importing */

    var importing by remember { mutableStateOf(false) }

    suspend fun runImport(
        uris: List<Uri>,
        playlistName: String?
    ) {
        if (importing) {
            flash("An import is already running")
            return
        }

        if (uris.isEmpty()) {
            flash("No audio files found")
            return
        }

        importing = true
        banner = "Importing ${uris.size} files..."

        val existing = library.map {
            "${it.title}|${it.artist}|${it.album}|${it.seconds}"
        }.toSet()

        val added = Importer.importUris(
            appContext,
            uris,
            existing,
            { store.newId() }
        ) { done, total ->
            banner = "Importing $done of $total..."
        }

        library = library + added

        if (playlistName != null && added.isNotEmpty()) {
            createPlaylist(playlistName, added.map { it.id })
        } else {
            commit()
        }

        importing = false

        flash(
            if (added.isEmpty()) {
                "Nothing new: those songs are already in your library"
            } else {
                "Added ${plural(added.size, "song")}"
            }
        )
    }

    var coverTarget by remember {
        mutableStateOf<CoverTarget?>(null)
    }

    val pickSongs = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                runImport(uris, null)
            }
        }
    }

    val pickFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { tree ->
        if (tree != null) {
            scope.launch {
                banner = "Looking through the folder..."

                val (name, files) = withContext(Dispatchers.IO) {
                    Importer.listAudioInTree(appContext, tree)
                }

                runImport(files, name)
            }
        }
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = coverTarget
        coverTarget = null

        if (uri != null && target != null) {
            scope.launch {
                val path = Importer.importCoverImage(appContext, uri)

                if (path != null) {
                    applyCover(target, path)
                } else {
                    flash("Could not use that image")
                }
            }
        }
    }

    fun chooseCover(target: CoverTarget) {
        coverTarget = target

        pickImage.launch(
            PickVisualMediaRequest(
                ActivityResultContracts.PickVisualMedia.ImageOnly
            )
        )
    }

    BackHandler(enabled = full || detail != null) {
        if (full) {
            full = false
        } else {
            detail = null
        }
    }

    /* What to show */

    val byId = library.associateBy { it.id }
    val likedTracks = library.filter { it.id in liked }

    fun tracksOf(p: Playlist) =
        p.trackIds.mapNotNull { byId[it] }

    ProvideTextStyle(TextStyle(fontFamily = UiFont)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Bg)
                .safeDrawingPadding()
        ) {
            Column(Modifier.fillMaxSize()) {
                TopBar(
                    query = query,
                    onQuery = {
                        query = it

                        if (it.isNotEmpty()) {
                            tab = "Songs"
                            detail = null
                        }
                    },
                    account = account,
                    onAddSongs = {
                        overlay = Overlay.AddMenu
                    },
                    onAccount = {
                        overlay = Overlay.Account
                    }
                )

                Box(Modifier.weight(1f)) {
                    val d = detail

                    val noSongs =
                        "No songs yet. Tap Add songs to bring in audio from your phone or Google Drive."

                    when {
                        d != null && d.kind == "playlist" -> {
                            val p = playlists.firstOrNull {
                                it.id.toString() == d.key
                            }

                            if (p == null) {
                                detail = null
                            } else {
                                val list = tracksOf(p)

                                TrackList(
                                    p.name,
                                    plural(list.size, "song"),
                                    list,
                                    cur,
                                    liked,
                                    "Empty. Use the ⋮ button on any song to add it here.",
                                    { detail = null },
                                    { playAll(list, false) },
                                    { playAll(list, true) },
                                    { startQueue(list, it) },
                                    ::toggleLike,
                                    { overlay = Overlay.SongMenu(it) },
                                    listOf(
                                        "Rename" to {
                                            overlay = Overlay.RenamePlaylist(p)
                                        },
                                        "Cover" to {
                                            chooseCover(
                                                CoverTarget.OfPlaylist(p.id)
                                            )
                                        },
                                        "Delete" to {
                                            overlay = Overlay.Confirm(
                                                "Delete the playlist \"${p.name}\"? Your songs stay in the library.",
                                                "Delete"
                                            ) {
                                                playlists = playlists.filter {
                                                    it.id != p.id
                                                }

                                                commit()
                                                detail = null
                                            }
                                        }
                                    )
                                )
                            }
                        }

                        d != null -> {
                            val list = when (d.kind) {
                                "album" -> library.filter {
                                    it.album == d.key
                                }

                                "artist" -> library.filter {
                                    it.artist == d.key
                                }

                                else -> likedTracks
                            }

                            val title = if (d.kind == "liked") {
                                "Liked songs"
                            } else {
                                d.key
                            }

                            TrackList(
                                title,
                                plural(list.size, "song"),
                                list,
                                cur,
                                liked,
                                "Nothing here yet.",
                                { detail = null },
                                { playAll(list, false) },
                                { playAll(list, true) },
                                { startQueue(list, it) },
                                ::toggleLike,
                                { overlay = Overlay.SongMenu(it) },
                                if (d.kind == "album") {
                                    listOf(
                                        "Change cover" to {
                                            chooseCover(
                                                CoverTarget.OfAlbum(d.key)
                                            )
                                        }
                                    )
                                } else {
                                    emptyList()
                                }
                            )
                        }

                        tab == "Albums" -> {
                            val albums = library.groupBy {
                                it.album
                            }.toList()

                            CardGrid(
                                "Albums",
                                albums.map { (name, ts) ->
                                    GridCard(
                                        CoverSpec(
                                            ts.first().id,
                                            name,
                                            ts.firstNotNullOfOrNull {
                                                it.coverPath
                                            }
                                        ),
                                        name,
                                        ts.first().artist
                                    )
                                },
                                noSongs
                            ) {
                                detail = Detail(
                                    "album",
                                    albums[it].first
                                )
                            }
                        }

                        tab == "Artists" -> {
                            val artists = library.groupBy {
                                it.artist
                            }.toList()

                            CardGrid(
                                "Artists",
                                artists.map { (name, ts) ->
                                    GridCard(
                                        CoverSpec(
                                            ts.first().id,
                                            name,
                                            ts.firstNotNullOfOrNull {
                                                it.coverPath
                                            }
                                        ),
                                        name,
                                        plural(ts.size, "song")
                                    )
                                },
                                noSongs
                            ) {
                                detail = Detail(
                                    "artist",
                                    artists[it].first
                                )
                            }
                        }

                        tab == "Playlists" -> {
                            val cards =
                                listOf(
                                    GridCard(
                                        CoverSpec(0L, "♥", null),
                                        "Liked songs",
                                        plural(likedTracks.size, "song")
                                    )
                                ) +
                                        playlists.map { p ->
                                            GridCard(
                                                CoverSpec(
                                                    p.id,
                                                    p.name,
                                                    p.coverPath
                                                        ?: tracksOf(p).firstNotNullOfOrNull {
                                                            it.coverPath
                                                        }
                                                ),
                                                p.name,
                                                plural(p.trackIds.size, "song")
                                            )
                                        }

                            CardGrid(
                                "Playlists",
                                cards,
                                "",
                                "New playlist" to {
                                    overlay = Overlay.NewPlaylist(null)
                                }
                            ) { i ->
                                detail = if (i == 0) {
                                    Detail("liked", "")
                                } else {
                                    Detail(
                                        "playlist",
                                        playlists[i - 1].id.toString()
                                    )
                                }
                            }
                        }

                        tab == "Queue" -> {
                            TrackList(
                                title = "Queue",
                                sub = "${(queue.size - qi - 1).coerceAtLeast(0)} up next",
                                list = queue,
                                current = cur,
                                liked = liked,
                                empty = "Play a song and the rest of its list lands here.",
                                onBack = null,
                                onPlay = {},
                                onShuffle = {},
                                onPick = { loadAt(it) },
                                onLike = ::toggleLike,
                                onMore = {
                                    overlay = Overlay.SongMenu(it)
                                },
                                showActions = false,

                                extras = if (queue.size > qi + 1) {
                                    listOf(
                                        "Clear upcoming" to {
                                            queue = queue.take(qi + 1)
                                            playback.clearUpcoming()
                                            flash("Queue cleared")
                                        }
                                    )
                                } else {
                                    emptyList()
                                },

                                onRemove = { index ->
                                    if (index > qi) {
                                        playback.removeFromQueue(index)

                                        queue = queue.toMutableList().apply {
                                            removeAt(index)
                                        }

                                        flash("Removed from queue")
                                    }
                                }
                            )
                        }

                        else -> {
                            val q = query.trim()

                            val list = if (q.isEmpty()) {
                                library
                            } else {
                                library.filter {
                                    it.title.contains(q, true) ||
                                            it.artist.contains(q, true) ||
                                            it.album.contains(q, true)
                                }
                            }

                            TrackList(
                                if (q.isEmpty()) "Songs" else "Results for $q",
                                plural(list.size, "song"),
                                list,
                                cur,
                                liked,
                                if (q.isEmpty()) noSongs else "No matches.",
                                null,
                                { playAll(list, false) },
                                { playAll(list, true) },
                                { startQueue(list, it) },
                                ::toggleLike,
                                { overlay = Overlay.SongMenu(it) }
                            )
                        }
                    }
                }

                if (hasTrack) {
                    MiniPlayer(
                        cur,
                        dur,
                        playing,
                        pos,
                        { toggle() },
                        { next() },
                        { full = true }
                    )
                }

                BottomNav(tab) {
                    tab = it
                    detail = null
                }
            }

            if (full && hasTrack) {
                NowPlaying(
                    cur,
                    dur,
                    playing,
                    pos,
                    shuffle,
                    repeat,
                    cur.id in liked,
                    onClose = { full = false },
                    onToggle = { toggle() },
                    onNext = { next() },
                    onPrev = { prev() },
                    onShuffle = { shuffle = !shuffle },
                    onRepeat = { repeat = (repeat + 1) % 3 },
                    onSeek = { seek(it) },
                    onLike = { toggleLike(cur.id) }
                )
            }

            banner?.let { msg ->
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = 10.dp,
                            start = 16.dp,
                            end = 16.dp
                        )
                        .neuRaised(20.dp, 4.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        msg,
                        color = TextMain,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        /* Dialogs */

        when (val o = overlay) {
            null -> {}

            is Overlay.AddMenu -> {
                MenuPanel(
                    "Add to MusicBox",
                    listOf(
                        MenuItem("Songs from files or Google Drive") {
                            pickSongs.launch(
                                arrayOf("audio/*", "application/ogg")
                            )
                        },
                        MenuItem("A folder as a playlist") {
                            pickFolder.launch(null)
                        }
                    )
                ) {
                    overlay = null
                }
            }

            is Overlay.SongMenu -> {
                val t = o.track
                val inPlaylist = detail?.takeIf {
                    it.kind == "playlist"
                }

                MenuPanel(
                    t.title,
                    buildList {
                        add(
                            MenuItem("Play next") {
                                enqueueTrack(t, true)
                                overlay = null
                            }
                        )

                        add(
                            MenuItem("Add to queue") {
                                enqueueTrack(t, false)
                                overlay = null
                            }
                        )

                        add(
                            MenuItem("Add to playlist") {
                                overlay = Overlay.PickPlaylist(t)
                            }
                        )

                        add(
                            MenuItem("Change cover image") {
                                chooseCover(
                                    CoverTarget.OfTrack(t.id)
                                )
                            }
                        )

                        if (inPlaylist != null) {
                            add(
                                MenuItem("Remove from this playlist") {
                                    removeFromPlaylist(
                                        inPlaylist.key.toLong(),
                                        t.id
                                    )
                                }
                            )
                        }

                        add(
                            MenuItem("Delete song", danger = true) {
                                overlay = Overlay.Confirm(
                                    "Delete \"${t.title}\"? The copy stored in MusicBox is removed.",
                                    "Delete"
                                ) {
                                    deleteTrack(t)
                                }
                            }
                        )
                    }
                ) {
                    overlay = null
                }
            }

            is Overlay.PickPlaylist -> {
                MenuPanel(
                    "Add to playlist",
                    buildList {
                        playlists.forEach { p ->
                            add(
                                MenuItem(p.name) {
                                    addToPlaylist(
                                        p.id,
                                        listOf(o.track.id)
                                    )
                                }
                            )
                        }

                        add(
                            MenuItem("New playlist...") {
                                overlay = Overlay.NewPlaylist(o.track)
                            }
                        )
                    }
                ) {
                    overlay = null
                }
            }

            is Overlay.NewPlaylist -> {
                NamePanel(
                    "New playlist",
                    "",
                    "Create",
                    { name ->
                        createPlaylist(
                            name,
                            listOfNotNull(o.withTrack?.id)
                        )

                        overlay = null
                        flash("Created $name")
                    }
                ) {
                    overlay = null
                }
            }

            is Overlay.RenamePlaylist -> {
                NamePanel(
                    "Rename playlist",
                    o.playlist.name,
                    "Save",
                    { name ->
                        playlists = playlists.map {
                            if (it.id == o.playlist.id) {
                                it.copy(name = name)
                            } else {
                                it
                            }
                        }

                        commit()
                        overlay = null
                    }
                ) {
                    overlay = null
                }
            }

            is Overlay.Confirm -> {
                ConfirmPanel(
                    o.message,
                    o.label,
                    o.onYes
                ) {
                    overlay = null
                }
            }

            is Overlay.Account -> {
                val activity = remember(context) {
                    context.findActivity()
                }

                AccountPanel(
                    account,
                    auth.configured,
                    onSignIn = {
                        if (activity != null) {
                            scope.launch {
                                val a = auth.signIn(activity)

                                if (a != null) {
                                    account = a
                                    flash("Signed in as ${a.name}")
                                } else {
                                    flash("Sign-in was cancelled or failed")
                                }
                            }
                        }
                    },
                    onSignOut = {
                        scope.launch {
                            auth.signOut()
                            account = null
                            flash("Signed out")
                        }
                    },
                    onDismiss = {
                        overlay = null
                    }
                )
            }
        }
    }
}
