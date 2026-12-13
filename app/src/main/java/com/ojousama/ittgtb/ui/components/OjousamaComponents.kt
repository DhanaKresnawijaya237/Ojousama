package com.ojousama.ittgtb.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.ojousama.ittgtb.auth.AuthProviderKind
import com.ojousama.ittgtb.ui.ToastMessage
import com.ojousama.ittgtb.ui.ToastTone
import com.ojousama.ittgtb.ui.theme.Amber400
import com.ojousama.ittgtb.ui.theme.Coral400
import com.ojousama.ittgtb.ui.theme.Coral500
import com.ojousama.ittgtb.ui.theme.Mint300
import com.ojousama.ittgtb.ui.theme.Mint400
import com.ojousama.ittgtb.ui.theme.Moon300
import com.ojousama.ittgtb.ui.theme.Moon400
import com.ojousama.ittgtb.ui.theme.Moon500
import com.ojousama.ittgtb.ui.theme.Obsidian800
import com.ojousama.ittgtb.ui.theme.Obsidian850
import com.ojousama.ittgtb.ui.theme.Obsidian900
import com.ojousama.ittgtb.ui.theme.Obsidian950
import com.ojousama.ittgtb.ui.theme.ObsidianBg
import com.ojousama.ittgtb.ui.theme.Slate300
import com.ojousama.ittgtb.ui.theme.Slate400
import com.ojousama.ittgtb.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-screen OLED obsidian canvas with subtle top-center moonlight glow & bottom-right coral glow,
 * matching the prototype body background.
 */
@Composable
fun NightBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Moon500.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.5f, -size.height * 0.06f),
                        radius = size.width * 1.15f,
                    ),
                    radius = size.width * 1.15f,
                    center = Offset(size.width * 0.5f, -size.height * 0.06f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Coral500.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.96f),
                        radius = size.width * 0.95f,
                    ),
                    radius = size.width * 0.95f,
                    center = Offset(size.width * 0.88f, size.height * 0.96f),
                )
            },
        content = content,
    )
}

enum class NightCardVariant {
    GLASS,
    BREACH,
    SLEEP,
    DEGRADED,
    REVOKED,
}

@Composable
fun NightCard(
    modifier: Modifier = Modifier,
    variant: NightCardVariant = NightCardVariant.GLASS,
    cornerRadius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = when (variant) {
        NightCardVariant.GLASS -> Brush.linearGradient(
            listOf(Obsidian850.copy(alpha = 0.90f), Obsidian850.copy(alpha = 0.86f))
        )
        NightCardVariant.BREACH -> Brush.linearGradient(
            colors = listOf(Coral500.copy(alpha = 0.16f), Obsidian850.copy(alpha = 0.96f)),
            start = Offset.Zero,
            end = Offset(500f, 500f),
        )
        NightCardVariant.SLEEP -> Brush.linearGradient(
            colors = listOf(Mint400.copy(alpha = 0.08f), Obsidian850.copy(alpha = 0.94f)),
            start = Offset.Zero,
            end = Offset(500f, 500f),
        )
        NightCardVariant.DEGRADED -> Brush.linearGradient(
            colors = listOf(Amber400.copy(alpha = 0.10f), Obsidian850.copy(alpha = 0.94f)),
            start = Offset.Zero,
            end = Offset(500f, 500f),
        )
        NightCardVariant.REVOKED -> Brush.linearGradient(
            colors = listOf(Coral500.copy(alpha = 0.10f), Obsidian850.copy(alpha = 0.95f)),
            start = Offset.Zero,
            end = Offset(500f, 500f),
        )
    }
    val borderColor = when (variant) {
        NightCardVariant.GLASS -> Color.White.copy(alpha = 0.07f)
        NightCardVariant.BREACH -> Coral400.copy(alpha = 0.36f)
        NightCardVariant.SLEEP -> Mint400.copy(alpha = 0.18f)
        NightCardVariant.DEGRADED -> Amber400.copy(alpha = 0.26f)
        NightCardVariant.REVOKED -> Coral500.copy(alpha = 0.28f)
    }

    val baseMod = modifier
        .clip(shape)
        .background(bgBrush, shape)
        .border(1.dp, borderColor, shape)
    val finalMod = if (onClick != null) baseMod.clickable(onClick = onClick) else baseMod

    Column(modifier = finalMod, content = content)
}

@Composable
fun PulsingDot(
    color: Color,
    size: Dp = 7.dp,
    pulsing: Boolean = true,
) {
    if (!pulsing) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color),
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "pulse")
    val anim by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )
    val scale = 0.82f + (anim - 0.45f) / 0.55f * 0.18f
    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .alpha(anim)
            .clip(CircleShape)
            .background(color),
    )
}

// Tiny in-memory caches so avatars and installed app icons never flicker or refetch on recomposition
private object ImageBitmapCaches {
    val remotePhotos = LruCache<String, ImageBitmap>(12)
    val appIcons = LruCache<String, ImageBitmap>(120)
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}

/**
 * Self avatar: prefers local picked photo -> Google photoUrl -> Guest icon or gradient initials,
 * with a tiny online mint dot at bottom-right matching prototype `renderUserAvatar`.
 */
@Composable
fun UserAvatar(
    username: String?,
    providerKind: AuthProviderKind,
    localAvatarPath: String?,
    avatarVersion: Long,
    remotePhotoUrl: String?,
    size: Dp = 38.dp,
    cornerRadius: Dp = 12.dp,
    showOnlineDot: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    var bitmap by remember(localAvatarPath, avatarVersion, remotePhotoUrl) {
        mutableStateOf(
            if (localAvatarPath == null && remotePhotoUrl != null) {
                ImageBitmapCaches.remotePhotos.get(remotePhotoUrl)
            } else {
                null
            }
        )
    }

    LaunchedEffect(localAvatarPath, avatarVersion, remotePhotoUrl) {
        val loaded = withContext(Dispatchers.IO) {
            if (!localAvatarPath.isNullOrBlank()) {
                val f = File(localAvatarPath)
                if (f.exists()) {
                    BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
                } else null
            } else if (!remotePhotoUrl.isNullOrBlank()) {
                ImageBitmapCaches.remotePhotos.get(remotePhotoUrl) ?: runCatching {
                    val req = Request.Builder().url(remotePhotoUrl).build()
                    ImageBitmapCaches.httpClient.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) return@use null
                        val bytes = res.body?.bytes() ?: return@use null
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                }.getOrNull()?.also { ImageBitmapCaches.remotePhotos.put(remotePhotoUrl, it) }
            } else {
                null
            }
        }
        bitmap = loaded
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(size)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .border(1.dp, Moon400.copy(alpha = 0.38f), shape),
            )
        } else if (providerKind == AuthProviderKind.GUEST) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(Obsidian800, shape)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Guest avatar",
                    tint = Moon300,
                    modifier = Modifier.size(size * 0.5f),
                )
            }
        } else {
            FriendInitialsAvatar(
                username = username ?: "oj",
                size = size,
                cornerRadius = cornerRadius,
            )
        }

        if (showOnlineDot && providerKind != AuthProviderKind.GUEST) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Obsidian950)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Mint400),
                )
            }
        }
    }
}

private val friendAvatarPalettes = listOf(
    Triple(Color(0x4DF43F5E), Color(0x33D946EF), Color(0xFFFECDD3)), // rose -> fuchsia
    Triple(Color(0x40F59E0B), Color(0x40F43F5E), Color(0xFFFDE68A)), // amber -> rose
    Triple(Color(0x4D6366F1), Color(0x330EA5E9), Color(0xFFC7D2FE)), // indigo -> sky
    Triple(Color(0x4010B981), Color(0x3314B8A6), Color(0xFFA7F3D0)), // emerald -> teal
    Triple(Color(0x4D7C8CFF), Color(0x336366F1), Color(0xFFC7D2FE)), // moon -> indigo
    Triple(Color(0x40FBBF24), Color(0x26EAB308), Color(0xFFFDE68A)), // amber -> gold
)

@Composable
fun FriendInitialsAvatar(
    username: String,
    size: Dp = 44.dp,
    cornerRadius: Dp = 16.dp,
) {
    val clean = username.trim().removePrefix("@")
    val initials = clean.split("_", ".", "-")
        .filter { it.isNotBlank() }
        .let { parts ->
            when {
                parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
                clean.length >= 2 -> clean.take(2)
                clean.isNotEmpty() -> clean.take(1)
                else -> "?"
            }
        }
        .uppercase()
    val palette = friendAvatarPalettes[abs(clean.hashCode()) % friendAvatarPalettes.size]
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(listOf(palette.first, palette.second)),
                shape = shape,
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = palette.third,
            fontSize = (size.value * 0.34f).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Loads the real Android launcher icon for an installed package on Dispatchers.IO with caching. */
@Composable
fun InstalledAppIcon(
    packageName: String,
    size: Dp = 36.dp,
) {
    val context = LocalContext.current
    var iconBitmap by remember(packageName) {
        mutableStateOf(ImageBitmapCaches.appIcons.get(packageName))
    }

    LaunchedEffect(packageName) {
        if (iconBitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    drawable.toBitmap(width = 72, height = 72).asImageBitmap()
                }.getOrNull()
            }
            if (loaded != null) {
                ImageBitmapCaches.appIcons.put(packageName, loaded)
                iconBitmap = loaded
            }
        }
    }

    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Obsidian800, shape)
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape),
        contentAlignment = Alignment.Center,
    ) {
        val img = iconBitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = Moon300,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Auto-dismissing floating toast matching prototype `#toast-container`. */
@Composable
fun FloatingToastHost(
    toast: ToastMessage?,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(toast?.id) {
        val current = toast ?: return@LaunchedEffect
        delay(3200L)
        onDismiss(current.id)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, start = 18.dp, end = 18.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
        ) {
            toast?.let { msg ->
                val (borderColor, textColor) = when (msg.tone) {
                    ToastTone.DEFAULT -> Moon400.copy(alpha = 0.35f) to TextPrimary
                    ToastTone.SUCCESS -> Mint400.copy(alpha = 0.42f) to Mint300
                    ToastTone.WARN -> Amber400.copy(alpha = 0.42f) to Color(0xFFFEF3C7)
                    ToastTone.ERROR -> Coral400.copy(alpha = 0.45f) to Color(0xFFFFE4E6)
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Obsidian800.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, borderColor),
                    shadowElevation = 14.dp,
                ) {
                    Text(
                        text = msg.text,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

/** Floating 3-tab glass bottom navigation bar matching prototype `#bottom-nav`. */
@Composable
fun FloatingBottomNavBar(
    selectedTab: Int,
    hasBreachingFriend: Boolean,
    setupIncomplete: Boolean,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Obsidian900.copy(alpha = 0.92f), shape)
                .border(1.dp, Color.White.copy(alpha = 0.09f), shape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FloatingNavItem(
                label = "Friends",
                icon = Icons.Rounded.Group,
                selected = selectedTab == 0,
                badgeColor = if (hasBreachingFriend) Coral400 else null,
                badgePulse = true,
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f),
            )
            FloatingNavItem(
                label = "Stats",
                icon = Icons.Rounded.BarChart,
                selected = selectedTab == 1,
                badgeColor = null,
                badgePulse = false,
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1f),
            )
            FloatingNavItem(
                label = "Profile",
                icon = Icons.Rounded.Tune,
                selected = selectedTab == 2,
                badgeColor = if (setupIncomplete) Amber400 else null,
                badgePulse = false,
                onClick = { onSelectTab(2) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FloatingNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeColor: Color?,
    badgePulse: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemShape = RoundedCornerShape(14.dp)
    val contentColor = if (selected) Moon300 else Slate400
    Box(
        modifier = modifier
            .clip(itemShape)
            .background(if (selected) Moon500.copy(alpha = 0.20f) else Color.Transparent, itemShape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                if (badgeColor != null) {
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(start = 14.dp)) {
                        PulsingDot(color = badgeColor, size = 7.dp, pulsing = badgePulse)
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OjousamaBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Obsidian900,
        contentColor = TextPrimary,
        scrimColor = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            content = content,
        )
    }
}

@Composable
fun SheetHeader(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Slate400,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Obsidian800)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = Slate300,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

fun formatDuration(totalSeconds: Long): String {
    val sec = totalSeconds.coerceAtLeast(0L)
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) {
        "%dh %02dm".format(h, m)
    } else {
        "%dm %02ds".format(m, s)
    }
}

fun formatCompactMin(totalSeconds: Long): String {
    val m = (totalSeconds / 60.0).roundToInt().coerceAtLeast(0)
    return if (m >= 60) {
        val h = m / 60
        val rem = m % 60
        if (rem > 0) "${h}h ${rem}m" else "${h}h"
    } else {
        "${m}m"
    }
}
