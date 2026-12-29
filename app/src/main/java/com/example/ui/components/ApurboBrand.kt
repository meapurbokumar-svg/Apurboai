package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.LocalApurboPalette

/**
 * Circular black-and-white Apurbo logo badge using the exact generated brand emblem
 * matching the launcher icon, with an optional colorful halo ring.
 */
@Composable
fun ApurboLogoBadge(
    size: Dp,
    modifier: Modifier = Modifier,
    showAccentRing: Boolean = false,
    ringWidth: Dp = 2.dp
) {
    val palette = LocalApurboPalette.current
    val outerModifier = if (showAccentRing) {
        modifier
            .size(size)
            .shadow(
                elevation = if (size >= 64.dp) 18.dp else 6.dp,
                shape = CircleShape,
                ambientColor = palette.gradientStart.copy(alpha = 0.45f),
                spotColor = palette.gradientEnd.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .background(palette.accentBrush)
            .padding(ringWidth)
    } else {
        modifier
            .size(size)
            .clip(CircleShape)
            .border(
                width = 1.dp,
                color = if (palette.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f),
                shape = CircleShape
            )
    }

    Box(
        modifier = outerModifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(BrandBlack),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.apurbo_logo_icon_1798536359360),
                contentDescription = stringResource(R.string.cd_apurbo_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
fun subtleCardBorderColor(): Color = MaterialTheme.colorScheme.outlineVariant
