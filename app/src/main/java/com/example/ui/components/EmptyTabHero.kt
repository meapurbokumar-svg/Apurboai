package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalApurboPalette

private data class QuickCapabilityCard(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val prompt: String? = null,
    val opensPhotoPicker: Boolean = false
)

@Composable
fun EmptyTabHero(
    onPromptSelected: (String) -> Unit,
    onFillPrompt: (String) -> Unit,
    onPickPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalApurboPalette.current

    val cards = listOf(
        QuickCapabilityCard(
            title = "Analyze Photo",
            subtitle = "Upload & ask anything",
            icon = Icons.Rounded.ImageSearch,
            tint = Color(0xFF06B6D4),
            opensPhotoPicker = true
        ),
        QuickCapabilityCard(
            title = "Write & Debug Code",
            subtitle = "Kotlin, Python, Web",
            icon = Icons.Rounded.Code,
            tint = Color(0xFF3B82F6),
            prompt = "Help me write or debug code. Ask me what language and feature I want to build."
        ),
        QuickCapabilityCard(
            title = "Translate BN ↔ EN",
            subtitle = "Natural & accurate",
            icon = Icons.Rounded.Translate,
            tint = Color(0xFF10B981),
            prompt = "Translate the following into natural Bengali and English: "
        ),
        QuickCapabilityCard(
            title = "Explain Simply",
            subtitle = "Study tutor & notes",
            icon = Icons.Rounded.MenuBook,
            tint = Color(0xFFF59E0B),
            prompt = "Teach me a difficult topic in very simple steps. What should we learn today?"
        ),
        QuickCapabilityCard(
            title = "Solve Math",
            subtitle = "Step-by-step solutions",
            icon = Icons.Rounded.Calculate,
            tint = Color(0xFFEC4899),
            prompt = "Solve this math problem step by step: "
        ),
        QuickCapabilityCard(
            title = "Creative Ideas",
            subtitle = "Captions, plans & emails",
            icon = Icons.Rounded.AutoAwesome,
            tint = Color(0xFF8B5CF6),
            prompt = "Give me 5 fresh, creative ideas for a cool social media post or weekend project."
        )
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(138.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.glowPrimary,
                                palette.glowSecondary,
                                Color.Transparent
                            )
                        )
                    )
            )
            ApurboLogoBadge(
                size = 86.dp,
                showAccentRing = true,
                ringWidth = 2.5.dp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Ask Apurbo anything",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Smart chat in English or বাংলা • Upload photos • New tabs",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp)
        )

        Spacer(modifier = Modifier.height(22.dp))

        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            cards.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { card ->
                        CapabilityCardItem(
                            card = card,
                            onClick = {
                                when {
                                    card.opensPhotoPicker -> onPickPhoto()
                                    card.prompt != null && card.prompt.endsWith(": ") -> onFillPrompt(card.prompt)
                                    card.prompt != null -> onPromptSelected(card.prompt)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun CapabilityCardItem(
    card: QuickCapabilityCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("quick_card_${card.title.lowercase().replace(" ", "_")}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(card.tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = card.icon,
                contentDescription = card.title,
                tint = card.tint,
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = card.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = card.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
