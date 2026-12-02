package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ads.RewardedAdManager
import com.example.data.firebase.FinanceRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutUser
import com.example.data.model.DarkModePreference
import com.example.data.model.FinancialTransaction
import com.example.data.model.TxType
import com.example.domain.SavingsGoalProgress
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.MonthSelectorPill
import com.example.ui.screens.AccountEditorDialog
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetEditorDialog
import com.example.ui.screens.BudgetsReportsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GoalContributionDialog
import com.example.ui.screens.GoalEditorDialog
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.RecurringEditorDialog
import com.example.ui.screens.RecurringScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TemplateEditorDialog
import com.example.ui.screens.TransactionDraft
import com.example.ui.screens.TransactionEditorSheet
import com.example.ui.theme.FinanceTheme
import com.example.ui.theme.MyExpenseBookTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.AiChatViewModel
import com.example.ui.viewmodel.FinanceUiState
import com.example.ui.viewmodel.FinanceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.firebase.AiPowerService
import com.example.data.firebase.ProHubRepository
import com.example.data.model.KhataDirection
import com.example.data.security.EnterpriseSecurityVault
import com.example.domain.BillReminderNotifier
import com.example.domain.FinancialEngine
import com.example.domain.FinancialPdfExporter
import com.example.ui.screens.MoneyLeakRadarScreen
import com.example.ui.screens.ProHubOverlaysHost
import com.example.ui.screens.ProHubScreen
import com.example.ui.screens.ReceiptSourceDialog
import com.example.ui.screens.SecurityVaultScreen
import com.example.ui.screens.SettingsOverlayScreen
import com.example.ui.screens.SplitGroupsScreen
import com.example.ui.screens.UdhaarKhataScreen
import com.example.ui.screens.VaultLockCurtain
import com.example.ui.screens.VoiceExpenseDialog
import com.example.ui.screens.createTempReceiptCaptureUri
import com.example.ui.screens.decodeReceiptBitmap
import com.example.ui.viewmodel.ProHubViewModel
import java.util.Locale
import java.util.UUID

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    LEDGER("Ledger", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Rounded.ReceiptLong),
    BUDGETS("Budgets", Icons.Rounded.PieChart, Icons.Outlined.PieChartOutline),
    RECURRING("Bills", Icons.Rounded.EventRepeat, Icons.Outlined.EventRepeat),
    PRO_HUB("Pro Hub", Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium)
}

class MainActivity : FragmentActivity() {
    private val rewardedAdManager = RewardedAdManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            AppRoot(adManager = rewardedAdManager)
        }
    }
}

@Composable
fun AppRoot(adManager: RewardedAdManager) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        MyExpenseBookTheme {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedFinanceApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "MyExpenseBook User",
                userEmail = user.email,
                adManager = adManager
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedFinanceApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    adManager: RewardedAdManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FinanceViewModel(
                    repository = FinanceRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName
                )
            }
        }
    )

    val aiChatViewModel: AiChatViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AiChatViewModel(
                    repository = FinanceRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val proHubViewModel: ProHubViewModel = viewModel(
        key = "pro_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ProHubViewModel(
                    repository = ProHubRepository(db),
                    aiPowerService = AiPowerService(),
                    securityVault = EnterpriseSecurityVault(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val aiChatState by aiChatViewModel.uiState.collectAsStateWithLifecycle()
    val proHubState by proHubViewModel.state.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(proHubState.vaultConfig.screenShieldEnabled) {
        val win = (context as? Activity)?.window ?: return@LaunchedEffect
        if (proHubState.vaultConfig.screenShieldEnabled) {
            win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    DisposableEffect(lifecycleOwner, proHubViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> proHubViewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> proHubViewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission Android Storage Access Framework launchers for CSV & JSON exports
    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = viewModel.buildCsvExport()
            if (csv != null) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.notifyMessage("CSV ledger exported successfully")
                } catch (e: Exception) {
                    viewModel.notifyMessage("Export failed: ${e.localizedMessage ?: "I/O error"}")
                }
            }
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = viewModel.buildJsonBackup()
            if (json != null) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.notifyMessage("JSON backup exported successfully")
                } catch (e: Exception) {
                    viewModel.notifyMessage("Export failed: ${e.localizedMessage ?: "I/O error"}")
                }
            }
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var budgetsTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showAiChat by rememberSaveable { mutableStateOf(false) }
    var showRewards by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showSecurityVault by rememberSaveable { mutableStateOf(false) }
    var showSplitGroups by rememberSaveable { mutableStateOf(false) }
    var showUdhaarKhata by rememberSaveable { mutableStateOf(false) }
    var showLeakRadar by rememberSaveable { mutableStateOf(false) }
    var showReceiptSource by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var voiceTranscript by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var vaultUnlockError by remember { mutableStateOf<String?>(null) }
    var showTxSheet by remember { mutableStateOf(false) }
    var txSheetInitialType by remember { mutableStateOf(TxType.EXPENSE) }
    var editingTx by remember { mutableStateOf<FinancialTransaction?>(null) }
    var prefillTxDraft by remember { mutableStateOf<TransactionDraft?>(null) }
    var showAccDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var contributingGoal by remember { mutableStateOf<SavingsGoalProgress?>(null) }

    val anyOverlayVisible = showAiChat || showRewards || showSettings || showSecurityVault ||
        showSplitGroups || showUdhaarKhata || showLeakRadar || proHubState.isVaultLocked

    // Return to Dashboard on system back press from secondary tabs
    BackHandler(enabled = !anyOverlayVisible && currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    val openAiDraftInEditor: (com.example.data.firebase.ParsedExpenseDraft, String) -> Unit = { draft, label ->
        val activeBundle = (uiState as? FinanceUiState.Success)?.data
        val defaultAccId = activeBundle?.accounts?.firstOrNull { !it.archived }?.id.orEmpty()
        editingTx = null
        txSheetInitialType = draft.txType
        prefillTxDraft = TransactionDraft(
            txType = draft.txType,
            amountMinor = draft.amountMinor,
            category = draft.category,
            title = draft.title,
            notes = draft.notes,
            occurredOn = draft.occurredOn,
            accountId = defaultAccId,
            headerLabel = label
        )
        showTxSheet = true
    }

    val processReceiptUri: (Uri) -> Unit = { uri ->
        val activeBundle = (uiState as? FinanceUiState.Success)?.data
        val currency = activeBundle?.profile?.currency ?: com.example.data.model.CurrencyCode.INR
        val bmp = decodeReceiptBitmap(context, uri)
        if (bmp == null) {
            viewModel.notifyMessage("Could not read receipt image.")
        } else {
            proHubViewModel.scanReceiptImage(
                bitmap = bmp,
                currency = currency,
                onExtracted = { draft -> openAiDraftInEditor(draft, "AI Receipt Scan") },
                onNotice = viewModel::notifyMessage
            )
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) processReceiptUri(uri) }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val target = pendingCameraUri
        pendingCameraUri = null
        if (saved && target != null) processReceiptUri(target)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempReceiptCaptureUri(context)
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        } else {
            viewModel.notifyMessage("Camera permission denied. Use Gallery picker instead.")
        }
    }

    val voiceRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
                .trim()
            if (spoken.isNotEmpty()) voiceTranscript = spoken
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val activeBundle = (uiState as? FinanceUiState.Success)?.data
        if (uri != null && activeBundle != null) {
            proHubViewModel.unlockPdfStatementExport(
                onUnlocked = {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            FinancialPdfExporter.writeMonthlyStatementPdf(
                                bundle = activeBundle,
                                khataEntries = proHubState.khataEntries,
                                outputStream = out
                            )
                        }
                        viewModel.notifyMessage("CA Monthly PDF statement saved")
                    } catch (e: Exception) {
                        viewModel.notifyMessage("PDF write failed: ${e.localizedMessage ?: "I/O error"}")
                    }
                },
                onNeedCredits = { msg -> viewModel.notifyMessage(msg) }
            )
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            proHubViewModel.setBillAlertsEnabled(true)
            val activeBundle = (uiState as? FinanceUiState.Success)?.data
            if (activeBundle != null) {
                viewModel.notifyMessage(BillReminderNotifier.postDigestAlertIfPermitted(context, activeBundle))
            } else {
                viewModel.notifyMessage("Bill & budget alerts enabled")
            }
        } else {
            proHubViewModel.setBillAlertsEnabled(false)
            viewModel.notifyMessage("Notification permission denied.")
        }
    }

    val darkPref = (uiState as? FinanceUiState.Success)?.data?.profile?.darkMode ?: DarkModePreference.SYSTEM
    val useDarkTheme = when (darkPref) {
        DarkModePreference.SYSTEM -> isSystemInDarkTheme()
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }

    MyExpenseBookTheme(darkTheme = useDarkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            val contentArea: @Composable (Modifier) -> Unit = { contentModifier ->
                Box(
                    modifier = contentModifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 880.dp)
                    ) {
                        when (val state = uiState) {
                            FinanceUiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator()
                                        Text(
                                            text = "Syncing your ledger...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            is FinanceUiState.Error -> {
                                Box(Modifier.fillMaxSize().padding(16.dp)) {
                                    ErrorStateBanner(message = state.message)
                                }
                            }

                            is FinanceUiState.Success -> {
                                val bundle = state.data
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(140))
                                    },
                                    label = "main_tab_transition"
                                ) { tab ->
                                    when (tab) {
                                        AppTab.DASHBOARD -> DashboardScreen(
                                        bundle = bundle,
                                        aiRemainingToday = aiChatState.remainingToday,
                                        aiDailyLimit = aiChatState.dailyLimit,
                                        aiMidnightCountdown = aiChatState.midnightCountdown,
                                        onQuickAdd = { type ->
                                            editingTx = null
                                            prefillTxDraft = null
                                            txSheetInitialType = type
                                            showTxSheet = true
                                        },
                                        onUseTemplate = { tpl ->
                                            editingTx = null
                                            txSheetInitialType = tpl.type
                                            prefillTxDraft = TransactionDraft(
                                                txType = tpl.type,
                                                amountMinor = tpl.amountMinor,
                                                category = tpl.category,
                                                title = tpl.title.ifBlank { tpl.label },
                                                accountId = tpl.accountId,
                                                headerLabel = "Quick Add · ${tpl.label}"
                                            )
                                            showTxSheet = true
                                        },
                                        onAddTemplate = { showTemplateDialog = true },
                                        onDeleteTemplate = viewModel::deleteTemplate,
                                        onAddAccount = { showAccDialog = true },
                                        onEditTransaction = { tx ->
                                            editingTx = tx
                                            prefillTxDraft = null
                                            txSheetInitialType = tx.type
                                            showTxSheet = true
                                        },
                                        onNavigateToLedger = { category ->
                                            viewModel.updateCategoryFilter(category)
                                            currentTab = AppTab.LEDGER
                                        },
                                        onNavigateToBudgets = {
                                            budgetsTabIndex = 0
                                            currentTab = AppTab.BUDGETS
                                        },
                                        onNavigateToGoals = {
                                            budgetsTabIndex = 1
                                            currentTab = AppTab.BUDGETS
                                        },
                                        onAddGoal = { showGoalDialog = true },
                                        onContributeGoal = { gp -> contributingGoal = gp },
                                        onLoadSampleData = { viewModel.loadSampleLedger() },
                                        onOpenAiChat = { initialPrompt ->
                                            showAiChat = true
                                            if (!initialPrompt.isNullOrBlank() && !aiChatState.isLimitReached) {
                                                aiChatViewModel.sendMessage(initialPrompt, bundle)
                                            }
                                        },
                                        onOpenRewards = { showRewards = true },
                                        stealthBalanceBlur = proHubState.vaultConfig.stealthBalanceBlur,
                                        onToggleStealthBlur = {
                                            proHubViewModel.setStealthBalanceBlur(!proHubState.vaultConfig.stealthBalanceBlur)
                                        }
                                    )

                                    AppTab.LEDGER -> LedgerScreen(
                                        bundle = bundle,
                                        filters = filters,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onTypeFilterChange = viewModel::updateTypeFilter,
                                        onCategoryFilterChange = viewModel::updateCategoryFilter,
                                        onScopeChange = viewModel::updateScope,
                                        onDateRangeChange = viewModel::updateDateRange,
                                        onSortChange = viewModel::updateSortOrder,
                                        onResetFilters = viewModel::resetFilters,
                                        onAddNew = {
                                            editingTx = null
                                            prefillTxDraft = null
                                            txSheetInitialType = TxType.EXPENSE
                                            showTxSheet = true
                                        },
                                        onEditTransaction = { tx ->
                                            editingTx = tx
                                            prefillTxDraft = null
                                            txSheetInitialType = tx.type
                                            showTxSheet = true
                                        },
                                        onDuplicateTransaction = { tx ->
                                            editingTx = null
                                            txSheetInitialType = tx.type
                                            prefillTxDraft = TransactionDraft(
                                                txType = tx.type,
                                                amountMinor = tx.amountMinor,
                                                category = tx.category,
                                                title = tx.title,
                                                notes = tx.notes,
                                                accountId = tx.accountId,
                                                toAccountId = tx.toAccountId,
                                                headerLabel = "Duplicate Transaction"
                                            )
                                            showTxSheet = true
                                        },
                                        onDeleteTransaction = viewModel::deleteTransaction
                                    )

                                    AppTab.BUDGETS -> BudgetsReportsScreen(
                                        bundle = bundle,
                                        selectedTab = budgetsTabIndex,
                                        onSelectTab = { budgetsTabIndex = it },
                                        onAddBudget = { showBudgetDialog = true },
                                        onDeleteBudget = viewModel::deleteBudget,
                                        onAddGoal = { showGoalDialog = true },
                                        onContributeGoal = { gp -> contributingGoal = gp },
                                        onDeleteGoal = viewModel::deleteGoal,
                                        onExportCsv = { csvExportLauncher.launch("myexpensebook-$selectedMonth.csv") },
                                        onExportJson = { jsonExportLauncher.launch("myexpensebook-backup.json") }
                                    )

                                    AppTab.RECURRING -> RecurringScreen(
                                        bundle = bundle,
                                        onAddRecurring = { showRecurringDialog = true },
                                        onApplyDueForMonth = viewModel::applyDueRecurring,
                                        onDeleteRecurring = viewModel::deleteRecurringRule
                                    )

                                    AppTab.PRO_HUB -> ProHubScreen(
                                        bundle = bundle,
                                        proState = proHubState,
                                        onOpenSecurityVault = { showSecurityVault = true },
                                        onLockVaultNow = { proHubViewModel.lockVaultNow(viewModel::notifyMessage) },
                                        onToggleStealthBlur = {
                                            proHubViewModel.setStealthBalanceBlur(!proHubState.vaultConfig.stealthBalanceBlur)
                                        },
                                        onOpenReceiptScanner = { showReceiptSource = true },
                                        onOpenVoiceExpense = {
                                            voiceTranscript = ""
                                            showVoiceDialog = true
                                        },
                                        onOpenMoneyLeakRadar = { showLeakRadar = true },
                                        onDismissAiError = proHubViewModel::dismissAiError,
                                        onOpenSplitGroups = { showSplitGroups = true },
                                        onOpenUdhaarKhata = { showUdhaarKhata = true },
                                        onExportCaPdf = {
                                            val canExport = bundle.rewardWallet.isProPassActive() ||
                                                bundle.rewardWallet.creditsBalance >= ProHubViewModel.PDF_EXPORT_CREDIT_COST
                                            if (!canExport) {
                                                viewModel.notifyMessage("Need Pro Pass or 2 Reward Credits for CA PDF Export.")
                                                showRewards = true
                                            } else {
                                                pdfExportLauncher.launch("MyExpenseBook-Statement-$selectedMonth.pdf")
                                            }
                                        },
                                        onClaimDailyStreak = { proHubViewModel.claimDailyCheckIn(viewModel::notifyMessage) },
                                        onToggleBillAlerts = { enabled ->
                                            if (enabled) {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                    !BillReminderNotifier.hasNotificationPermission(context)
                                                ) {
                                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                } else {
                                                    proHubViewModel.setBillAlertsEnabled(true)
                                                    viewModel.notifyMessage(BillReminderNotifier.postDigestAlertIfPermitted(context, bundle))
                                                }
                                            } else {
                                                proHubViewModel.setBillAlertsEnabled(false)
                                                viewModel.notifyMessage("Bill & budget alerts paused")
                                            }
                                        },
                                        onSendBillDigestNow = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                !BillReminderNotifier.hasNotificationPermission(context)
                                            ) {
                                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                viewModel.notifyMessage(BillReminderNotifier.postDigestAlertIfPermitted(context, bundle))
                                            }
                                        },
                                        onOpenRewards = { showRewards = true },
                                        onOpenSettings = { showSettings = true }
                                    )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val creditsBalance = (uiState as? FinanceUiState.Success)?.data?.rewardWallet?.creditsBalance ?: 0L
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                if (currentTab == AppTab.DASHBOARD) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = when (currentTab) {
                                        AppTab.DASHBOARD -> "MyExpenseBook"
                                        AppTab.LEDGER -> "Transactions"
                                        AppTab.BUDGETS -> "Budgets & Goals"
                                        AppTab.RECURRING -> "Recurring Bills"
                                        AppTab.PRO_HUB -> "Pro Hub"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        },
                        actions = {
                            if (currentTab != AppTab.PRO_HUB) {
                                MonthSelectorPill(
                                    monthKey = selectedMonth,
                                    onPrevious = { viewModel.shiftMonth(-1) },
                                    onNext = { viewModel.shiftMonth(1) },
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = FinanceTheme.colors.warningSoft,
                                border = BorderStroke(1.dp, FinanceTheme.colors.warning.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { showRewards = true }
                                    .testTag("top_bar_rewards")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CardGiftcard,
                                        contentDescription = "Open Rewards & Credits",
                                        tint = FinanceTheme.colors.warning,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "$creditsBalance",
                                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle).copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = FinanceTheme.colors.warning
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { showAiChat = true }
                                    .testTag("top_bar_ai_chat")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Open MyExpenseBook AI Chat",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.testTag("top_bar_settings")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings & Account",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                },
                floatingActionButton = {
                    if (currentTab == AppTab.DASHBOARD || currentTab == AppTab.LEDGER) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingTx = null
                                prefillTxDraft = null
                                txSheetInitialType = TxType.EXPENSE
                                showTxSheet = true
                            },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = "Add transaction") },
                            text = { Text("Add", style = MaterialTheme.typography.labelLarge) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("fab_add_transaction")
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        Column {
                            HorizontalDivider(color = FinanceTheme.colors.border)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = FinanceTheme.colors.textMuted,
                                            unselectedTextColor = FinanceTheme.colors.textMuted
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                if (useNavigationRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                        contentArea(Modifier.weight(1f))
                    }
                } else {
                    contentArea(Modifier.padding(innerPadding))
                }
            }

            if (showAiChat) {
                val activeBundle = (uiState as? FinanceUiState.Success)?.data
                AiChatScreen(
                    uiState = aiChatState,
                    bundle = activeBundle,
                    onSendMessage = { prompt ->
                        aiChatViewModel.sendMessage(prompt, activeBundle)
                    },
                    onStopGeneration = aiChatViewModel::stopGeneration,
                    onClearChat = aiChatViewModel::clearChat,
                    onDismissError = aiChatViewModel::dismissError,
                    onCopiedNotice = viewModel::notifyMessage,
                    onOpenRewards = {
                        showAiChat = false
                        showRewards = true
                    },
                    onClose = { showAiChat = false }
                )
            }

            if (showRewards) {
                val activeBundle = (uiState as? FinanceUiState.Success)?.data
                if (activeBundle != null) {
                    RewardsScreen(
                        wallet = activeBundle.rewardWallet,
                        aiRemainingToday = aiChatState.remainingToday,
                        aiDailyLimit = aiChatState.dailyLimit,
                        isBusy = isBusy,
                        adManager = adManager,
                        onAdRewardEarned = { networkName ->
                            viewModel.recordWatchedAd(networkName)
                        },
                        onRedeemPerk = viewModel::redeemPerk,
                        onNotify = viewModel::notifyMessage,
                        onOpenAiChat = {
                            showRewards = false
                            showAiChat = true
                        },
                        onClose = { showRewards = false }
                    )
                }
            }

            // Modals & Bottom Sheets
            val currentBundle = (uiState as? FinanceUiState.Success)?.data
            if (showTxSheet && currentBundle != null) {
                TransactionEditorSheet(
                    editingTx = editingTx,
                    prefillDraft = prefillTxDraft,
                    initialType = txSheetInitialType,
                    accounts = currentBundle.accounts.filterNot { it.archived },
                    currency = currentBundle.profile.currency,
                    isBusy = isBusy,
                    onDismiss = {
                        showTxSheet = false
                        prefillTxDraft = null
                    },
                    onSave = { existingId, idemId, type, amt, cat, title, notes, date, accId, toAccId, saveAsTpl, onErr ->
                        viewModel.saveTransaction(
                            existingId = existingId,
                            idempotencyDocId = idemId,
                            txType = type,
                            amountMajor = amt,
                            category = cat,
                            title = title,
                            notes = notes,
                            occurredOn = date,
                            accountId = accId,
                            toAccountId = toAccId,
                            saveAsTemplate = saveAsTpl,
                            onSuccess = {
                                showTxSheet = false
                                prefillTxDraft = null
                            },
                            onError = onErr
                        )
                    }
                )
            }

            if (showAccDialog && currentBundle != null) {
                AccountEditorDialog(
                    currency = currentBundle.profile.currency,
                    isBusy = isBusy,
                    onDismiss = { showAccDialog = false },
                    onSave = { name, type, opening, onErr ->
                        viewModel.addAccount(
                            name = name,
                            type = type,
                            openingMajor = opening,
                            onSuccess = { showAccDialog = false },
                            onError = onErr
                        )
                    }
                )
            }

            if (showBudgetDialog && currentBundle != null) {
                BudgetEditorDialog(
                    monthKey = selectedMonth,
                    currency = currentBundle.profile.currency,
                    isBusy = isBusy,
                    onDismiss = { showBudgetDialog = false },
                    onSave = { cat, lim, onErr ->
                        viewModel.saveBudget(
                            category = cat,
                            limitMajor = lim,
                            onSuccess = { showBudgetDialog = false },
                            onError = onErr
                        )
                    }
                )
            }

            if (showRecurringDialog && currentBundle != null) {
                RecurringEditorDialog(
                    accounts = currentBundle.accounts.filterNot { it.archived },
                    currency = currentBundle.profile.currency,
                    isBusy = isBusy,
                    onDismiss = { showRecurringDialog = false },
                    onSave = { type, amt, cat, title, accId, day, onErr ->
                        viewModel.addRecurringRule(
                            txType = type,
                            amountMajor = amt,
                            category = cat,
                            title = title,
                            accountId = accId,
                            dayOfMonth = day,
                            onSuccess = { showRecurringDialog = false },
                            onError = onErr
                        )
                    }
                )
            }

            if (showTemplateDialog && currentBundle != null) {
                TemplateEditorDialog(
                    accounts = currentBundle.accounts.filterNot { it.archived },
                    currency = currentBundle.profile.currency,
                    isBusy = isBusy,
                    onDismiss = { showTemplateDialog = false },
                    onSave = { label, type, amt, cat, title, accId, onErr ->
                        viewModel.addTemplate(
                            label = label,
                            txType = type,
                            amountMajor = amt,
                            category = cat,
                            title = title,
                            accountId = accId,
                            onSuccess = { showTemplateDialog = false },
                            onError = onErr
                        )
                    }
                )
            }

            if (showGoalDialog && currentBundle != null) {
                GoalEditorDialog(
                    currency = currentBundle.profile.currency,
                    isBusy = isBusy,
                    onDismiss = { showGoalDialog = false },
                    onSave = { name, cat, target, initialSaved, targetDate, onErr ->
                        viewModel.addGoal(
                            name = name,
                            category = cat,
                            targetMajor = target,
                            initialSavedMajor = initialSaved,
                            targetDate = targetDate,
                            onSuccess = { showGoalDialog = false },
                            onError = onErr
                        )
                    }
                )
            }

            val activeGoal = contributingGoal
            if (activeGoal != null && currentBundle != null) {
                GoalContributionDialog(
                    progress = activeGoal,
                    currency = currentBundle.profile.currency,
                    isBusy = isBusy,
                    onDismiss = { contributingGoal = null },
                    onSubmit = { amountMajor, isWithdrawal, onErr ->
                        viewModel.contributeToGoal(
                            goalId = activeGoal.goal.id,
                            amountMajor = amountMajor,
                            isWithdrawal = isWithdrawal,
                            onSuccess = { contributingGoal = null },
                            onError = onErr
                        )
                    }
                )
            }

            ProHubOverlaysHost(
                bundle = currentBundle,
                userEmail = userEmail,
                proHubState = proHubState,
                proHubViewModel = proHubViewModel,
                financeViewModel = viewModel,
                hostActivity = context as? FragmentActivity,
                showSettings = showSettings,
                showSecurityVault = showSecurityVault,
                showSplitGroups = showSplitGroups,
                showUdhaarKhata = showUdhaarKhata,
                showLeakRadar = showLeakRadar,
                showReceiptSource = showReceiptSource,
                showVoiceDialog = showVoiceDialog,
                voiceTranscript = voiceTranscript,
                vaultUnlockError = vaultUnlockError,
                onCloseSettings = { showSettings = false },
                onCloseSecurityVault = { showSecurityVault = false },
                onCloseSplitGroups = { showSplitGroups = false },
                onCloseUdhaarKhata = { showUdhaarKhata = false },
                onCloseLeakRadar = { showLeakRadar = false },
                onCloseReceiptSource = { showReceiptSource = false },
                onCloseVoiceDialog = { showVoiceDialog = false },
                onOpenRewards = { showRewards = true },
                onExportCsv = { csvExportLauncher.launch("myexpensebook-$selectedMonth.csv") },
                onExportJson = { jsonExportLauncher.launch("myexpensebook-backup.json") },
                onSignOut = { signOutUser(credentialManager, scope) },
                onPickGalleryReceipt = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTakeCameraReceipt = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        val uri = createTempReceiptCaptureUri(context)
                        pendingCameraUri = uri
                        cameraCaptureLauncher.launch(uri)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onLaunchVoiceMic = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak expense, e.g. Petrol 500 UPI")
                    }
                    try {
                        voiceRecognizerLauncher.launch(intent)
                    } catch (_: Exception) {
                        viewModel.notifyMessage("Voice input unavailable on this device. Type the expense instead.")
                    }
                },
                onParseVoicePhrase = { text ->
                    val currency = currentBundle?.profile?.currency ?: com.example.data.model.CurrencyCode.INR
                    proHubViewModel.parseVoiceOrTextExpense(
                        transcript = text,
                        currency = currency,
                        onExtracted = { draft ->
                            showVoiceDialog = false
                            openAiDraftInEditor(draft, "AI Voice Entry")
                        },
                        onNotice = viewModel::notifyMessage
                    )
                },
                onVaultUnlockErrorChange = { vaultUnlockError = it }
            )
        }
    }
}
