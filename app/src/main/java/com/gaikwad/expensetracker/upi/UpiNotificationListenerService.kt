package com.gaikwad.expensetracker.upi

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.gaikwad.expensetracker.data.AppDatabase
import com.gaikwad.expensetracker.data.ExpenseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Listens for UPI payment notifications from supported apps when enabled by the user
 * and delegates processing onto a supervised IO coroutine scope.
 */
class UpiNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val processor: UpiDetectionProcessor by lazy {
        val db = AppDatabase.getDatabase(applicationContext)
        val repository = ExpenseRepository(db)
        UpiDetectionProcessor(applicationContext, repository)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        serviceScope.launch {
            runCatching {
                processor.processStatusBarNotification(sbn)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
