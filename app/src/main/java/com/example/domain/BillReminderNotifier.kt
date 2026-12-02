package com.example.domain

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.BudgetStatus
import com.example.ui.viewmodel.FinanceDataBundle

/**
 * Local Android Notification helper for Recurring Bill & Budget Threshold Alerts.
 * Uses zero foreground services and respects Android 13+ runtime POST_NOTIFICATIONS consent.
 */
object BillReminderNotifier {

    private const val CHANNEL_ID = "myexpensebook_alerts"
    private const val CHANNEL_NAME = "Bills & Budget Alerts"
    private const val NOTIF_ID_SUMMARY = 4102

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for upcoming recurring bills and monthly category budget limits."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    /**
     * Evaluates active recurring bills due this month + >=80% budgets and posts a concise local alert.
     * Returns a user-facing summary message for Snackbar feedback.
     */
    fun postDigestAlertIfPermitted(context: Context, bundle: FinanceDataBundle): String {
        if (!hasNotificationPermission(context)) {
            return "Grant notification permission to receive bill and budget alerts."
        }
        ensureChannel(context)

        val month = bundle.dashboard.selectedMonth
        val dueBills = bundle.recurring.filter { it.lastAppliedMonth != month }
        val riskyBudgets = bundle.dashboard.budgetProgressList.filter {
            it.status == BudgetStatus.WARNING || it.status == BudgetStatus.EXCEEDED
        }

        val title: String
        val body: String
        if (dueBills.isEmpty() && riskyBudgets.isEmpty()) {
            title = "MyExpenseBook · All Clear"
            body = "No pending bills or budget alerts for ${FinancialEngine.formatMonthLabel(month)}."
        } else {
            val parts = mutableListOf<String>()
            if (dueBills.isNotEmpty()) {
                val totalDue = dueBills.sumOf { it.amountMinor }
                parts += "${dueBills.size} bill(s) pending (${FinancialEngine.formatCompactMinor(totalDue, bundle.profile.currency)})"
            }
            if (riskyBudgets.isNotEmpty()) {
                val top = riskyBudgets.first()
                parts += "${top.budget.category} budget at ${top.percentUsed.toInt()}%"
            }
            title = "MyExpenseBook Finance Alert"
            body = parts.joinToString(" · ")
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_SUMMARY, notif)
            "Alert sent: $body"
        } catch (e: SecurityException) {
            "Notification permission not granted."
        }
    }
}
