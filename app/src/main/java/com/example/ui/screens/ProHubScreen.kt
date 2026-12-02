package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.KhataDirection
import com.example.data.model.KhataStatus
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
import com.example.ui.viewmodel.FinanceDataBundle
import com.example.ui.viewmodel.ProHubState
import com.example.ui.viewmodel.ProHubViewModel

/**
 * Dedicated 5th Extra Tab ("Pro Hub") housing all high-value fintech tools & Zero-Trust Security Vault:
 *  - Enterprise Zero-Trust Security Posture Hero (OWASP MASVS L2 / NIST SP 800-207 / BeyondCorp)
 *  - AI Power Studio: Receipt Scanner, Voice Expense Parser, and AI Subscription & Money-Leak Radar
 *  - Splitwise-Style Group Expense Splitter (Group Khata)
 *  - Business & Personal Udhaar Khata
 *  - CA-Ready Branded PDF Statement Export, Daily Check-In Streak, Bill Alerts, Rewards & Settings
 */
@Composable
fun ProHubScreen(
    bundle: FinanceDataBundle,
    proState: ProHubState,
    onOpenSecurityVault: () -> Unit,
    onLockVaultNow: () -> Unit,
    onToggleStealthBlur: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onOpenVoiceExpense: () -> Unit,
    onOpenMoneyLeakRadar: () -> Unit,
    onDismissAiError: () -> Unit,
    onOpenSplitGroups: () -> Unit,
    onOpenUdhaarKhata: () -> Unit,
    onExportCaPdf: () -> Unit,
    onClaimDailyStreak: () -> Unit,
    onToggleBillAlerts: (Boolean) -> Unit,
    onSendBillDigestNow: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val currency = bundle.profile.currency
    val wallet = bundle.rewardWallet
    val todayIso = remember { FinancialEngine.todayIsoDate() }
    val isProActive = wallet.isProPassActive()
    val aiUsedToday = wallet.effectiveAiToolsUsedToday(todayIso)
    val freeRunsLeft = (ProHubViewModel.FREE_AI_RUNS_PER_DAY - aiUsedToday).coerceAtLeast(0)
    val checkedInToday = wallet.hasCheckedInToday(todayIso)
    val streakProgressInWeek = (wallet.streakDays % 7L).toInt().let { if (it == 0 && wallet.streakDays > 0L) 7 else it }

    val posture = proState.postureReport
    val postureScore = posture?.score ?: 85
    val animatedScore by animateFloatAsState(
        targetValue = (postureScore / 100f).coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "prohub_security_ring"
    )

    val openKhata = remember(proState.khataEntries) {
        proState.khataEntries.filter { it.khataStatus != KhataStatus.SETTLED }
    }
    val totalLent = remember(openKhata) {
        openKhata.filter { it.khataDirection == KhataDirection.LENT }.sumOf { it.remainingMinor }
    }
    val totalBorrowed = remember(openKhata) {
        openKhata.filter { it.khataDirection == KhataDirection.BORROWED }.sumOf { it.remainingMinor }
    }
    val activeSplitGroups = remember(proState.splitGroups) {
        proState.splitGroups.count { !it.settled }
    }
    val totalSplitVolume = remember(proState.splitExpenses) {
        proState.splitExpenses.sumOf { it.amountMinor }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Enterprise Zero-Trust Security Posture Hero Card
        item(key = "pro_security_hero") {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = HeroObsidianStart,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .clickable { onOpenSecurityVault() }
                    .testTag("prohub_security_vault_hero")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(HeroObsidianStart, HeroObsidianMid, HeroObsidianEnd)))
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(HeroEmeraldAccent.copy(alpha = 0.24f), Color.Transparent),
                                    center = Offset(size.width * 0.92f, size.height * 0.14f),
                                    radius = size.width * 0.56f
                                ),
                                radius = size.width * 0.56f,
                                center = Offset(size.width * 0.92f, size.height * 0.14f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(HeroGoldAccent.copy(alpha = 0.15f), Color.Transparent),
                                    center = Offset(size.width * 0.08f, size.height * 0.95f),
                                    radius = size.width * 0.45f
                                ),
                                radius = size.width * 0.45f,
                                center = Offset(size.width * 0.08f, size.height * 0.95f)
                            )
                        }
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 6.dp.toPx()
                                val sz = Size(size.width - strokePx, size.height - strokePx)
                                val tl = Offset(strokePx / 2f, strokePx / 2f)
                                drawArc(
                                    color = Color.White.copy(alpha = 0.15f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = sz,
                                    style = Stroke(strokePx, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = HeroEmeraldAccent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedScore,
                                    useCenter = false,
                                    topLeft = tl,
                                    size = sz,
                                    style = Stroke(strokePx, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "$postureScore",
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                color = HeroTextPrimary
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = HeroEmeraldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "ZERO-TRUST SECURITY VAULT",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                    color = HeroEmeraldAccent
                                )
                            }
                            Text(
                                text = posture?.tierLabel ?: "Banking Grade Protection",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = HeroTextPrimary
                            )
                            Text(
                                text = "AES-256 Keystore · App Check · ${if (proState.vaultConfig.screenShieldEnabled) "FLAG_SECURE ON" else "Screen Shield Off"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = "Open Security Vault",
                            tint = HeroTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroQuickPill(
                            icon = Icons.Rounded.Lock,
                            label = "Lock Now",
                            onClick = onLockVaultNow,
                            modifier = Modifier.weight(1f).testTag("prohub_lock_now_pill")
                        )
                        HeroQuickPill(
                            icon = if (proState.vaultConfig.stealthBalanceBlur) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            label = if (proState.vaultConfig.stealthBalanceBlur) "Blur: ON" else "Stealth Blur",
                            onClick = onToggleStealthBlur,
                            modifier = Modifier.weight(1f).testTag("prohub_stealth_blur_pill")
                        )
                    }
                }
            }
        }

        // Live AI busy progress / error feedback
        item(key = "pro_ai_status") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedVisibility(visible = proState.aiBusyLabel != null) {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = proState.aiBusyLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)))
                        }
                    }
                }
                AnimatedVisibility(visible = !proState.aiErrorMessage.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ErrorStateBanner(message = proState.aiErrorMessage.orEmpty())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismissAiError) { Text("Dismiss") }
                            TextButton(onClick = onOpenRewards) { Text("Rewards Hub") }
                        }
                    }
                }
            }
        }

        // 2. AI Power Studio (Receipt Scanner + Voice Entry + AI Subscription & Money-Leak Radar)
        item(key = "pro_ai_studio") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                        Text("AI Power Studio", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    StatusPill(
                        text = if (isProActive) "PRO · UNLIMITED" else "$freeRunsLeft/3 Free Today",
                        containerColor = if (isProActive) ext.warningSoft else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isProActive) ext.warning else MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AiStudioActionCard(
                        icon = Icons.Rounded.DocumentScanner,
                        title = "Scan Receipt",
                        subtitle = "Bill / UPI screenshot to auto-entry",
                        accent = MaterialTheme.colorScheme.primary,
                        accentSoft = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onOpenReceiptScanner,
                        modifier = Modifier.weight(1f).testTag("prohub_scan_receipt_card")
                    )
                    AiStudioActionCard(
                        icon = Icons.Rounded.Mic,
                        title = "Voice Entry",
                        subtitle = "Speak English or Hinglish expense",
                        accent = ext.transfer,
                        accentSoft = ext.transferSoft,
                        onClick = onOpenVoiceExpense,
                        modifier = Modifier.weight(1f).testTag("prohub_voice_entry_card")
                    )
                }

                // Highlighted Hero Feature 2: AI Subscription & Money-Leak Radar
                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMoneyLeakRadar() }
                        .testTag("prohub_leak_radar_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(ext.warningSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = "AI Subscription and Money Leak Radar",
                                tint = ext.warning,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "AI Subscription & Leak Radar",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                proState.leakAuditReport?.let { rep ->
                                    StatusPill(
                                        text = "Score ${rep.healthScore}/100",
                                        containerColor = ext.incomeSoft,
                                        contentColor = ext.income
                                    )
                                }
                            }
                            Text(
                                text = proState.leakAuditReport?.let {
                                    "Est. annual leak: ${FinancialEngine.formatMinor(it.estimatedAnnualWasteMinor, currency)} · Tap to inspect plan"
                                } ?: "Detect forgotten OTT subscriptions, recurring drain & get a 3-step savings plan",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = null,
                            tint = ext.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // 3. Highlighted Hero Feature 1: Splitwise-Style Group Expense Splitter
        item(key = "pro_group_splitter") {
            SurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSplitGroups() }
                    .testTag("prohub_split_groups_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Column {
                                Text("Group Expense Splitter", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text("Trips, flatmates & dinners · Auto settlement", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
                            }
                        }
                        StatusPill(
                            text = "$activeSplitGroups Active",
                            containerColor = ext.incomeSoft,
                            contentColor = ext.income
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tracked volume: ${FinancialEngine.formatMinor(totalSplitVolume, currency)}",
                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                            color = ext.textMuted
                        )
                        Text(
                            text = "Open Splitter →",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 4. Business & Personal Udhaar Khata Card
        item(key = "pro_udhaar_khata") {
            SurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenUdhaarKhata() }
                    .testTag("prohub_udhaar_khata_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.transferSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = ext.transfer)
                            }
                            Column {
                                Text("Udhaar & Business Khata", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text("Party receivables, payables & WhatsApp reminders", style = MaterialTheme.typography.bodySmall, color = ext.textMuted)
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = ext.textMuted, modifier = Modifier.size(15.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.incomeSoft,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("To Receive", style = MaterialTheme.typography.labelSmall, color = ext.income)
                                Text(
                                    text = FinancialEngine.formatMinor(totalLent, currency),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                    color = ext.income
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.expenseSoft,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("To Pay", style = MaterialTheme.typography.labelSmall, color = ext.expense)
                                Text(
                                    text = FinancialEngine.formatMinor(totalBorrowed, currency),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                                    color = ext.expense
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. CA-Ready PDF Reports, Daily Streak & Local Bill Alerts
        item(key = "pro_reports_retention") {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "CA Reports, Streak & Alerts",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    // CA Branded PDF Export
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = ext.expense)
                            Column {
                                Text("CA-Ready PDF Statement", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    text = "On-device A4 PDF · ${if (isProActive) "Free with Pro Pass" else "2 Reward Credits"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                        Button(
                            onClick = onExportCaPdf,
                            enabled = !proState.isMutating,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("prohub_export_pdf_button")
                        ) {
                            Text("Export PDF")
                        }
                    }

                    HorizontalDivider(color = ext.border)

                    // Daily Check-In Streak (7-day +1 Bonus Credit)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = ext.warning)
                                Column {
                                    Text(
                                        text = "Daily Check-In Streak · ${wallet.streakDays}d",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Check in 7 days in a row for +1 Bonus Credit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textMuted
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onClaimDailyStreak,
                                enabled = !checkedInToday && !proState.isMutating,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("prohub_claim_streak_button")
                            ) {
                                Text(if (checkedInToday) "Done ✓" else "Check In")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (day in 1..7) {
                                val filled = day <= streakProgressInWeek
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (filled) ext.warning else ext.border)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = ext.border)

                    // Local Bill & Budget Push Alerts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Bill & Budget Push Alerts", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text("Local reminders for due bills & >=80% budgets", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                            }
                        }
                        Switch(
                            checked = proState.vaultConfig.billAlertsEnabled,
                            onCheckedChange = onToggleBillAlerts,
                            modifier = Modifier.testTag("prohub_bill_alerts_switch")
                        )
                    }
                    if (proState.vaultConfig.billAlertsEnabled) {
                        OutlinedButton(
                            onClick = onSendBillDigestNow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("prohub_send_digest_button")
                        ) {
                            Text("Send Bill & Budget Digest Notification Now")
                        }
                    }
                }
            }
        }

        // 6. Quick Shortcuts: Rewards Hub & App Settings
        item(key = "pro_footer_links") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenRewards() }
                        .testTag("prohub_open_rewards")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = ext.warning)
                        Column {
                            Text("Rewards Hub", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("${wallet.creditsBalance} Credits", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                    }
                }
                SurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenSettings() }
                        .testTag("prohub_open_settings")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Settings", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("Profile & Data", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroQuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = HeroTextPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = HeroTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AiStudioActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    accentSoft: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SurfaceCard(
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(21.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = FinanceTheme.colors.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
