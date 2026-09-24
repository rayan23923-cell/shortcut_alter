package com.shortcutalter.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * UI Redesign Phase ج (docs/UI_REDESIGN_PLAN.md) — the first-launch welcome screen, shown
 * once (see [com.shortcutalter.app.trigger.OnboardingStore]). Its own fixed dark gradient
 * background, independent of light/dark system theme — matching the reference mockup's
 * always-dark onboarding look, the one screen in this app where that's intentional rather
 * than a light/dark theming gap.
 */
@Composable
fun OnboardingScreen(onStart: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B1640), Color(0xFF0F0F1A)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF7A5AF8), Color(0xFF4A7DFF)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(56.dp))
            }

            Spacer(Modifier.height(32.dp))
            Text(
                "My Shortcuts",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Voice commands for an easier life",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFB4B2FF),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Use your voice to run your shortcuts and get things done quickly and easily.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFA8A8C0),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(48.dp))
            Button(
                onClick = onStart,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B1640)),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text("Start Now", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        }
    }
}
