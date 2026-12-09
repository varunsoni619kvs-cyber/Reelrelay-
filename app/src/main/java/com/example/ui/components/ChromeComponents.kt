package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrushedAluminum
import com.example.ui.theme.DarkInk
import com.example.ui.theme.LiveSilverSage
import com.example.ui.theme.LiveSilverSageContainer
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.ReelRelayGradients
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.TestSilverBlue
import com.example.ui.theme.TestSilverBlueContainer

@Composable
fun MetallicCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val baseModifier = modifier
        .clip(shape)
        .background(if (elevated) ReelRelayGradients.ElevatedCardSurface else ReelRelayGradients.CardSurface)
        .border(1.dp, ReelRelayGradients.MetallicBorderBrush, shape)
        .let { mod ->
            if (onClick != null) mod.clickable(onClick = onClick) else mod
        }

    Column(
        modifier = baseModifier.padding(16.dp),
        content = content
    )
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    showDot: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun LiveStatusPill(enabled: Boolean, modifier: Modifier = Modifier) {
    if (enabled) {
        StatusPill(
            label = "ACTIVE",
            containerColor = LiveSilverSageContainer,
            contentColor = LiveSilverSage,
            showDot = true,
            modifier = modifier
        )
    } else {
        StatusPill(
            label = "PAUSED",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = BrushedAluminum,
            showDot = true,
            modifier = modifier
        )
    }
}

@Composable
fun SourcePill(isInstagram: Boolean, modifier: Modifier = Modifier) {
    StatusPill(
        label = if (isInstagram) "INSTAGRAM" else "REEL LINK",
        containerColor = if (isInstagram) TestSilverBlueContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (isInstagram) TestSilverBlue else BrushedAluminum,
        modifier = modifier
    )
}

@Composable
fun DmPreviewBubble(
    formattedDm: String,
    publicReply: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                tint = BrushedAluminum,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "DM PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = SteelMuted
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp))
                .background(ReelRelayGradients.ElevatedCardSurface)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp)
                )
                .padding(12.dp)
        ) {
            Text(
                text = formattedDm.ifBlank { "Your custom DM message and link will appear here." },
                style = MaterialTheme.typography.bodyMedium,
                color = if (formattedDm.isBlank()) SteelMuted else PlatinumSilver
            )
        }

        if (!publicReply.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "COMMENT REPLY:",
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelMuted
                )
                Text(
                    text = publicReply,
                    style = MaterialTheme.typography.bodySmall,
                    color = BrushedAluminum
                )
            }
        }
    }
}

@Composable
fun SilverPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(
                if (enabled) ReelRelayGradients.SilverPrimaryButton
                else ReelRelayGradients.ElevatedCardSurface
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) DarkInk else SteelMuted,
            fontWeight = FontWeight.SemiBold
        )
    }
}
