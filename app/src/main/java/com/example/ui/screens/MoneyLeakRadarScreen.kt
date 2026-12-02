package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.MoneyLeakAuditReport
import com.example.data.model.CurrencyCode
import com.example.domain.FinancialEngine
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.HeroEmeraldAccent
import com.example.ui.theme.HeroGoldAccent
import com.example.ui.theme.HeroObsidianEnd
import com.example.ui.theme.HeroObsidianMid
import com.example.ui.theme.HeroObsidianStart
import com.example.ui.theme.HeroTextMuted
import com.example.ui.theme.HeroTextPrimary
import com.example.ui.theme.TabularNumberStyle

/**
 * Full-screen AI Subscription & Money-Leak Radar powered by Firebase AI Logic (Gemini).
 * Analyzes live transactions & recurring bills to detect forgotten subscriptions, recurring drain,
 * estimated 12-month waste, Financial Health Score (0-100), and a 3-step savings action plan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyLeakRadarScreen(
    report: MoneyLeakAuditReport?,
    currency: CurrencyCode,
    aiBusyLabel: String?,
    aiErrorMessage: String?,
    freeRunsLeftToday: Int,
    isProActive: Boolean,
    onRunAudit: () -> Unit,
    onOpenRewards: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)
    val ext = FinanceTheme.colors
    val isScanning = aiBusyLabel != null
    val score = report?.healthScore ?: 0
    val animatedScore by animateFloatAsState(
        targetValue = (score / 100f).coerceIn(0f, 1f),
        animationSpec = tween(750),
        label = "leak_health_score"
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("leak_radar_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "AI Subscription & Leak Radar",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isProActive) "Pro Pass · Unlimited AI Audits" else "$freeRunsLeftToday free AI runs left today · 1 Credit after",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(color = ext.border)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!aiErrorMessage.isNullOrBlank()) {
                    item(key = "leak_error") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ErrorStateBanner(message = aiErrorMessage)
                            if (aiErrorMessage.contains("Credit", ignoreCase = true) ||
                                aiErrorMessage.contains("Reward", ignoreCase = true)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenRewards,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Open Rewards Hub to Unlock Credits")
                                }
                            }
                        }
                    }
                }

                if (isScanning) {
                    item(key = "leak_scanning") {
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = aiBusyLabel ?: "Analyzing your ledger for hidden money leaks...",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Gemini is scanning recurring bills, OTT subscriptions, and category spikes to calculate your 12-month savings potential.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else if (report == null) {
                    item(key = "leak_empty_cta") {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = HeroObsidianStart,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(HeroObsidianStart, HeroObsidianMid, HeroObsidianEnd)
                                        )
                                    )
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(HeroGoldAccent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Radar,
                                        contentDescription = null,
                                        tint = HeroGoldAccent,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Text(
                                    text = "Find Hidden Subscriptions & Money Leaks",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = HeroTextPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Our AI Radar inspects your real expenses and recurring bills to spot unused subscriptions, impulse patterns, and exact yearly waste—plus generates your 0–100 Financial Health Score.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HeroTextMuted,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onRunAudit,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HeroGoldAccent,
                                        contentColor = Color(0xFF1F1600)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("leak_radar_run_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Run AI Money Leak Audit", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    // Score & Annualized Waste Hero
                    item(key = "leak_report_hero") {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = HeroObsidianStart,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(HeroObsidianStart, HeroObsidianMid, HeroObsidianEnd)
                                        )
                                    )
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(86.dp)
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val stroke = 8.dp.toPx()
                                            val sz = Size(size.width - stroke, size.height - stroke)
                                            val tl = Offset(stroke / 2f, stroke / 2f)
                                            drawArc(
                                                color = Color.White.copy(alpha = 0.14f),
                                                startAngle = -90f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                topLeft = tl,
                                                size = sz,
                                                style = Stroke(stroke, cap = StrokeCap.Round)
                                            )
                                            drawArc(
                                                color = when {
                                                    score >= 75 -> HeroEmeraldAccent
                                                    score >= 50 -> HeroGoldAccent
                                                    else -> Color(0xFFFB7185)
                                                },
                                                startAngle = -90f,
                                                sweepAngle = 360f * animatedScore,
                                                useCenter = false,
                                                topLeft = tl,
                                                size = sz,
                                                style = Stroke(stroke, cap = StrokeCap.Round)
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$score",
                                                style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle).copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = HeroTextPrimary
                                            )
                                            Text("HEALTH", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = HeroTextMuted)
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "ESTIMATED ANNUAL LEAK",
                                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                            color = HeroTextMuted
                                        )
                                        Text(
                                            text = FinancialEngine.formatMinor(report.estimatedAnnualWasteMinor, currency),
                                            style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle).copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (report.estimatedAnnualWasteMinor > 0L) Color(0xFFFDA4AF) else HeroEmeraldAccent
                                        )
                                        Text(
                                            text = report.headline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HeroTextPrimary.copy(alpha = 0.9f)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = onRunAudit,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HeroTextPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("leak_radar_rerun_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Re-Scan Latest Transactions")
                                }
                            }
                        }
                    }

                    // Detected Leaks
                    item(key = "leaks_section_header") {
                        Text(
                            text = "Detected Subscriptions & Spending Leaks (${report.leaks.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    if (report.leaks.isEmpty()) {
                        item(key = "leaks_none") {
                            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.income)
                                    Text(
                                        text = "No major subscription leaks detected right now. Keep logging expenses to track recurring patterns.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    } else {
                        items(report.leaks) { leak ->
                            val (sevColor, sevSoft) = when (leak.severity) {
                                "HIGH" -> ext.expense to ext.expenseSoft
                                "MEDIUM" -> ext.warning to ext.warningSoft
                                else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
                            }
                            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(15.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (leak.severity == "HIGH") Icons.Rounded.Warning else Icons.Rounded.TrendingDown,
                                                contentDescription = null,
                                                tint = sevColor,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = leak.name,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                                )
                                                Text(
                                                    text = leak.category,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.textMuted
                                                )
                                            }
                                        }
                                        StatusPill(text = leak.severity, containerColor = sevSoft, contentColor = sevColor)
                                    }
                                    Text(
                                        text = leak.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Monthly: ${FinancialEngine.formatMinor(leak.monthlyCostMinor, currency)}",
                                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "12-Month Impact: ${FinancialEngine.formatMinor(leak.annualCostMinor, currency)}",
                                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                            color = sevColor
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3-Step Savings Action Plan
                    item(key = "action_plan_header") {
                        Text(
                            text = "Personalized 3-Step Savings Plan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    itemsIndexed(report.actionSteps) { index, step ->
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Hands-free Voice & Quick-Text Expense Parser Dialog (supports English & Hinglish).
 */
@Composable
fun VoiceExpenseDialog(
    initialTranscript: String,
    isBusy: Boolean,
    onLaunchMic: () -> Unit,
    onParse: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var phrase by remember(initialTranscript) { mutableStateOf(initialTranscript) }
    val ext = FinanceTheme.colors

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("AI Voice & Quick Expense")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tap the mic and speak naturally in English or Hinglish (e.g. \"Petrol 500 rupaye UPI\" or \"Dinner with team 1450\"), or type it below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
                OutlinedButton(
                    onClick = onLaunchMic,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_launch_mic_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tap to Speak via Android Mic")
                }
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("Spoken or typed expense") },
                    placeholder = { Text("e.g., Grocery BigBasket 850") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_phrase_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onParse(phrase) },
                enabled = !isBusy && phrase.trim().isNotEmpty(),
                modifier = Modifier.testTag("voice_parse_submit_button")
            ) {
                Text(if (isBusy) "Parsing..." else "Parse with AI")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Zero-permission Gallery (Photo Picker) vs On-Demand Live Camera Receipt Scanner chooser.
 */
@Composable
fun ReceiptSourceDialog(
    onPickGallery: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = FinanceTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scan Bill or UPI Receipt") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose how to import your bill or payment screenshot. Gemini extracts merchant, total, date & category automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPickGallery() }
                        .testTag("receipt_pick_gallery")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Choose from Gallery", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("Zero permissions needed · Works with UPI screenshots", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceSubtle,
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onTakeCameraPhoto() }
                        .testTag("receipt_take_camera")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                        Column {
                            Text("Take Live Photo", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("Snap a paper bill with your camera", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
