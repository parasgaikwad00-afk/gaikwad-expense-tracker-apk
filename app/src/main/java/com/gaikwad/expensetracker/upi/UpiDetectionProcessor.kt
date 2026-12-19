package com.gaikwad.expensetracker.upi

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import com.gaikwad.expensetracker.data.ExpenseRepository
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity

sealed interface UpiProcessingOutcome {
    data class Queued(val detection: UpiDetectionEntity) : UpiProcessingOutcome
    data class Duplicate(val reason: String) : UpiProcessingOutcome
    data class Ignored(val reason: String) : UpiProcessingOutcome
}

/**
 * Coordinates privacy-safe notification filtering, UPI parsing, deduplication,
 * and queuing into unconfirmed local detections.
 */
class UpiDetectionProcessor(
    private val context: Context,
    private val repository: ExpenseRepository,
    private val accessChecker: (Context) -> Boolean = { NotificationAccessHelper.hasNotificationListenerAccess(it) }
) {

    suspend fun processStatusBarNotification(sbn: StatusBarNotification?): UpiProcessingOutcome {
        if (sbn == null) {
            return UpiProcessingOutcome.Ignored("Null status bar notification")
        }

        val notification = sbn.notification
            ?: return UpiProcessingOutcome.Ignored("Missing notification payload")

        val flags = notification.flags
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0 ||
            (flags and Notification.FLAG_ONGOING_EVENT) != 0
        ) {
            return UpiProcessingOutcome.Ignored("Ignored group summary or ongoing notification")
        }

        val extras = notification.extras
            ?: return UpiProcessingOutcome.Ignored("Missing notification extras")

        // Extract only minimal title/body text transiently in memory; never persist raw payloads
        val title = (extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
            ?.toString()
        val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
            ?.toString()

        return processNotificationPayload(
            packageName = sbn.packageName.orEmpty(),
            title = title,
            body = body,
            postTimeMillis = sbn.postTime
        )
    }

    suspend fun processNotificationPayload(
        packageName: String,
        title: String?,
        body: String?,
        postTimeMillis: Long = System.currentTimeMillis()
    ): UpiProcessingOutcome {
        if (!accessChecker(context)) {
            return UpiProcessingOutcome.Ignored("Notification listener access is not granted")
        }

        if (!repository.isUpiDetectionEnabled()) {
            return UpiProcessingOutcome.Ignored("UPI auto-detection is disabled")
        }

        return when (val parsed = UpiNotificationParser.parse(packageName, title, body, postTimeMillis)) {
            is UpiParseResult.Ignored -> UpiProcessingOutcome.Ignored(parsed.reason)
            is UpiParseResult.Parsed -> {
                val saved = repository.recordParsedUpiDetectionIfUnique(parsed.transaction)
                if (saved != null) {
                    UpiProcessingOutcome.Queued(saved)
                } else {
                    UpiProcessingOutcome.Duplicate("Duplicate UPI transaction suppressed")
                }
            }
        }
    }
}
