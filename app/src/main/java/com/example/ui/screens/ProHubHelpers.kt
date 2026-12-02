package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.example.data.model.CurrencyCode
import com.example.data.model.DarkModePreference
import com.example.data.model.KhataDirection
import com.example.data.model.TxType
import com.example.domain.FinancialEngine
import com.example.ui.theme.FinanceTheme
import com.example.ui.viewmodel.FinanceDataBundle
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.ProHubState
import com.example.ui.viewmodel.ProHubViewModel
import java.io.File
import java.util.UUID

/**
 * Decodes a downsampled Bitmap safely from a Photo Picker or FileProvider URI
 * so large phone photos never cause OutOfMemoryError or exceed Gemini payload limits.
 */
fun decodeReceiptBitmap(context: Context, uri: Uri, maxEdgePx: Int = 1400): Bitmap? {
    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sample = 1
        while ((rawW / sample) > maxEdgePx || (rawH / sample) > maxEdgePx) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }.getOrNull()
}

/**
 * Creates a temporary receipt capture URI confined strictly to app-private cache/receipts
 * via FileProvider (zero external storage permissions required).
 */
fun createTempReceiptCaptureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsOverlayScreen(
    bundle: FinanceDataBundle,
    userEmail: String?,
    onSavePreferences: (String, CurrencyCode, DarkModePreference, Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onLoadSampleLedger: () -> Unit,
    onOpenRewards: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)
    val ext = FinanceTheme.colors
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
                            modifier = Modifier.testTag("settings_overlay_back")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = { Text("Settings & Account", style = MaterialTheme.typography.titleMedium) },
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
            SettingsScreen(
                bundle = bundle,
                userEmail = userEmail,
                onSavePreferences = onSavePreferences,
                onExportCsv = onExportCsv,
                onExportJson = onExportJson,
                onLoadSampleLedger = onLoadSampleLedger,
                onOpenRewards = onOpenRewards,
                onSignOut = onSignOut,
                onDeleteAccount = onDeleteAccount,
                modifier = Modifier.widthIn(max = 840.dp)
            )
        }
    }
}

@Composable
fun ProHubOverlaysHost(
    bundle: FinanceDataBundle?,
    userEmail: String?,
    proHubState: ProHubState,
    proHubViewModel: ProHubViewModel,
    financeViewModel: FinanceViewModel,
    hostActivity: FragmentActivity?,
    showSettings: Boolean,
    showSecurityVault: Boolean,
    showSplitGroups: Boolean,
    showUdhaarKhata: Boolean,
    showLeakRadar: Boolean,
    showReceiptSource: Boolean,
    showVoiceDialog: Boolean,
    voiceTranscript: String,
    vaultUnlockError: String?,
    onCloseSettings: () -> Unit,
    onCloseSecurityVault: () -> Unit,
    onCloseSplitGroups: () -> Unit,
    onCloseUdhaarKhata: () -> Unit,
    onCloseLeakRadar: () -> Unit,
    onCloseReceiptSource: () -> Unit,
    onCloseVoiceDialog: () -> Unit,
    onOpenRewards: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onSignOut: () -> Unit,
    onPickGalleryReceipt: () -> Unit,
    onTakeCameraReceipt: () -> Unit,
    onLaunchVoiceMic: () -> Unit,
    onParseVoicePhrase: (String) -> Unit,
    onVaultUnlockErrorChange: (String?) -> Unit
) {
    if (showSettings && bundle != null) {
        SettingsOverlayScreen(
            bundle = bundle,
            userEmail = userEmail,
            onSavePreferences = financeViewModel::updateSettings,
            onExportCsv = onExportCsv,
            onExportJson = onExportJson,
            onLoadSampleLedger = financeViewModel::loadSampleLedger,
            onOpenRewards = {
                onCloseSettings()
                onOpenRewards()
            },
            onSignOut = onSignOut,
            onDeleteAccount = {
                financeViewModel.deleteAccountData { onSignOut() }
            },
            onClose = onCloseSettings
        )
    }

    if (showSecurityVault) {
        SecurityVaultScreen(
            config = proHubState.vaultConfig,
            posture = proHubState.postureReport,
            auditEvents = proHubState.securityEvents,
            onToggleBiometricLock = { enabled ->
                proHubViewModel.setBiometricLockEnabled(enabled, financeViewModel::notifyMessage)
            },
            onToggleScreenShield = { enabled ->
                proHubViewModel.setScreenShieldEnabled(enabled, financeViewModel::notifyMessage)
            },
            onToggleStealthBlur = proHubViewModel::setStealthBalanceBlur,
            onSelectAutoLockSeconds = proHubViewModel::setAutoLockSeconds,
            onRunIntegrityScan = {
                proHubViewModel.runIntegrityScan(financeViewModel::notifyMessage)
            },
            onLockNow = {
                proHubViewModel.lockVaultNow(financeViewModel::notifyMessage)
            },
            onClose = onCloseSecurityVault
        )
    }

    if (showSplitGroups && bundle != null) {
        SplitGroupsScreen(
            groups = proHubState.splitGroups,
            expenses = proHubState.splitExpenses,
            currency = bundle.profile.currency,
            isProActive = bundle.rewardWallet.isProPassActive(),
            isBusy = proHubState.isMutating,
            onCreateGroup = proHubViewModel::createSplitGroup,
            onAddExpense = proHubViewModel::addSplitExpense,
            onToggleGroupSettled = { groupId, settled ->
                proHubViewModel.toggleGroupSettled(groupId, settled, financeViewModel::notifyMessage)
            },
            onDeleteExpense = { expenseId ->
                proHubViewModel.deleteSplitExpense(expenseId, financeViewModel::notifyMessage)
            },
            onDeleteGroup = { groupId ->
                proHubViewModel.deleteSplitGroup(groupId, financeViewModel::notifyMessage)
            },
            onClose = onCloseSplitGroups
        )
    }

    if (showUdhaarKhata && bundle != null) {
        UdhaarKhataScreen(
            entries = proHubState.khataEntries,
            currency = bundle.profile.currency,
            isBusy = proHubState.isMutating,
            onAddEntry = proHubViewModel::addKhataEntry,
            onSettleEntry = { entry, amountMajor, alsoRecordInLedger, onDone, onError ->
                proHubViewModel.settleKhataEntry(
                    entry = entry,
                    amountMajor = amountMajor,
                    onSettled = { _ ->
                        if (alsoRecordInLedger) {
                            val defaultAccId = bundle.accounts.firstOrNull { !it.archived }?.id.orEmpty()
                            if (defaultAccId.isNotBlank()) {
                                val txType = if (entry.khataDirection == KhataDirection.LENT) TxType.INCOME else TxType.EXPENSE
                                val cat = if (entry.khataDirection == KhataDirection.LENT) "Other Income" else "Bills"
                                val label = if (entry.khataDirection == KhataDirection.LENT) {
                                    "Khata received: ${entry.partyName}"
                                } else {
                                    "Khata paid: ${entry.partyName}"
                                }
                                financeViewModel.saveTransaction(
                                    existingId = null,
                                    idempotencyDocId = UUID.randomUUID().toString(),
                                    txType = txType,
                                    amountMajor = amountMajor,
                                    category = cat,
                                    title = label.take(80),
                                    notes = "Settled via Udhaar Khata (${entry.scope.label})",
                                    occurredOn = FinancialEngine.todayIsoDate(),
                                    accountId = defaultAccId,
                                    toAccountId = "",
                                    saveAsTemplate = false,
                                    onSuccess = {
                                        financeViewModel.notifyMessage("Settlement saved & posted to Ledger")
                                        onDone()
                                    },
                                    onError = { err ->
                                        financeViewModel.notifyMessage("Khata settled (Ledger skipped: $err)")
                                        onDone()
                                    }
                                )
                            } else {
                                financeViewModel.notifyMessage("Settlement saved to Khata")
                                onDone()
                            }
                        } else {
                            financeViewModel.notifyMessage("Settlement saved to Khata")
                            onDone()
                        }
                    },
                    onError = onError
                )
            },
            onDeleteEntry = { entryId ->
                proHubViewModel.deleteKhataEntry(entryId, financeViewModel::notifyMessage)
            },
            onClose = onCloseUdhaarKhata
        )
    }

    if (showLeakRadar && bundle != null) {
        val today = FinancialEngine.todayIsoDate()
        val freeLeft = (ProHubViewModel.FREE_AI_RUNS_PER_DAY - bundle.rewardWallet.effectiveAiToolsUsedToday(today))
            .coerceAtLeast(0)
        MoneyLeakRadarScreen(
            report = proHubState.leakAuditReport,
            currency = bundle.profile.currency,
            aiBusyLabel = proHubState.aiBusyLabel,
            aiErrorMessage = proHubState.aiErrorMessage,
            freeRunsLeftToday = freeLeft,
            isProActive = bundle.rewardWallet.isProPassActive(),
            onRunAudit = {
                proHubViewModel.runMoneyLeakAudit(bundle, financeViewModel::notifyMessage)
            },
            onOpenRewards = {
                onCloseLeakRadar()
                onOpenRewards()
            },
            onClose = onCloseLeakRadar
        )
    }

    if (showReceiptSource) {
        ReceiptSourceDialog(
            onPickGallery = {
                onCloseReceiptSource()
                onPickGalleryReceipt()
            },
            onTakeCameraPhoto = {
                onCloseReceiptSource()
                onTakeCameraReceipt()
            },
            onDismiss = onCloseReceiptSource
        )
    }

    if (showVoiceDialog) {
        VoiceExpenseDialog(
            initialTranscript = voiceTranscript,
            isBusy = proHubState.aiBusyLabel != null,
            onLaunchMic = onLaunchVoiceMic,
            onParse = onParseVoicePhrase,
            onDismiss = onCloseVoiceDialog
        )
    }

    // Zero-Trust Vault Lock Curtain ALWAYS renders last (above every screen & dialog).
    if (proHubState.isVaultLocked) {
        VaultLockCurtain(
            errorMessage = vaultUnlockError,
            onRequestUnlock = {
                val act = hostActivity
                if (act != null) {
                    onVaultUnlockErrorChange(null)
                    proHubViewModel.securityVault.authenticate(
                        activity = act,
                        onSuccess = {
                            onVaultUnlockErrorChange(null)
                            proHubViewModel.unlockVaultSucceeded()
                        },
                        onError = { err ->
                            onVaultUnlockErrorChange(err)
                        }
                    )
                } else {
                    onVaultUnlockErrorChange("Biometric host activity unavailable.")
                }
            }
        )
    }
}

