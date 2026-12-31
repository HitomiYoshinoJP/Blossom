package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BreastShape
import com.example.data.model.FitScanRecord
import com.example.data.model.HrtStage
import com.example.data.model.UserFitProfile
import com.example.viewmodel.ConciergeMessage
import com.example.viewmodel.ConciergeUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConciergeScreen(
    conciergeState: ConciergeUiState,
    latestScan: FitScanRecord?,
    profile: UserFitProfile,
    onSendMessage: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val hrtStage = HrtStage.fromRaw(profile.hrtStage)

    val quickPrompts = remember(latestScan, hrtStage) {
        when {
            hrtStage != HrtStage.NONE && latestScan != null -> listOf(
                "Best flattering cuts for ${hrtStage.chipLabel} in ${latestScan.usSize}?",
                "How do I avoid top cup gaping on a wider-set or developing shape?",
                "Stretch-lace & wireless bras that adapt as I grow on HRT",
                "When should I use a band extender vs sister size ${latestScan.sisterSizeUp}?",
            )
            hrtStage != HrtStage.NONE -> listOf(
                "Best comfortable bras for ${hrtStage.chipLabel} development?",
                "How to fit a broader ribcage without cups gaping at the top?",
                "Shallow plunge vs wireless bralette during early HRT growth",
                "How often should I re-scan my size as HRT progresses?",
            )
            latestScan != null -> listOf(
                "Best bra cuts for my ${BreastShape.fromRaw(latestScan.breastShape).displayName} ${latestScan.usSize} shape?",
                "When should I choose sister size ${latestScan.sisterSizeDown} vs ${latestScan.sisterSizeUp}?",
                "Recommend strapless & T-shirt bras for ${latestScan.projectionLevel.lowercase()} projection",
                "How do UK vs US brands fit in ${latestScan.ukSize}?",
            )
            else -> listOf(
                "How do I tell if my bra band is too loose?",
                "Best bra styles for early HRT growth & shallow projection?",
                "Explain sister sizing & when to use it",
                "What should I wear for an accurate clothed CV selfie?",
            )
        }
    }

    LaunchedEffect(conciergeState.messages.size, conciergeState.streamingText) {
        val total = conciergeState.messages.size + if (conciergeState.streamingText != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "AI Fit Concierge",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = when {
                            latestScan != null && hrtStage != HrtStage.NONE ->
                                "Tailored to ${latestScan.usSize} · ${hrtStage.chipLabel} · ${BreastShape.fromRaw(latestScan.breastShape).displayName}"
                            latestScan != null ->
                                "Tailored to your ${latestScan.usSize} · ${BreastShape.fromRaw(latestScan.breastShape).displayName} Passport"
                            hrtStage != HrtStage.NONE ->
                                "Affirming fit guidance tailored to ${hrtStage.chipLabel}"
                            else ->
                                "Ask anything about sizing, HRT growth, shapes, cuts & brands"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (conciergeState.messages.isEmpty() && conciergeState.streamingText == null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Private Couture Consultation",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Tap a curated question below or type your own fit question to get personalized guidance from Gemini AI.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    quickPrompts.forEach { prompt ->
                                        AssistChip(
                                            onClick = { onSendMessage(prompt) },
                                            label = { Text(prompt, style = MaterialTheme.typography.bodySmall) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(conciergeState.messages, key = { it.id }) { msg ->
                    ChatBubble(message = msg)
                }

                val streaming = conciergeState.streamingText
                if (streaming != null) {
                    item(key = "streaming_bubble") {
                        ChatBubble(
                            message = ConciergeMessage(
                                id = "streaming",
                                isUser = false,
                                text = streaming
                            )
                        )
                    }
                } else if (conciergeState.isLoading) {
                    item(key = "loading_bubble") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Concierge is tailoring your advice...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (conciergeState.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = conciergeState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Composer Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    placeholder = { Text("Ask about cuts, straps, brands...") },
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("concierge_message_input")
                )
                Surface(
                    shape = CircleShape,
                    color = if (draft.isNotBlank() && !conciergeState.isLoading) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank() && !conciergeState.isLoading) {
                                onSendMessage(draft)
                                draft = ""
                            }
                        },
                        enabled = draft.isNotBlank() && !conciergeState.isLoading,
                        modifier = Modifier.testTag("concierge_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = if (draft.isNotBlank() && !conciergeState.isLoading) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ConciergeMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (message.isUser) 20.dp else 6.dp,
                bottomEnd = if (message.isUser) 6.dp else 20.dp,
            ),
            color = if (message.isUser) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = if (message.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.isUser) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}
