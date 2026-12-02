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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SecurityAuditEvent
import com.example.data.model.SecuritySeverity
import com.example.data.security.CheckState
import com.example.data.security.SecurityPostureCheck
import com.example.data.security.SecurityPostureReport
import com.example.data.security.VaultSecurityConfig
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityVaultScreen(
    config: VaultSecurityConfig,
    posture: SecurityPostureReport?,
    auditEvents: List<SecurityAuditEvent>,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleScreenShield: (Boolean) -> Unit,
    onToggleStealthBlur: (Boolean) -> Unit,
    onSelectAutoLockSeconds: (Int) -> Unit,
    onRunIntegrityScan: () -> Unit,
    onLockNow: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)
    val ext = FinanceTheme.colors
    val score = posture?.score ?: 85
    val animatedProgress by animateFloatAsState(
        targetValue = (score / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "vault_score_ring"
    )
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.US) }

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
                            modifier = Modifier.testTag("vault_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Zero-Trust Security Vault",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "OWASP MASVS L2 · NIST SP 800-207 · BeyondCorp",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onRunIntegrityScan,
                            modifier = Modifier.testTag("vault_scan_action")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Run integrity scan")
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
                // 1. Enterprise Security Posture Hero Card
                item(key = "vault_hero") {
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
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(HeroEmeraldAccent.copy(alpha = 0.25f), Color.Transparent),
                                            center = Offset(size.width * 0.9f, size.height * 0.15f),
                                            radius = size.width * 0.55f
                                        ),
                                        radius = size.width * 0.55f,
                                        center = Offset(size.width * 0.9f, size.height * 0.15f)
                                    )
                                }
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
                                    modifier = Modifier.size(84.dp)
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val strokePx = 8.dp.toPx()
                                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                                        drawArc(
                                            color = Color.White.copy(alpha = 0.14f),
                                            startAngle = -90f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            color = if (score >= 75) HeroEmeraldAccent else HeroGoldAccent,
                                            startAngle = -90f,
                                            sweepAngle = 360f * animatedProgress,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$score",
                                            style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle).copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = HeroTextPrimary,
                                            modifier = Modifier.testTag("vault_posture_score")
                                        )
                                        Text(
                                            text = "/ 100",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HeroTextMuted
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPill(
                                        text = posture?.tierLabel ?: "Banking Grade",
                                        containerColor = HeroEmeraldAccent.copy(alpha = 0.22f),
                                        contentColor = HeroEmeraldAccent
                                    )
                                    Text(
                                        text = if (posture?.strongBoxAvailable == true) {
                                            "StrongBox Hardware AES-256-GCM"
                                        } else {
                                            "Android Keystore AES-256-GCM"
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = HeroTextPrimary
                                    )
                                    Text(
                                        text = "Continuous Zero-Trust verification modeled on Google BeyondCorp, Microsoft Zero Trust & US NIST SP 800-207.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HeroTextMuted
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onRunIntegrityScan,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HeroEmeraldAccent,
                                        contentColor = Color(0xFF022C22)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vault_run_scan_button")
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Verify Now", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onLockNow,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HeroTextPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vault_lock_now_button")
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Lock Vault")
                                }
                            }
                        }
                    }
                }

                // 2. Active Hardening Controls
                item(key = "vault_controls") {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Defense-in-Depth Controls",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )

                            VaultToggleRow(
                                icon = Icons.Rounded.Fingerprint,
                                title = "Biometric & Device PIN Lock",
                                subtitle = if (posture?.biometricHardwareReady == true) {
                                    "Require Fingerprint, Face Unlock, or PIN when opening MyExpenseBook"
                                } else {
                                    "Set a screen lock PIN/Fingerprint in Android Settings first"
                                },
                                checked = config.biometricLockEnabled,
                                onCheckedChange = onToggleBiometricLock,
                                testTag = "vault_biometric_switch"
                            )

                            if (config.biometricLockEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Auto-Lock Timeout After Backgrounding",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.textMuted
                                    )
                                    val options = listOf(0 to "Immediate", 60 to "1 min", 300 to "5 min")
                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        options.forEachIndexed { idx, (secs, label) ->
                                            SegmentedButton(
                                                selected = config.autoLockSeconds == secs,
                                                onClick = { onSelectAutoLockSeconds(secs) },
                                                shape = SegmentedButtonDefaults.itemShape(idx, options.size)
                                            ) {
                                                Text(label, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.border)

                            VaultToggleRow(
                                icon = Icons.Rounded.ScreenshotMonitor,
                                title = "Screen Capture & Recents Shield",
                                subtitle = "Enforces Android FLAG_SECURE to block screenshots, screen recording & app-switcher leaks",
                                checked = config.screenShieldEnabled,
                                onCheckedChange = onToggleScreenShield,
                                testTag = "vault_screen_shield_switch"
                            )

                            HorizontalDivider(color = ext.border)

                            VaultToggleRow(
                                icon = Icons.Rounded.VisibilityOff,
                                title = "Stealth Balance Blur",
                                subtitle = "Masks total balance, accounts & KPI figures when viewing finances in public",
                                checked = config.stealthBalanceBlur,
                                onCheckedChange = onToggleStealthBlur,
                                testTag = "vault_stealth_blur_switch"
                            )
                        }
                    }
                }

                // 3. Enterprise Compliance Matrix (8 live checks)
                item(key = "compliance_header") {
                    Text(
                        text = "Enterprise Standards Verification (${posture?.checks?.count { it.state == CheckState.PASSED } ?: 0}/${posture?.checks?.size ?: 8} Passed)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                items(posture?.checks.orEmpty(), key = { it.id }) { check ->
                    PostureCheckCard(check = check)
                }

                // 4. Immutable Append-Only Cloud Security Audit Log
                item(key = "audit_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Tamper-Proof Security Audit Trail",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        StatusPill(
                            text = "APPEND-ONLY",
                            containerColor = ext.incomeSoft,
                            contentColor = ext.income
                        )
                    }
                }

                if (auditEvents.isEmpty()) {
                    item(key = "audit_empty") {
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Security events (vault unlocks, lock toggles, integrity scans, PDF exports & settlements) are logged automatically and protected from edits or deletion by server rules.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(auditEvents.take(15), key = { it.id }) { ev ->
                        val isWarn = ev.level == SecuritySeverity.WARN
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isWarn) ext.warningSoft else ext.incomeSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isWarn) Icons.Rounded.Warning else Icons.Rounded.GppGood,
                                        contentDescription = null,
                                        tint = if (isWarn) ext.warning else ext.income,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = ev.summary,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val timeStr = ev.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                                    Text(
                                        text = "${ev.eventType.replace("_", " ")} · ${ev.deviceModel} · $timeStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val ext = FinanceTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (checked) MaterialTheme.colorScheme.primaryContainer else ext.surfaceSubtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else ext.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PostureCheckCard(check: SecurityPostureCheck) {
    val ext = FinanceTheme.colors
    val (icon, tint, soft, badgeText) = when (check.state) {
        CheckState.PASSED -> QuadStyle(Icons.Rounded.CheckCircle, ext.income, ext.incomeSoft, "PASSED")
        CheckState.ADVISORY -> QuadStyle(Icons.Rounded.Info, ext.warning, ext.warningSoft, "RECOMMENDED")
        CheckState.WARNING -> QuadStyle(Icons.Rounded.GppMaybe, ext.expense, ext.expenseSoft, "ALERT")
    }
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(soft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = badgeText, tint = tint, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = check.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(text = badgeText, containerColor = soft, contentColor = tint)
                }
                Text(
                    text = check.standardRef,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = check.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
            }
        }
    }
}

private data class QuadStyle(
    val icon: ImageVector,
    val tint: Color,
    val soft: Color,
    val label: String
)

/**
 * Full-screen banking-grade Vault Lock Curtain shown whenever Biometric Vault Lock is active.
 * Blocks all underlying financial views until hardware BiometricPrompt or Device PIN succeeds.
 */
@Composable
fun VaultLockCurtain(
    errorMessage: String?,
    onRequestUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onRequestUnlock()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(HeroObsidianStart, HeroObsidianMid, HeroObsidianEnd)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(HeroEmeraldAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhonelinkLock,
                    contentDescription = "Vault Locked",
                    tint = HeroEmeraldAccent,
                    modifier = Modifier.size(40.dp)
                )
            }

            Text(
                text = "MyExpenseBook Vault Locked",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = HeroTextPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Protected by Hardware Keystore & Biometric Zero-Trust Authentication. Verify your identity to view balances and ledgers.",
                style = MaterialTheme.typography.bodyMedium,
                color = HeroTextMuted,
                textAlign = TextAlign.Center
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFB7185).copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.4f))
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDA4AF),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = onRequestUnlock,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HeroEmeraldAccent,
                    contentColor = Color(0xFF022C22)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("vault_curtain_unlock_button")
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Unlock with Biometrics / PIN",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = HeroTextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "AES-256-GCM · FLAG_SECURE Protected",
                    style = MaterialTheme.typography.labelSmall,
                    color = HeroTextMuted
                )
            }
        }
    }
}
