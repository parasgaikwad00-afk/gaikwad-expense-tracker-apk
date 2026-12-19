package com.gaikwad.expensetracker.upi

import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.data.model.UpiDetectionEntity
import com.gaikwad.expensetracker.data.model.UpiDetectionStatus
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class SupportedUpiApp(
    val packageName: String,
    val displayName: String,
    val shortBadge: String,
    val isChatPaymentApp: Boolean = false
)

data class ParsedUpiTransaction(
    val sourcePackage: String,
    val appName: String,
    val amountINR: Double,
    val type: String, // "expense" | "income"
    val counterparty: String,
    val suggestedTitle: String,
    val suggestedCategory: String,
    val transactionDate: String, // "YYYY-MM-DD"
    val transactionTime: String, // "HH:mm"
    val detectedAt: Long,
    val upiRefId: String?,
    val dedupeFingerprint: String
) {
    fun toEntity(id: String = "upi_${detectedAt}_${UUID.randomUUID().toString().take(6)}"): UpiDetectionEntity {
        return UpiDetectionEntity(
            id = id,
            sourcePackage = sourcePackage,
            appName = appName,
            amountINR = amountINR,
            type = type,
            counterparty = counterparty,
            suggestedTitle = suggestedTitle,
            suggestedCategory = suggestedCategory,
            transactionDate = transactionDate,
            transactionTime = transactionTime,
            detectedAt = detectedAt,
            upiRefId = upiRefId,
            dedupeFingerprint = dedupeFingerprint,
            status = UpiDetectionStatus.PENDING,
            confirmedTransactionId = null,
            resolvedAt = null
        )
    }
}

sealed interface UpiParseResult {
    data class Parsed(val transaction: ParsedUpiTransaction) : UpiParseResult
    data class Ignored(val reason: String) : UpiParseResult
}

object UpiNotificationParser {

    val SUPPORTED_APPS: List<SupportedUpiApp> = listOf(
        SupportedUpiApp("com.google.android.apps.nbu.paisa.user", "Google Pay", "GPay"),
        SupportedUpiApp("com.phonepe.app", "PhonePe", "PhonePe"),
        SupportedUpiApp("com.phonepe.app.business", "PhonePe Business", "PhonePe"),
        SupportedUpiApp("net.one97.paytm", "Paytm", "Paytm"),
        SupportedUpiApp("com.paytm.merchants", "Paytm Business", "Paytm"),
        SupportedUpiApp("in.org.npci.upiapp", "BHIM UPI", "BHIM"),
        SupportedUpiApp("in.amazon.mShop.android.shopping", "Amazon Pay", "Amazon Pay"),
        SupportedUpiApp("com.dreamplug.androidapp", "CRED", "CRED"),
        SupportedUpiApp("com.whatsapp", "WhatsApp Pay", "WA Pay", isChatPaymentApp = true),
        SupportedUpiApp("com.whatsapp.w4b", "WhatsApp Business Pay", "WA Pay", isChatPaymentApp = true),
        SupportedUpiApp("com.sbi.upi", "BHIM SBI Pay", "SBI Pay"),
        SupportedUpiApp("com.snapwork.hdfc", "HDFC Bank", "HDFC"),
        SupportedUpiApp("com.csam.icici.bank.imobile", "iMobile Pay", "ICICI"),
        SupportedUpiApp("com.axis.mobile", "Axis Mobile", "Axis"),
        SupportedUpiApp("com.msf.kbank.mobile", "Kotak Mobile", "Kotak")
    )

    private val APP_BY_PACKAGE: Map<String, SupportedUpiApp> = SUPPORTED_APPS.associateBy { it.packageName }

    fun findSupportedApp(packageName: String): SupportedUpiApp? = APP_BY_PACKAGE[packageName]

    // Thread-safe date/time formatters
    private val isoDateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val timeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm", Locale.US)
    }

    // Security & privacy guard: never parse OTPs, PINs, passwords, or non-completed requests
    private val sensitiveOrOtpRegex = Regex(
        """\b(otp|one[\s-]*time[\s-]*password|verification[\s-]*code|cvv|mpin|upi[\s-]*pin|atm[\s-]*pin|passcode|password|secret[\s-]*code|login[\s-]*code|2fa|auth(?:entication)?[\s-]*code|do\s+not\s+share)\b""",
        RegexOption.IGNORE_CASE
    )

    private val nonCompletedOrPromoRegex = Regex(
        """\b(failed|declined|unsuccessful|cancelled|canceled|expired|timed?\s*out|could\s+not\s+complete|insufficient\s+balance|payment\s+request|collect\s+request|requested\s+(?:₹|rs\.?|inr|you|money)|requesting\s+(?:₹|rs\.?|inr)|wants\s+to\s+collect|approve\s+(?:this\s+)?payment|mandate\s+(?:created|paused|revoked)|win\s+up\s+to|cashback\s+offer|scratch\s+card|flat\s+₹?\d+%?\s+off)\b""",
        RegexOption.IGNORE_CASE
    )

    private val balanceStripRegex = Regex(
        """(?:avl\.?|available)\s*bal(?:ance)?\s*[:\-]?\s*(?:₹|rs\.?|inr)?\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?""",
        RegexOption.IGNORE_CASE
    )

    private val amountRegex = Regex(
        """(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val incomeRegex = Regex(
        """\b(?:received(?:\s+money)?(?:\s+of)?|money\s+received|paid\s+you|sent\s+you|credited(?:\s+to|\s+by|\s+with)?|has\s+credited|a/c\s+credited|account\s+credited|refund\s+(?:of|from|credited)|cashback\s+(?:received|credited)|cr\.)\b""",
        RegexOption.IGNORE_CASE
    )

    private val expenseRegex = Regex(
        """\b(?:paid\s+to|you\s+paid|paid\s+(?:₹|rs\.?|inr)|sent\s+to|you\s+sent|sent\s+(?:₹|rs\.?|inr)|transferred\s+to|transferred\s+(?:₹|rs\.?|inr)|debited(?:\s+by|\s+for|\s+from|\s+with)?|a/c\s+debited|account\s+debited|payment\s+(?:of\s+.*?\s+)?to|spent\s+(?:at|on)|autopay\s+(?:of|to)|dr\.)\b""",
        RegexOption.IGNORE_CASE
    )

    private val upiRefRegex = Regex(
        """(?:upi\s*ref(?:\s*(?:no\.?|id))?|ref(?:\s*(?:no\.?|id))?|utr(?:\s*(?:no\.?|id))?|txn\s*id|transaction\s*id|rrn)\s*[:.#\- ]*\s*([A-Za-z0-9]{8,24})\b""",
        RegexOption.IGNORE_CASE
    )

    private val fallback12DigitRefRegex = Regex(
        """(?:ref|utr|txn|upi|rrn)\b[^0-9]{0,12}(\d{12})\b""",
        RegexOption.IGNORE_CASE
    )

    private val incomeCounterpartyPatterns = listOf(
        Regex("""^([A-Za-z0-9&._' @-]{2,60}?)\s+(?:paid\s+you|sent\s+you)\b""", RegexOption.IGNORE_CASE),
        Regex(
            """(?:received(?:\s+money)?(?:\s+of)?(?:\s+(?:₹|rs\.?|inr)\s*[0-9,.]+)?\s+from|credited(?:\s+(?:with|by)\s+(?:₹|rs\.?|inr)\s*[0-9,.]+)?\s+(?:by|from)|refund(?:\s+of\s+(?:₹|rs\.?|inr)\s*[0-9,.]+)?(?:\s+credited)?\s+from)\s+([A-Za-z0-9&._' @-]{2,60}?)(?=\s+(?:via|using|on|through|into|in|to|ref|utr|upi|txn|rrn)\b|[.,;!|]|$)""",
            RegexOption.IGNORE_CASE
        )
    )

    private val expenseCounterpartyPatterns = listOf(
        Regex(
            """(?:paid|sent|transferred)(?:\s+(?:₹|rs\.?|inr)\s*[0-9,.]+)?\s+(?:to|towards)\s+([A-Za-z0-9&._' @-]{2,60}?)(?=\s+(?:via|using|on|through|from|ref|utr|upi|txn|rrn|for)\b|[.,;!|]|$)""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """(?:payment\s+(?:of\s+(?:₹|rs\.?|inr)\s*[0-9,.]+\s+)?to|spent\s+at|autopay\s+to|debited\s+(?:for|towards))\s+([A-Za-z0-9&._' @-]{2,60}?)(?=\s+(?:via|using|on|through|from|ref|utr|upi|txn|rrn)\b|[.,;!|]|$)""",
            RegexOption.IGNORE_CASE
        )
    )

    private val genericTitleSet = setOf(
        "google pay", "gpay", "phonepe", "paytm", "bhim", "amazon pay", "cred",
        "whatsapp", "payment", "transaction", "upi", "payment successful",
        "transaction successful", "money received", "money sent", "alert"
    )

    private val honorificPrefixRegex = Regex("""^(?:mr\.?|mrs\.?|ms\.?)\s+""", RegexOption.IGNORE_CASE)
    private val accountSuffixRegex = Regex("""\s+(?:a/c|account|xx+\d+).*$""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("""\s+""")

    fun parse(
        packageName: String,
        title: String?,
        body: String?,
        postTimeMillis: Long = System.currentTimeMillis()
    ): UpiParseResult {
        val supportedApp = findSupportedApp(packageName)
            ?: return UpiParseResult.Ignored("Unsupported package: $packageName")

        val cleanTitle = title?.trim().orEmpty()
        val cleanBody = body?.trim().orEmpty()
        val combined = when {
            cleanTitle.isEmpty() -> cleanBody
            cleanBody.isEmpty() -> cleanTitle
            cleanBody.contains(cleanTitle, ignoreCase = true) -> cleanBody
            else -> "$cleanTitle $cleanBody"
        }
        if (combined.isBlank()) {
            return UpiParseResult.Ignored("Empty notification content")
        }

        if (sensitiveOrOtpRegex.containsMatchIn(combined)) {
            return UpiParseResult.Ignored("Filtered sensitive OTP or credential message")
        }

        if (nonCompletedOrPromoRegex.containsMatchIn(combined)) {
            return UpiParseResult.Ignored("Filtered failed, request, or promotional notification")
        }

        if (supportedApp.isChatPaymentApp) {
            val hasCurrency = amountRegex.containsMatchIn(combined)
            val hasUpiCue = combined.contains("upi", ignoreCase = true) ||
                incomeRegex.containsMatchIn(combined) ||
                expenseRegex.containsMatchIn(combined)
            if (!hasCurrency || !hasUpiCue) {
                return UpiParseResult.Ignored("Ignored non-payment chat notification")
            }
        }

        // Remove balance clause before extracting transaction amount
        val textWithoutBalance = balanceStripRegex.replace(combined, " ")
        val amountMatch = amountRegex.find(textWithoutBalance)
            ?: return UpiParseResult.Ignored("No valid INR amount found")
        val parsedAmount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull()
        if (parsedAmount == null || !parsedAmount.isFinite() || parsedAmount <= 0.0 || parsedAmount > 10_000_000.0) {
            return UpiParseResult.Ignored("Invalid transaction amount")
        }

        val isIncome = incomeRegex.containsMatchIn(textWithoutBalance)
        val isExpense = if (isIncome) false else expenseRegex.containsMatchIn(textWithoutBalance)

        val txType = when {
            isIncome -> "income"
            isExpense -> "expense"
            else -> return UpiParseResult.Ignored("Ambiguous transaction direction")
        }

        val upiRefId = extractUpiRefId(combined)
        val counterparty = extractCounterparty(
            cleanTitle = cleanTitle,
            text = textWithoutBalance,
            type = txType,
            appName = supportedApp.displayName
        )

        val suggestedTitle = if (txType == "income") {
            "From $counterparty"
        } else {
            "To $counterparty"
        }.take(80)

        val suggestedCategory = inferCategory(counterparty, textWithoutBalance, txType)
        val timestamp = if (postTimeMillis > 0L) postTimeMillis else System.currentTimeMillis()
        val dateStr = isoDateFormat.get()?.format(Date(timestamp)) ?: "2026-01-01"
        val timeStr = timeFormat.get()?.format(Date(timestamp)) ?: "00:00"

        val fingerprint = computeFingerprint(
            upiRefId = upiRefId,
            type = txType,
            amountINR = parsedAmount,
            counterparty = counterparty,
            timestampMillis = timestamp
        )

        return UpiParseResult.Parsed(
            ParsedUpiTransaction(
                sourcePackage = supportedApp.packageName,
                appName = supportedApp.displayName,
                amountINR = parsedAmount,
                type = txType,
                counterparty = counterparty,
                suggestedTitle = suggestedTitle,
                suggestedCategory = suggestedCategory,
                transactionDate = dateStr,
                transactionTime = timeStr,
                detectedAt = timestamp,
                upiRefId = upiRefId,
                dedupeFingerprint = fingerprint
            )
        )
    }

    private fun extractUpiRefId(text: String): String? {
        val primary = upiRefRegex.find(text)?.groupValues?.getOrNull(1)?.trim()
        if (!primary.isNullOrBlank() && primary.any { it.isDigit() }) {
            return primary.uppercase(Locale.US)
        }
        val fallback = fallback12DigitRefRegex.find(text)?.groupValues?.getOrNull(1)?.trim()
        return fallback?.takeIf { it.length == 12 }
    }

    private fun extractCounterparty(
        cleanTitle: String,
        text: String,
        type: String,
        appName: String
    ): String {
        val patterns = if (type == "income") incomeCounterpartyPatterns else expenseCounterpartyPatterns
        for (regex in patterns) {
            val match = regex.find(text)?.groupValues?.getOrNull(1)
            val cleaned = cleanPartyName(match, appName)
            if (cleaned != null) return cleaned
        }

        // Clean title fallback if it names a merchant/person rather than generic header
        val titleCandidate = cleanPartyName(cleanTitle, appName)
        if (titleCandidate != null && !amountRegex.containsMatchIn(titleCandidate)) {
            return titleCandidate
        }

        return if (type == "income") "UPI Sender" else "UPI Merchant"
    }

    private fun cleanPartyName(raw: String?, appName: String): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace(honorificPrefixRegex, "")
            .replace(accountSuffixRegex, "")
            .replace(whitespaceRegex, " ")
            .trim(' ', '.', ',', ':', '-', ';', '|')
        if (cleaned.length < 2) return null
        val lower = cleaned.lowercase(Locale.US)
        if (lower in genericTitleSet || lower == appName.lowercase(Locale.US)) return null
        if (lower.startsWith("paid ") || lower.startsWith("received ") || lower.startsWith("you ")) return null
        return cleaned.take(60)
    }

    private fun inferCategory(counterparty: String, contextText: String, type: String): String {
        if (type == "income") return Categories.INCOME_SALARY
        val combined = "$counterparty $contextText".lowercase(Locale.US)
        return when {
            listOf("swiggy", "zomato", "chai", "tea", "coffee", "cafe", "starbucks", "domino", "pizza", "burger", "restaurant", "bakery", "blinkit", "zepto", "instamart", "bigbasket", "dmart", "grocer", "dairy", "food").any { it in combined } ->
                Categories.FOOD_DINING
            listOf("uber", "ola", "rapido", "metro", "irctc", "rail", "petrol", "diesel", "fuel", "shell", "hpcl", "bpcl", "indian oil", "fastag", "parking", "auto", "cab", "flight", "indigo").any { it in combined } ->
                Categories.TRANSPORT
            listOf("airtel", "jio", "vi ", "vodafone", "bsnl", "electricity", "bescom", "mahadiscom", "tata power", "broadband", "act fibernet", "gas", "bill", "recharge", "dth", "water").any { it in combined } ->
                Categories.BILLS_UTILITIES
            listOf("apollo", "1mg", "pharmeasy", "medplus", "pharmacy", "hospital", "clinic", "doctor", "gym", "cult.fit", "health").any { it in combined } ->
                Categories.HEALTH_FITNESS
            listOf("bookmyshow", "netflix", "spotify", "prime video", "hotstar", "pvr", "inox", "youtube", "cinema", "movie", "steam").any { it in combined } ->
                Categories.ENTERTAINMENT
            listOf("udemy", "coursera", "byju", "unacademy", "tuition", "college", "school", "book", "exam").any { it in combined } ->
                Categories.EDUCATION
            else -> Categories.SHOPPING
        }
    }

    fun computeFingerprint(
        upiRefId: String?,
        type: String,
        amountINR: Double,
        counterparty: String,
        timestampMillis: Long
    ): String {
        val seed = if (!upiRefId.isNullOrBlank()) {
            "REF|${upiRefId.trim().uppercase(Locale.US)}"
        } else {
            val paise = Math.round(amountINR * 100.0)
            val normParty = counterparty.trim().lowercase(Locale.US).replace(whitespaceRegex, " ")
            val bucket = timestampMillis / (5 * 60 * 1000L)
            "FB|$type|$paise|$normParty|$bucket"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
