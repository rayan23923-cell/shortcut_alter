package com.shortcutalter.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A soft light band sweeping across, the quiet "still loading" cue. */
fun Modifier.shimmer(): Modifier = composed {
    val glass = LocalGlass.current
    val t by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = -1f, targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )
    val highlight = if (glass.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.55f)
    drawWithContent {
        drawContent()
        val x = size.width * t
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, highlight, Color.Transparent),
                start = Offset(x - size.width * 0.4f, 0f),
                end = Offset(x + size.width * 0.4f, size.height),
            ),
        )
    }
}

@Composable
private fun Bone(width: Dp?, height: Dp, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    val base = if (glass.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    Box(
        (if (width != null) modifier.width(width) else modifier.fillMaxWidth())
            .height(height)
            .clip(SmoothCornerShape(height / 2.6f))
            .background(base),
    )
}

/** Placeholder rows of glass cards, shown the instant a screen is opened until it's built. */
@Composable
fun SkeletonList(modifier: Modifier = Modifier, rows: Int = 6, withHeader: Boolean = false) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (withHeader) {
            Spacer(Modifier.height(18.dp))
            Bone(160.dp, 30.dp, Modifier.padding(horizontal = 4.dp))
            Bone(null, 52.dp)
        }
        repeat(rows) {
            Row(
                Modifier.fillMaxWidth().glass(SmoothCornerShape(22.dp)).shimmer().padding(16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(SmoothCornerShape(12.dp)).background(LocalGlass.current.accent.copy(alpha = 0.12f)))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bone(140.dp, 14.dp)
                    Bone(90.dp, 10.dp)
                }
            }
        }
    }
}

/** Two columns of placeholder tiles, for grid screens (store, widgets). */
@Composable
fun SkeletonGrid(modifier: Modifier = Modifier, rows: Int = 3) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) {
                    Column(
                        Modifier.weight(1f).height(150.dp).glass(SmoothCornerShape(24.dp)).shimmer().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(42.dp).clip(SmoothCornerShape(12.dp)).background(LocalGlass.current.accent.copy(alpha = 0.12f)))
                        Bone(null, 14.dp)
                        Bone(80.dp, 10.dp)
                    }
                }
            }
        }
    }
}

/** What a tab shows during the moment its screen is being built for the first time. */
@Composable
fun TabSkeleton(grid: Boolean) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Spacer(Modifier.height(18.dp))
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Bone(150.dp, 30.dp)
            Bone(null, 52.dp, Modifier.shimmer())
        }
        Spacer(Modifier.height(16.dp))
        if (grid) SkeletonGrid() else SkeletonList(rows = 6)
    }
}
