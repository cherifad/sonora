// Sonora, a fork of Myspoti, GPL-3.0.
package com.adlen.sonora.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.adlen.sonora.app.ui.theme.AppAccent
import com.adlen.sonora.app.ui.theme.AppText
import com.adlen.sonora.app.ui.theme.tone

/**
 * A Classic-look filter chip: the app's capsule, the look's height, the accent when selected.
 * The Immersive look draws the same control with [com.adlen.sonora.app.ui.immersive.screens.ImmersiveChip].
 * Chips are the one touch-target exception: keep the capsule, at least 48 dp wide, 8 dp apart.
 */
@Composable
fun ClassicChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(min = 48.dp)
            .pressable(0.96f) { onClick() }
            .clip(RoundedCornerShape(50))
            .background(if (selected) AppAccent else tone(0xFF2A2A2A))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else AppText,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
