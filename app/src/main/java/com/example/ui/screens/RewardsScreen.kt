package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ads.AdLoadStatus
import com.example.data.ads.AdNetworkMode
import com.example.data.ads.RewardedAdManager
import com.example.data.model.RewardPerk
import com.example.data.model.RewardWallet
import com.example.domain.FinancialEngine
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

private const val MAX_DAILY_REWARD_ADS = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewardsScreen(
    wallet: RewardWallet,
    aiRemainingToday: Int,
    aiDailyLimit: Int,
    isBusy: Boolean,
    adManager: RewardedAdManager,
    onAdRewardEarned: (networkLabel: String) -> Unit,
    onRedeemPerk: (RewardPerk) -> Unit,
    onNotify: (String) -> Unit,
    onOpenAiChat: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val ext = FinanceTheme.colors

    val googleStatus by adManager.googleState.collectAsStateWithLifecycle()
    val unityStatus by adManager.unityState.collectAsStateWithLifecycle()

    var selectedNetwork by rememberSaveable { mutableStateOf(AdNetworkMode.GOOGLE_ADMOB) }
    var selectedPackCount by rememberSaveable { mutableIntStateOf(1) }

    // Active sequential multi-ad pack session state (explicit user tap per ad for full AdMob & Unity compliance)
    var sessionTarget by rememberSaveable { mutableIntStateOf(0) }
    var sessionCompleted by rememberSaveable { mutableIntStateOf(0) }
    var isShowingAd by remember { mutableStateOf(false) }
    var lastStatusNote by remember { mutableStateOf<String?>(null) }

    val todayIso = remember { FinancialEngine.todayIsoDate() }
    val watchedToday = wallet.effectiveAdsWatchedToday(todayIso)
    val remainingDailyAds = (MAX_DAILY_REWARD_ADS - watchedToday).coerceAtLeast(0)
    val proActive = wallet.isProPassActive()
    val proHoursLeft = wallet.proPassRemainingHours()

    val activeNetworkStatus = when (selectedNetwork) {
        AdNetworkMode.GOOGLE_ADMOB -> googleStatus
        AdNetworkMode.UNITY_ADS -> unityStatus
    }

    // Ensure both ad networks are initialized & preloaded when entering the Rewards Hub
    LaunchedEffect(Unit) {
        adManager.initialize(context)
    }

    // Clamp selected pack to available daily allowance
    LaunchedEffect(remainingDailyAds) {
        if (remainingDailyAds > 0 && selectedPackCount > remainingDailyAds) {
            selectedPackCount = remainingDailyAds.coerceIn(1, 10)
        }
    }

    fun launchSingleRewardedAd(packGoal: Int) {
        val hostActivity = activity
        if (hostActivity == null) {
            onNotify("Unable to open ad screen from current view.")
            return
        }
        if (remainingDailyAds <= 0) {
            onNotify("Daily cap reached ($MAX_DAILY_REWARD_ADS/$MAX_DAILY_REWARD_ADS ads). Come back tomorrow!")
            sessionTarget = 0
            sessionCompleted = 0
            return
        }
        if (isShowingAd) return

        val clampedGoal = packGoal.coerceAtMost(remainingDailyAds).coerceAtLeast(1)
        if (sessionTarget == 0) {
            sessionTarget = clampedGoal
            sessionCompleted = 0
        }

        val network = selectedNetwork
        isShowingAd = true
        lastStatusNote = null

        adManager.showRewardedAd(
            activity = hostActivity,
            network = network,
            onEarnedReward = {
                onAdRewardEarned(network.title)
            },
            onDismissed = { earned ->
                isShowingAd = false
                if (earned) {
                    val nextDone = sessionCompleted + 1
                    sessionCompleted = nextDone
                    if (nextDone >= sessionTarget) {
                        lastStatusNote = "Pack complete! Earned +$nextDone credit${if (nextDone == 1) "" else "s"} via ${network.title}."
                        sessionTarget = 0
                        sessionCompleted = 0
                    } else {
                        lastStatusNote = "Ad $nextDone of $sessionTarget completed (+1 Credit). Tap below for your next preloaded ad."
                    }
                } else {
                    lastStatusNote = "Ad closed before completion — no credit awarded. You can continue or stop anytime."
                }
            },
            onFailedToShow = { errMsg ->
                isShowingAd = false
                lastStatusNote = errMsg
                onNotify(errMsg)
            }
        )
    }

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
                            modifier = Modifier.testTag("rewards_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Rewards & Credits",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Optional opt-in rewards · Main app stays 100% ad-free",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = onOpenAiChat,
                            modifier = Modifier.testTag("rewards_open_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("AI Chat")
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
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Signature Gold-Emerald Rewards Hero Wallet Card
                item(key = "wallet_hero") {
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
                                        colors = listOf(HeroObsidianStart, HeroObsidianMid, HeroObsidianEnd)
                                    )
                                )
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                HeroGoldAccent.copy(alpha = 0.24f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.9f, size.height * 0.16f),
                                            radius = size.width * 0.56f
                                        ),
                                        radius = size.width * 0.56f,
                                        center = Offset(size.width * 0.9f, size.height * 0.16f)
                                    )
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                HeroEmeraldAccent.copy(alpha = 0.2f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.12f, size.height * 0.92f),
                                            radius = size.width * 0.48f
                                        ),
                                        radius = size.width * 0.48f,
                                        center = Offset(size.width * 0.12f, size.height * 0.92f)
                                    )
                                }
                                .padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "REWARD CREDITS BALANCE",
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                                        color = HeroTextMuted
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${wallet.creditsBalance}",
                                            style = MaterialTheme.typography.displaySmall.merge(TabularNumberStyle).copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 36.sp
                                            ),
                                            color = HeroTextPrimary,
                                            modifier = Modifier.testTag("rewards_credits_balance")
                                        )
                                        Text(
                                            text = if (wallet.creditsBalance == 1L) "Credit" else "Credits",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = HeroGoldAccent,
                                            modifier = Modifier.padding(bottom = 5.dp)
                                        )
                                    }
                                }

                                StatusPill(
                                    text = if (proActive) "PRO · ${proHoursLeft}h left" else "Standard",
                                    containerColor = if (proActive) HeroGoldAccent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.11f),
                                    contentColor = if (proActive) HeroGoldAccent else HeroTextPrimary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HeroStatChip(
                                    label = "AI Messages Today",
                                    value = "$aiRemainingToday / $aiDailyLimit left",
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStatChip(
                                    label = "Ads Watched Today",
                                    value = "$watchedToday / $MAX_DAILY_REWARD_ADS",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 2. Dual Ad Network Selector + Smart-Yield Auto-Router
                item(key = "ad_network_sections") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Choose Ad Network",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        val best = adManager.pickSmartYieldNetwork()
                                        selectedNetwork = best
                                        adManager.preload(context, best)
                                        onNotify("Smart-Yield routed to ${best.title}")
                                    }
                                    .testTag("rewards_smart_yield_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Smart Yield",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NetworkSectionCard(
                                mode = AdNetworkMode.GOOGLE_ADMOB,
                                selected = selectedNetwork == AdNetworkMode.GOOGLE_ADMOB,
                                status = googleStatus,
                                onSelect = {
                                    selectedNetwork = AdNetworkMode.GOOGLE_ADMOB
                                    adManager.preload(context, AdNetworkMode.GOOGLE_ADMOB)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("network_section_google")
                            )
                            NetworkSectionCard(
                                mode = AdNetworkMode.UNITY_ADS,
                                selected = selectedNetwork == AdNetworkMode.UNITY_ADS,
                                status = unityStatus,
                                onSelect = {
                                    selectedNetwork = AdNetworkMode.UNITY_ADS
                                    adManager.preload(context, AdNetworkMode.UNITY_ADS)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("network_section_unity")
                            )
                        }
                    }
                }

                // 3. Watch & Earn 1–10 Pack Card (Active Session + Pack Selector)
                item(key = "watch_pack_card") {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = "${selectedNetwork.title} · Watch & Earn",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = selectedNetwork.payoutNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.textMuted
                                        )
                                    }
                                }
                                StatusPill(
                                    text = "+1 / ad",
                                    containerColor = ext.incomeSoft,
                                    contentColor = ext.income
                                )
                            }

                            // Active Pack Session Progress (when watching a multi-ad pack 1-by-1)
                            AnimatedVisibility(visible = sessionTarget > 0) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Active Pack: $sessionCompleted / $sessionTarget Completed",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "+$sessionCompleted earned",
                                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                                color = ext.income
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = {
                                                if (sessionTarget > 0) sessionCompleted.toFloat() / sessionTarget.toFloat() else 0f
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                        val nextIndex = (sessionCompleted + 1).coerceAtMost(sessionTarget)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { launchSingleRewardedAd(sessionTarget) },
                                                enabled = !isShowingAd && activeNetworkStatus is AdLoadStatus.Ready && remainingDailyAds > 0,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("rewards_watch_next_button")
                                            ) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    when {
                                                        isShowingAd -> "Playing Ad..."
                                                        activeNetworkStatus is AdLoadStatus.Loading -> "Preloading..."
                                                        else -> "Watch Next ($nextIndex/$sessionTarget)"
                                                    }
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    sessionTarget = 0
                                                    sessionCompleted = 0
                                                    lastStatusNote = "Pack paused. All earned credits are safely saved."
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("rewards_stop_pack_button")
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Stop")
                                            }
                                        }
                                    }
                                }
                            }

                            // 1–10 Pack Count Selector (shown when no session is actively mid-pack)
                            if (sessionTarget == 0) {
                                Text(
                                    text = "SELECT HOW MANY ADS TO WATCH (1 BY 1)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1..5, 6..10).forEach { range ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            range.forEach { count ->
                                                val allowed = count <= remainingDailyAds
                                                val selected = selectedPackCount == count && allowed
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = when {
                                                        selected -> MaterialTheme.colorScheme.primary
                                                        !allowed -> ext.surfaceSubtle.copy(alpha = 0.5f)
                                                        else -> ext.surfaceSubtle
                                                    },
                                                    border = BorderStroke(
                                                        width = 1.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else ext.border
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable(enabled = allowed) {
                                                            selectedPackCount = count
                                                        }
                                                        .testTag("pack_option_$count")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = "$count",
                                                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = when {
                                                                selected -> MaterialTheme.colorScheme.onPrimary
                                                                !allowed -> ext.textMuted.copy(alpha = 0.45f)
                                                                else -> MaterialTheme.colorScheme.onSurface
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Primary Start Watching CTA or Retry Ad Button
                                when (val status = activeNetworkStatus) {
                                    is AdLoadStatus.Failed -> {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = ext.expenseSoft,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(
                                                    text = "${selectedNetwork.title}: ${status.message}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.expense,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { adManager.preload(context, selectedNetwork) },
                                                    modifier = Modifier.testTag("rewards_retry_ad_button")
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Retry")
                                                }
                                            }
                                        }
                                    }

                                    else -> {
                                        val isReady = status is AdLoadStatus.Ready
                                        Button(
                                            onClick = { launchSingleRewardedAd(selectedPackCount) },
                                            enabled = isReady && !isShowingAd && remainingDailyAds > 0,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("rewards_start_watching_button")
                                        ) {
                                            if (status is AdLoadStatus.Loading || isShowingAd) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp),
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    if (isShowingAd) "Playing Rewarded Ad..."
                                                    else "Loading ${selectedNetwork.title} Ad..."
                                                )
                                            } else if (remainingDailyAds <= 0) {
                                                Text("Daily Limit Reached ($MAX_DAILY_REWARD_ADS/$MAX_DAILY_REWARD_ADS)")
                                            } else {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                                Spacer(Modifier.width(6.dp))
                                                val plural = if (selectedPackCount == 1) "Ad" else "Ads"
                                                Text("Start $selectedPackCount $plural → +$selectedPackCount Credit${if (selectedPackCount == 1) "" else "s"}")
                                            }
                                        }
                                    }
                                }
                            }

                            if (!lastStatusNote.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ext.income,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = lastStatusNote!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Multi-Perk Rewards Store (Redeem Credits)
                item(key = "redeem_store_header") {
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
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Redeem Credits",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "1 Ad = 1 Credit",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textMuted
                        )
                    }
                }

                items(RewardPerk.entries.size, key = { RewardPerk.entries[it].name }) { idx ->
                    val perk = RewardPerk.entries[idx]
                    val canAfford = wallet.creditsBalance >= perk.costCredits && !isBusy
                    RewardPerkCard(
                        perk = perk,
                        canAfford = canAfford,
                        onRedeem = { onRedeemPerk(perk) }
                    )
                }

                // 5. Privacy & Policy Note
                item(key = "rewards_policy_note") {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Privacy & Fair Ads: Ads only play when you explicitly tap inside this Rewards Hub. Your transactions, balances, and budgets are never shared with ad networks. Official test ads are enabled in development builds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = HeroTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle).copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = HeroTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NetworkSectionCard(
    mode: AdNetworkMode,
    selected: Boolean,
    status: AdLoadStatus,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FinanceTheme.colors
    val brandAccent = when (mode) {
        AdNetworkMode.GOOGLE_ADMOB -> ext.transfer
        AdNetworkMode.UNITY_ADS -> ext.warning
    }
    val statusColor = when (status) {
        AdLoadStatus.Ready -> ext.income
        AdLoadStatus.Loading -> ext.warning
        is AdLoadStatus.Failed -> ext.expense
        AdLoadStatus.Idle -> ext.textMuted
    }
    val statusLabel = when (status) {
        AdLoadStatus.Ready -> "Ad Ready"
        AdLoadStatus.Loading -> "Loading..."
        is AdLoadStatus.Failed -> "Tap Retry"
        AdLoadStatus.Idle -> "Standby"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) brandAccent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) brandAccent else ext.border
        ),
        shadowElevation = if (selected) 2.dp else 0.5.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            StatusPill(
                text = mode.badge,
                containerColor = brandAccent.copy(alpha = 0.14f),
                contentColor = brandAccent
            )
            Text(
                text = mode.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = statusColor
                )
            }
        }
    }
}

@Composable
private fun RewardPerkCard(
    perk: RewardPerk,
    canAfford: Boolean,
    onRedeem: () -> Unit
) {
    val ext = FinanceTheme.colors
    val icon = when {
        perk.proPassHours >= 72L -> Icons.Rounded.WorkspacePremium
        perk.proPassHours > 0L -> Icons.Rounded.Stars
        perk.bonusAiMessages >= 5L -> Icons.Rounded.Bolt
        else -> Icons.Rounded.AutoAwesome
    }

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
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = perk.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (perk.badge != null) {
                        StatusPill(
                            text = perk.badge,
                            containerColor = ext.incomeSoft,
                            contentColor = ext.income
                        )
                    }
                }
                Text(
                    text = perk.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
            }
            Button(
                onClick = onRedeem,
                enabled = canAfford,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("redeem_${perk.name.lowercase()}")
            ) {
                Text(
                    text = "${perk.costCredits} Cr",
                    style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
