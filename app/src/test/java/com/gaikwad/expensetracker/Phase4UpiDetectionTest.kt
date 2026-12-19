package com.gaikwad.expensetracker

import android.app.Notification
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import android.service.notification.StatusBarNotification
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gaikwad.expensetracker.data.AppDatabase
import com.gaikwad.expensetracker.data.ExpenseRepository
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.PaymentMethods
import com.gaikwad.expensetracker.data.model.TransactionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionStatus
import com.gaikwad.expensetracker.upi.NotificationAccessHelper
import com.gaikwad.expensetracker.upi.UpiDetectionProcessor
import com.gaikwad.expensetracker.upi.UpiNotificationParser
import com.gaikwad.expensetracker.upi.UpiParseResult
import com.gaikwad.expensetracker.upi.UpiProcessingOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4UpiDetectionTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: ExpenseRepository

    private val gpayPkg = "com.google.android.apps.nbu.paisa.user"
    private val phonePePkg = "com.phonepe.app"
    private val paytmPkg = "net.one97.paytm"
    private val whatsappPkg = "com.whatsapp"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ExpenseRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun filtersOtpAndSensitiveCredentialNotifications() {
        val sensitiveSamples = listOf(
            "Your OTP for ₹500 payment is 482913. Do not share." to gpayPkg,
            "One-time password 112233 for ₹1,200 transaction" to phonePePkg,
            "Enter your UPI PIN to authorize ₹350 transfer" to paytmPkg,
            "Never share your MPIN or CVV with anyone for ₹100 refund" to gpayPkg,
            "Verification code 998877 for login. Password reset requested." to phonePePkg,
            "Your authentication code is 654321 for ₹2,000 order" to paytmPkg
        )

        sensitiveSamples.forEach { (body, pkg) ->
            val result = UpiNotificationParser.parse(
                packageName = pkg,
                title = "Security Alert",
                body = body
            )
            assertTrue("Expected sensitive message to be ignored: $body", result is UpiParseResult.Ignored)
        }
    }

    @Test
    fun filtersFailedDeclinedCancelledRequestsAndPromos() {
        val nonCompletedSamples = listOf(
            "Payment of ₹450 to Swiggy failed due to server error.",
            "Transaction declined: insufficient balance for ₹1,200 payment to Uber.",
            "Your payment of ₹799 to Amazon was cancelled.",
            "Payment request of ₹500 from Rahul Sharma. Approve this payment.",
            "Collect request: Rohan wants to collect ₹300 via UPI.",
            "Requested ₹250 from you on Google Pay.",
            "Win up to ₹100 cashback offer on your next ₹199 recharge!",
            "You earned a scratch card worth ₹50 on payment to Zomato.",
            "Mandate created for ₹299 monthly subscription."
        )

        nonCompletedSamples.forEach { body ->
            val result = UpiNotificationParser.parse(
                packageName = gpayPkg,
                title = "Google Pay",
                body = body
            )
            assertTrue("Expected non-completed/promo message to be ignored: $body", result is UpiParseResult.Ignored)
        }
    }

    @Test
    fun detectsValidExpensesAcrossSupportedAppsAndStripsBalance() {
        val gpay = UpiNotificationParser.parse(
            packageName = gpayPkg,
            title = "Google Pay",
            body = "Paid ₹450.75 to Swiggy via UPI. Avl Bal: ₹12,500.00. UPI Ref No: 604123456789",
            postTimeMillis = 1_740_000_000_000L
        )
        assertTrue(gpay is UpiParseResult.Parsed)
        val gpayTx = (gpay as UpiParseResult.Parsed).transaction
        assertEquals(450.75, gpayTx.amountINR, 0.001)
        assertEquals("expense", gpayTx.type)
        assertEquals("Swiggy", gpayTx.counterparty)
        assertEquals("To Swiggy", gpayTx.suggestedTitle)
        assertEquals(Categories.FOOD_DINING, gpayTx.suggestedCategory)
        assertEquals("604123456789", gpayTx.upiRefId)

        val phonePe = UpiNotificationParser.parse(
            packageName = phonePePkg,
            title = "PhonePe",
            body = "You sent Rs. 320 to Uber India. Ref ID: 512345678901"
        )
        assertTrue(phonePe is UpiParseResult.Parsed)
        val phonePeTx = (phonePe as UpiParseResult.Parsed).transaction
        assertEquals(320.0, phonePeTx.amountINR, 0.001)
        assertEquals("expense", phonePeTx.type)
        assertEquals("Uber India", phonePeTx.counterparty)
        assertEquals(Categories.TRANSPORT, phonePeTx.suggestedCategory)
        assertEquals("512345678901", phonePeTx.upiRefId)

        val paytm = UpiNotificationParser.parse(
            packageName = paytmPkg,
            title = "Paytm",
            body = "Paid INR 1,499 to Airtel Broadband. UTR: 412345678901"
        )
        assertTrue(paytm is UpiParseResult.Parsed)
        val paytmTx = (paytm as UpiParseResult.Parsed).transaction
        assertEquals(1499.0, paytmTx.amountINR, 0.001)
        assertEquals("expense", paytmTx.type)
        assertEquals(Categories.BILLS_UTILITIES, paytmTx.suggestedCategory)

        // WhatsApp Pay valid payment passes while casual chat mentioning ₹ is ignored
        val waPayment = UpiNotificationParser.parse(
            packageName = whatsappPkg,
            title = "WhatsApp",
            body = "You paid ₹180 to Ramesh Tea Stall via UPI"
        )
        assertTrue(waPayment is UpiParseResult.Parsed)
        assertEquals(180.0, (waPayment as UpiParseResult.Parsed).transaction.amountINR, 0.001)

        val waChat = UpiNotificationParser.parse(
            packageName = whatsappPkg,
            title = "Amit",
            body = "Hey, can you bring snacks around ₹200 tomorrow?"
        )
        assertTrue(waChat is UpiParseResult.Ignored)

        // Unsupported package must always be ignored
        val unsupported = UpiNotificationParser.parse(
            packageName = "com.unsupported.randomapp",
            title = "Payment",
            body = "Paid ₹500 to Merchant via UPI"
        )
        assertTrue(unsupported is UpiParseResult.Ignored)
    }

    @Test
    fun detectsValidIncomeTransactions() {
        val paidYou = UpiNotificationParser.parse(
            packageName = gpayPkg,
            title = "Priya Kulkarni",
            body = "Priya Kulkarni paid you ₹2,500.00 via UPI. Ref: 704123456789"
        )
        assertTrue(paidYou is UpiParseResult.Parsed)
        val tx1 = (paidYou as UpiParseResult.Parsed).transaction
        assertEquals(2500.0, tx1.amountINR, 0.001)
        assertEquals("income", tx1.type)
        assertEquals("Priya Kulkarni", tx1.counterparty)
        assertEquals("From Priya Kulkarni", tx1.suggestedTitle)
        assertEquals(Categories.INCOME_SALARY, tx1.suggestedCategory)
        assertEquals("704123456789", tx1.upiRefId)

        val credited = UpiNotificationParser.parse(
            packageName = "com.snapwork.hdfc",
            title = "HDFC Bank",
            body = "A/c credited with Rs. 45,000.00 by Acme Corp. Avl bal: ₹1,10,000.00. UTR: 804123456789"
        )
        assertTrue(credited is UpiParseResult.Parsed)
        val tx2 = (credited as UpiParseResult.Parsed).transaction
        assertEquals(45000.0, tx2.amountINR, 0.001)
        assertEquals("income", tx2.type)
        assertEquals("Acme Corp", tx2.counterparty)
        assertEquals(Categories.INCOME_SALARY, tx2.suggestedCategory)

        val refund = UpiNotificationParser.parse(
            packageName = phonePePkg,
            title = "PhonePe",
            body = "Refund of ₹699 credited from Amazon. Txn ID: 904123456789"
        )
        assertTrue(refund is UpiParseResult.Parsed)
        val tx3 = (refund as UpiParseResult.Parsed).transaction
        assertEquals(699.0, tx3.amountINR, 0.001)
        assertEquals("income", tx3.type)
        assertEquals(Categories.INCOME_SALARY, tx3.suggestedCategory)
    }

    @Test
    fun suppressesDuplicateDetectionsByRefFallbackAndConfirmedLedger() = runBlocking {
        repository.setUpiDetectionEnabled(true)
        val processor = UpiDetectionProcessor(
            context = context,
            repository = repository,
            accessChecker = { true }
        )

        val baseTime = 1_740_000_000_000L

        // 1. Primary UPI Ref ID deduplication across apps and timestamps
        val first = processor.processNotificationPayload(
            packageName = gpayPkg,
            title = "Google Pay",
            body = "Paid ₹500 to Cafe Mocha. UPI Ref No: 612345678901",
            postTimeMillis = baseTime
        )
        assertTrue(first is UpiProcessingOutcome.Queued)

        val dupByRef = processor.processNotificationPayload(
            packageName = "com.snapwork.hdfc",
            title = "HDFC Bank",
            body = "A/c debited by Rs. 500.00 for Cafe Mocha. Ref No 612345678901",
            postTimeMillis = baseTime + 600_000L
        )
        assertTrue(dupByRef is UpiProcessingOutcome.Duplicate)

        // 2. Fallback deduplication (no Ref ID) within 3-minute window
        val fbFirst = processor.processNotificationPayload(
            packageName = phonePePkg,
            title = "PhonePe",
            body = "Paid ₹220 to Metro Mart via UPI",
            postTimeMillis = baseTime
        )
        assertTrue(fbFirst is UpiProcessingOutcome.Queued)

        val fbDup = processor.processNotificationPayload(
            packageName = phonePePkg,
            title = "PhonePe",
            body = "You paid ₹220.00 to Metro Mart via UPI",
            postTimeMillis = baseTime + 120_000L
        )
        assertTrue(fbDup is UpiProcessingOutcome.Duplicate)

        // Outside the 3-minute guard window (and different 5-minute fingerprint bucket) is treated as a distinct payment
        val fbLater = processor.processNotificationPayload(
            packageName = phonePePkg,
            title = "PhonePe",
            body = "Paid ₹220 to Metro Mart via UPI",
            postTimeMillis = baseTime + 600_000L
        )
        assertTrue(fbLater is UpiProcessingOutcome.Queued)

        // 3. Cross-check against already confirmed ledger transaction carrying the same UPI Ref ID
        repository.insertTransaction(
            TransactionEntity(
                id = "tx_existing_ref",
                title = "To Zepto",
                amountINR = 340.0,
                type = "expense",
                category = Categories.FOOD_DINING,
                paymentMethod = PaymentMethods.UPI,
                date = "2026-02-20",
                notes = "Confirmed manually • UPI Ref: 998877665544",
                createdAt = baseTime
            )
        )
        val dupAgainstLedger = processor.processNotificationPayload(
            packageName = gpayPkg,
            title = "Google Pay",
            body = "Paid ₹340 to Zepto via UPI. Ref: 998877665544",
            postTimeMillis = baseTime + 10_000L
        )
        assertTrue(dupAgainstLedger is UpiProcessingOutcome.Duplicate)
        assertEquals(3, db.upiDetectionDao().observeDetectionHistory().first().size)
    }

    @Test
    fun respectsNotificationPermissionRevocationAndDisabledSetting() = runBlocking {
        // Empty Settings.Secure means Notification Listener access is not granted
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", null)
        assertFalse(NotificationAccessHelper.hasNotificationListenerAccess(context))

        // Grant via Settings.Secure flat component string, then revoke
        val flattened = NotificationAccessHelper.listenerComponentName(context).flattenToString()
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", flattened)
        assertTrue(NotificationAccessHelper.hasNotificationListenerAccess(context))

        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "")
        assertFalse(NotificationAccessHelper.hasNotificationListenerAccess(context))

        // Processor ignores valid payment notifications when access is revoked
        repository.setUpiDetectionEnabled(true)
        var accessGranted = true
        val processor = UpiDetectionProcessor(
            context = context,
            repository = repository,
            accessChecker = { accessGranted }
        )

        accessGranted = false
        val revokedOutcome = processor.processNotificationPayload(
            packageName = gpayPkg,
            title = "Google Pay",
            body = "Paid ₹300 to Swiggy via UPI. Ref: 112233445566"
        )
        assertTrue(revokedOutcome is UpiProcessingOutcome.Ignored)
        assertTrue(db.upiDetectionDao().observeDetectionHistory().first().isEmpty())

        // Processor also ignores notifications when user disables UPI detection toggle
        accessGranted = true
        repository.setUpiDetectionEnabled(false)
        val disabledOutcome = processor.processNotificationPayload(
            packageName = gpayPkg,
            title = "Google Pay",
            body = "Paid ₹300 to Swiggy via UPI. Ref: 112233445566"
        )
        assertTrue(disabledOutcome is UpiProcessingOutcome.Ignored)
        assertTrue(db.upiDetectionDao().observeDetectionHistory().first().isEmpty())
    }

    @Test
    fun requiresExplicitUserConfirmationAndSupportsDismissal() = runBlocking {
        repository.setUpiDetectionEnabled(true)
        val processor = UpiDetectionProcessor(
            context = context,
            repository = repository,
            accessChecker = { true }
        )

        val queued = processor.processNotificationPayload(
            packageName = gpayPkg,
            title = "Google Pay",
            body = "Paid ₹640 to Zomato via UPI. Ref: 334455667788"
        ) as UpiProcessingOutcome.Queued

        // Pending detections must never be auto-saved to the transactions ledger
        assertTrue(db.transactionDao().getAllTransactionsSnapshot().isEmpty())
        assertEquals(UpiDetectionStatus.PENDING, queued.detection.status)

        // Dismissing keeps the ledger empty and marks detection DISMISSED
        repository.dismissUpiDetection(queued.detection.id)
        assertTrue(db.transactionDao().getAllTransactionsSnapshot().isEmpty())
        val dismissed = db.upiDetectionDao().getById(queued.detection.id)
        assertNotNull(dismissed)
        assertEquals(UpiDetectionStatus.DISMISSED, dismissed!!.status)
        assertNull(dismissed.confirmedTransactionId)

        // Confirming a new detection creates one ledger transaction with UPI Ref metadata
        val secondQueued = processor.processNotificationPayload(
            packageName = phonePePkg,
            title = "PhonePe",
            body = "Paid ₹899 to Blinkit via UPI. Ref: 445566778899"
        ) as UpiProcessingOutcome.Queued

        val confirmedTx = repository.confirmUpiDetection(
            detectionId = secondQueued.detection.id,
            title = "Weekly Groceries",
            amountINR = 899.0,
            type = "expense",
            category = Categories.FOOD_DINING,
            date = secondQueued.detection.transactionDate,
            notes = "Verified"
        )
        assertNotNull(confirmedTx)
        assertTrue(confirmedTx!!.notes?.contains("UPI Ref: 445566778899") == true)
        assertEquals(1, db.transactionDao().getAllTransactionsSnapshot().size)
        assertEquals(
            UpiDetectionStatus.CONFIRMED,
            db.upiDetectionDao().getById(secondQueued.detection.id)?.status
        )
        assertEquals(1, db.syncDao().getQueueCount())
    }

    @Test
    fun ignoresGroupSummaryAndOngoingStatusBarNotifications() = runBlocking {
        repository.setUpiDetectionEnabled(true)
        val processor = UpiDetectionProcessor(
            context = context,
            repository = repository,
            accessChecker = { true }
        )

        val summaryNotification = Notification().apply {
            flags = Notification.FLAG_GROUP_SUMMARY
            extras = Bundle().apply {
                putCharSequence(Notification.EXTRA_TITLE, "Google Pay")
                putCharSequence(Notification.EXTRA_TEXT, "Paid ₹500 to Swiggy via UPI. Ref: 556677889900")
            }
        }
        val summarySbn = StatusBarNotification(
            gpayPkg, gpayPkg, 1, "summary", 0, 0, 0,
            summaryNotification, android.os.Process.myUserHandle(), 1_740_000_000_000L
        )
        assertTrue(processor.processStatusBarNotification(summarySbn) is UpiProcessingOutcome.Ignored)

        val ongoingNotification = Notification().apply {
            flags = Notification.FLAG_ONGOING_EVENT
            extras = Bundle().apply {
                putCharSequence(Notification.EXTRA_TITLE, "PhonePe")
                putCharSequence(Notification.EXTRA_TEXT, "Paid ₹250 to Uber via UPI. Ref: 556677889901")
            }
        }
        val ongoingSbn = StatusBarNotification(
            phonePePkg, phonePePkg, 2, "ongoing", 0, 0, 0,
            ongoingNotification, android.os.Process.myUserHandle(), 1_740_000_000_000L
        )
        assertTrue(processor.processStatusBarNotification(ongoingSbn) is UpiProcessingOutcome.Ignored)
        assertTrue(db.upiDetectionDao().observeDetectionHistory().first().isEmpty())
    }
}
