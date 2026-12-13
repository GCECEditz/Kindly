package com.example

import com.example.data.NotificationEventType
import com.example.data.KindlyModuleGateway
import com.example.data.NotificationRecord
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.decodeFromString
import android.widget.Toast
import com.example.data.SocialSyncState
import com.example.data.SocialSyncStatus
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountRepository
import com.example.data.AiTranscriptRepository
import com.example.data.BudgetRecord
import com.example.data.DbTables
import com.example.data.DonationRepository
import com.example.data.KindlyUtils
import com.example.data.PaymentGatewayService
import com.example.data.ProfileRepository
import com.example.data.SandboxPaymentGateway
import com.example.data.Statuses
import com.example.model.ChatMessage
import com.example.model.FundraisingProgress
import com.example.model.GoogleSheetObject
import com.example.model.UserSheetAssociation
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.sheets.v4.Sheets
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import com.example.data.Donation

private const val MAX_TOTAL_CHARS = 120_000
private const val MAX_RANGE_PER_TAB = "A1:AZ1000"

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("UniFunderPrefs", Context.MODE_PRIVATE)
    // stores key-value pairs that are saved even when device restarts (only accessible by our app)
    private val KEY_LOGGED_IN = "is_logged_in"
    private val KEY_EMAIL = "logged_in_email"
    private val KEY_DISPLAY_NAME = "logged_in_display_name"

    private val feedPrefs =
        application.getSharedPreferences(
            "UniFunderFeedPrefs",
            Context.MODE_PRIVATE
        )

    val feedItems = mutableStateListOf<NotificationItem>()
    // Fundraising milestone local storage
    private val milestonePrefs =
        application.getSharedPreferences(
            "UniFunderMilestonePrefs",
            Context.MODE_PRIVATE
        )

    private val milestoneThresholds =
        listOf(25, 50, 75, 100)

    private fun getMilestoneKey(
        ngoId: String,
        goalAmount: Double
    ): String {
        val userId = loggedInEmail.trim().lowercase()
        return "milestone_${userId}_${ngoId}_$goalAmount"
    }

    private fun getFeedKey(): String {
        val userId = loggedInEmail.trim().lowercase()

        return if (userId.isBlank()) {
            "feed_items_guest"
        } else {
            "feed_items_$userId"
        }
    }

    private val posterPrefs = application.getSharedPreferences("KindlyModulePosters", Context.MODE_PRIVATE)
    private val notificationMutex = Mutex()
    private val socialMutex = Mutex()

    private fun databaseError(e: Exception) {
        Log.e("KindlyDB", "Module synchronization failed", e)
        Toast.makeText(getApplication<Application>(), "KindlyDB sync failed. Please sign in or try again.", Toast.LENGTH_SHORT).show()
    }

    private fun notificationTask(action: suspend (String) -> Unit) {
        val owner = loggedInEmail.trim().lowercase()
        if (owner.isBlank()) return
        viewModelScope.launch {
            notificationMutex.withLock {
                if (!isLoggedIn || loggedInEmail != owner) return@withLock
                try { action(owner) }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { databaseError(e) }
            }
        }
    }

    private suspend fun refreshNotifications(owner: String) {
        val rows = KindlyModuleGateway.json.decodeFromString<List<NotificationRecord>>(
            KindlyModuleGateway.call(owner, "notification_list"))
        if (isLoggedIn && loggedInEmail == owner) {
            feedItems.clear()
            feedItems.addAll(rows.map { row ->
                NotificationItem(id = row.notificationId, message = row.eventText,
                    timestamp = isoToEpochMillis(row.createdAt), isRead = row.isRead, eventType = row.type)
            })
        }
    }

    private fun loadFeedItems() = notificationTask { refreshNotifications(it) }

    // Detect newly reached fundraising milestones
    fun checkFundraisingMilestone(
        ngoId: String,
        ngoName: String,
        previousAmount: Double,
        currentAmount: Double,
        goalAmount: Double
    ) {
        if (goalAmount <= 0.0) return
        if (currentAmount <= previousAmount) return
        if (loggedInEmail.isBlank()) return

        val previousPercentage =
            (previousAmount / goalAmount) * 100

        val currentPercentage =
            (currentAmount / goalAmount) * 100

        val key = getMilestoneKey(
            ngoId,
            goalAmount
        )

        val reachedMilestones =
            milestonePrefs.getStringSet(
                key,
                emptySet()
            )?.toMutableSet() ?: mutableSetOf<String>()

        for (milestone in milestoneThresholds) {

            if (
                previousPercentage < milestone &&
                currentPercentage >= milestone &&
                milestone.toString() !in reachedMilestones
            ) {
                val raised = String.format(
                    Locale.US,
                    "%.2f",
                    currentAmount
                )

                val goal = String.format(
                    Locale.US,
                    "%.2f",
                    goalAmount
                )

                addFeedNotification(
                    message = "FUNDRAISING MILESTONE: $milestone% REACHED\n" +
                            "$ngoName\n" +
                            "RM $raised / RM $goal raised",
                    eventType = NotificationEventType.MILESTONE
                )

                reachedMilestones.add(
                    milestone.toString()
                )

                if (milestone == 100) {
                    // Auto-generate report PDF when 100% is reached
                    generateCampaignReportPdf(ngoId, ngoName, currentAmount, goalAmount)
                }

                // Insert into Supabase milestone_awards table
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        val progressRecords = SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS)
                            .select {
                                filter {
                                    eq("ngo_id", ngoId)
                                }
                            }
                            .decodeList<FundraisingProgress>()

                        if (progressRecords.isNotEmpty()) {
                            val progressId = progressRecords.first().progressId

                            @Serializable
                            data class MilestoneAwardPayload(
                                @SerialName("award_id") val awardId: String,
                                @SerialName("progress_id") val progressId: String,
                                @SerialName("threshold_percent") val thresholdPercent: Int,
                                @SerialName("awarded_at") val awardedAt: String
                            )

                            val award = MilestoneAwardPayload(
                                awardId = UUID.randomUUID().toString(),
                                progressId = progressId,
                                thresholdPercent = milestone,
                                awardedAt = Instant.now().toString()
                            )

                            SupabaseClient.client.postgrest.from(DbTables.MILESTONE_AWARDS).insert(award)
                        }
                    } catch (e: Exception) {
                        Log.e("MainViewModel", "Failed to insert milestone award $milestone", e)
                    }
                }
            }
        }

        milestonePrefs.edit()
            .putStringSet(key, reachedMilestones)
            .apply()
    }

    // Central notification entry point for every module.
    fun addFeedNotification(
        message: String,
        eventType: String = NotificationEventType.GENERAL,
        notificationId: String = UUID.randomUUID().toString()
    ) {
        if (message.isBlank() || !NotificationEventType.isValid(eventType)) return
        notificationTask { owner ->
            val record = NotificationRecord(notificationId, owner, eventType, message,
                createdAt = Instant.now().toString())
            KindlyModuleGateway.call(owner, "notification_create",
                KindlyModuleGateway.json.encodeToJsonElement(record).jsonObject)
            refreshNotifications(owner)
        }
    }

    fun toggleNotificationRead(id: String) = notificationTask { owner ->
        val item = feedItems.firstOrNull { it.id == id } ?: return@notificationTask
        KindlyModuleGateway.call(owner, "notification_read", buildJsonObject {
            put("notification_id", id); put("is_read", !item.isRead)
        })
        refreshNotifications(owner)
    }

    fun deleteNotification(id: String) = notificationTask { owner ->
        KindlyModuleGateway.call(owner, "notification_delete", buildJsonObject { put("notification_id", id) })
        refreshNotifications(owner)
    }

    fun clearAllNotifications() = notificationTask { owner ->
        KindlyModuleGateway.call(owner, "notification_clear")
        refreshNotifications(owner)
    }

    // Count unread notifications
    val unreadNotificationCount: Int
        get() = feedItems.count { !it.isRead }

    // --- Navigation Backstack ---
    private val _backStack = mutableStateListOf(Screen.SignInUp)
    val currentScreen: Screen get() = _backStack.lastOrNull() ?: Screen.SignInUp

    fun navigateTo(screen: Screen) {
        if (_backStack.lastOrNull() != screen) {
            _backStack.add(screen)
            if (isLoggedIn && KindlyModuleGateway.isActive(loggedInEmail)) loadFeedItems()
        }
    }

    fun navigateBack(): Boolean {
        if (_backStack.size > 1) {
            _backStack.removeAt(_backStack.lastIndex)
            return true
        }
        return false
    }

    // --- Auth State ---
    var isLoggedIn by mutableStateOf(value = false)
    var loggedInEmail by mutableStateOf("")
    var loggedInDisplayName by mutableStateOf("")
    var authError by mutableStateOf<String?>(null)
    var isAuthLoading by mutableStateOf(false)
    var googleCredential by mutableStateOf<GoogleAccountCredential?>(null)

    private fun completeSignIn(email: String, displayName: String) {
        val cleanEmail = email.trim().lowercase()
        loggedInEmail = cleanEmail
        isLoggedIn = true
        loggedInDisplayName = displayName
        authError = null
        isAuthLoading = false

        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_EMAIL, cleanEmail)
            .putString(KEY_DISPLAY_NAME, displayName)
            .apply()

        KindlyUtils.currentEmail = cleanEmail

        if (KindlyModuleGateway.isActive(cleanEmail)) {
            loadFeedItems()
            loadSocialDrafts()
        } else {
            feedItems.clear()
            socialDrafts.clear()
        }

        navigateTo(Screen.Home)
    }

    fun handleGoogleSignIn(email: String) {
        KindlyModuleGateway.deactivate()
        Log.d("MainViewModel", "Handling Google Sign-In for: $email")
        authError = null
        isAuthLoading = true
        val cleanEmail = email.trim().lowercase()
        val nameToUse = if (loggedInDisplayName.isNotBlank()) loggedInDisplayName else cleanEmail.substringBefore("@")
        viewModelScope.launch {
            AccountRepository.ensureGoogleUserRow(cleanEmail, nameToUse)
            completeSignIn(cleanEmail, nameToUse)
        }
    }

    fun registerAccount(fullName: String, email: String, password: String, role: String) {
        authError = null
        isAuthLoading = true
        viewModelScope.launch {
            val result = AccountRepository.register(fullName, email, password, role)
            if (result.success) {
                AccountRepository.ensureGoogleUserRow(email.trim().lowercase(), fullName.trim())
                completeSignIn(email.trim().lowercase(), fullName.trim())
            } else {
                authError = result.error
                isAuthLoading = false
            }
        }
    }

    fun signInWithEmail(email: String, password: String) {
        authError = null
        isAuthLoading = true
        viewModelScope.launch {
            val result = AccountRepository.signIn(email, password)
            if (result.success) {
                KindlyModuleGateway.activate(email)
                completeSignIn(email.trim().lowercase(), result.fullName ?: email.trim().lowercase().substringBefore("@"))
            } else {
                authError = result.error
                isAuthLoading = false
            }
        }
    }

    fun logout() {
        KindlyModuleGateway.deactivate()
        viewModelScope.launch { try { SupabaseClient.client.auth.signOut() } catch (e: Exception) { Log.w("KindlyDB", "Sign-out failed", e) } }
        feedItems.clear()
        socialDrafts.clear()

        isLoggedIn = false
        loggedInEmail = ""
        KindlyUtils.currentEmail = ""
        loggedInDisplayName = ""
        authError = null
        isAuthLoading = false
        googleCredential = null

        prefs.edit().clear().apply()

        _backStack.clear()
        _backStack.add(Screen.SignInUp)
    }

    fun loadLoginState() {
        // Legacy saved email is not a verified session. Sign in normally after a cold start.
        KindlyModuleGateway.deactivate()
        isLoggedIn = false
        loggedInEmail = ""
        loggedInDisplayName = ""
        KindlyUtils.currentEmail = ""
        prefs.edit().remove(KEY_LOGGED_IN).remove(KEY_EMAIL).remove(KEY_DISPLAY_NAME).apply()
    }

    val userInitials: String
        get() = if (loggedInDisplayName.isNotBlank()) {
            val parts = loggedInDisplayName.trim().split("\\s+".toRegex())
            if (parts.size >= 2) {
                (parts.first().take(1) + parts.last().take(1)).uppercase()
            } else {
                parts.first().take(1).uppercase()
            }
        } else {
            "UF"
        }

    var profileRole by mutableStateOf("")
    private var profileLoadedFor by mutableStateOf("")

    fun loadProfile() {
        val userId = KindlyUtils.currentUserUid()
        if (userId.isBlank() || userId == "anonymous_user") return
        if (profileLoadedFor == userId) return

        viewModelScope.launch {
            val profile = ProfileRepository.getProfile(userId)
            if (profile != null) {
                profileLoadedFor = userId
                if (profile.fullName.isNotBlank()) {
                    loggedInDisplayName = profile.fullName
                    prefs.edit().putString(KEY_DISPLAY_NAME, profile.fullName).apply()
                }
                if (profile.role.isNotBlank()) {
                    profileRole = profile.role
                }
            }
        }
    }

    fun saveProfile(newName: String, newRole: String, onDone: (Boolean) -> Unit) {
        val cleanName = newName.trim()
        val userId = KindlyUtils.currentUserUid()
        if (cleanName.isBlank() || userId.isBlank() || userId == "anonymous_user") {
            onDone(false)
            return
        }

        viewModelScope.launch {
            val success = ProfileRepository.updateProfile(userId, cleanName, newRole)
            if (success) {
                loggedInDisplayName = cleanName
                profileRole = newRole
                prefs.edit().putString(KEY_DISPLAY_NAME, cleanName).apply()
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    // --- Core Statistical State ---
    var fundsRaised by mutableStateOf(350.0)
    var fundsGoal by mutableStateOf(500.0)
    var donorsReached by mutableStateOf(12)
    var proposalsCreated by mutableStateOf(3)
    var proposalsApproved by mutableStateOf(1)
    var ngosPartnered by mutableStateOf(2)

    // --- Lists of Data ---
    val ngos = listOf(
        Ngo(
            id = "mt_miriam",
            name = "Mount Miriam Cancer Hospital",
            website = "https://mountmiriam.com",
            email = "fundraising@mountmiriam.com",
            description = "A not-for-profit cancer treatment centre providing compassionate, affordable oncology care and subsidised treatment to needy patients regardless of background.",
            initials = "MM",
            docTemplateUrl = "https://docs.google.com/document/d/1LeLGtoNpPN26ljF8cv7iRGjnhNJTW8iXs2NI4sFI6mU/copy"
        ),
        Ngo(
            id = "habitat",
            name = "The Habitat Foundation",
            website = "https://habitatfoundation.org.my",
            email = "info@habitatfoundation.org.my",
            description = "A Penang-based conservation organisation supporting biodiversity research, environmental education, and natural habitat protection in Malaysia's tropical rainforests.",
            initials = "HF",
            docTemplateUrl = "https://docs.google.com/document/d/1iBrvuj032V2WNTEzO1pwCqlmucCoigVSo7k4ZfPdVuA/copy"
        ),
        Ngo(
            id = "kawan",
            name = "Kawan",
            website = "https://www.ywampenang.org",
            email = "contact@kawanngo.org",
            description = "A centre to help needy people living in the city of George Town. It is run by an interdenominational Christian organisation called YWAM Malaysia. The acronym stands for Youth With A Mission.",
            initials = "KW",
            docTemplateUrl = "https://docs.google.com/document/d/17_Tc1j1k_rXmmewOeUSfPwMx6zqaRSZhRob4mTcjsEk/copy"
        ),
        Ngo(
            id = "st_nicholas",
            name = "St. Nicholas Home, Penang",
            website = "https://www.stnicholashome.org.my",
            email = "info@stnicholashome.org.my",
            description = "Established in 1926, one of Penang's oldest NGOs providing education, vocational training, and residential care for the blind and visually impaired, empowering them to live independent and dignified lives.",
            initials = "SN",
            docTemplateUrl = "https://docs.google.com/document/d/1KX2d1gN6C25kSn_jUz5xodyyQ2-zBrC0L6wFR_V2IMc/copy"
        ),
        Ngo(
            id = "wcc",
            name = "Women's Centre for Change (WCC) Penang",
            website = "https://www.wccpenang.org",
            email = "support@wccpenang.org",
            description = "A non-profit organisation established in 1985 promoting gender equality and providing crisis support, counselling, shelter, and legal aid to women and children facing domestic violence and abuse in Penang.",
            initials = "WC",
            docTemplateUrl = "https://docs.google.com/document/d/1eAp7xxN1fpHmVg-VQbFai5AwFCfZ_sc93ciIf6Vh534/copy"
        )
    )

    var selectedNgo by mutableStateOf<Ngo>(ngos.first())

    var selectedNgoId by mutableStateOf<String?>(null)
    var selectedProposalId by mutableStateOf<String?>(null)
    var editingProposalId by mutableStateOf<String?>(null)
    var selectedDonationNgoId by mutableStateOf<String?>(null)
    var editingDonationId by mutableStateOf<String?>(null)

    // Donation result state for PaymentResultScreen
    var lastDonation by mutableStateOf<com.example.data.Donation?>(null)
    var lastPaymentTransaction by mutableStateOf<com.example.data.PaymentTransaction?>(null)
    var lastDonationNgoName by mutableStateOf<String>("")
    var lastDonationCampaignTitle by mutableStateOf<String>("")

    // Shared pay-later flow: authorizes a PENDING donation through the sandbox gateway
    // and settles it (confirmed + receipt data, or failed + receipt data).
    // Returns true when the flow ran and the receipt state (lastDonation / lastPaymentTransaction /
    // lastDonationNgoName / lastDonationCampaignTitle) is populated — callers then navigate to
    // Screen.PaymentResult. Returns false when the row is missing, no longer pending, or the
    // confirm write failed (caller shows a toast and stays put).
    suspend fun payPendingDonation(donationId: String, ngoName: String, campaignTitle: String): Boolean {
        val donation = DonationRepository.getDonationById(donationId) ?: return false
        if (!donation.status.equals(Statuses.Donation.PENDING, ignoreCase = true)) return false

        val resolvedNgoName = ngoName.ifBlank { donation.ngoId }
        val resolvedTitle = campaignTitle.ifBlank { resolvedNgoName }
        val gateway: PaymentGatewayService = SandboxPaymentGateway()
        val result = gateway.authorize(donation)

        if (result.success) {
            val split = KindlyUtils.splitFees(donation.amount)
            if (!DonationRepository.confirmDonation(donationId, split.platformFee, split.ngoShare)) {
                // Authorized but the confirm write failed: leave the row PENDING — it stays a
                // draft the user can pay again from history.
                return false
            }
            val confirmed = DonationRepository.getDonationById(donationId) ?: return false
            val txn = com.example.data.PaymentTransaction(
                paymentId = UUID.randomUUID().toString(),
                donationId = donationId,
                gatewayReference = result.gatewayReference,
                amount = donation.amount,
                gatewayFee = result.gatewayFee,
                paymentStatus = "success",
                processedAt = Instant.now().toString(),
                createdAt = Instant.now().toString()
            )
            DonationRepository.insertPaymentTransaction(txn)

            val notificationId = UUID.randomUUID().toString()

            KindlyUtils.logActivity(
                userId = donation.donorId,
                title = "DONATION CONFIRMED",
                message = "${KindlyUtils.formatRm(donation.amount)} to ${resolvedNgoName}",
                type = NotificationEventType.DONATION,
                notificationId = notificationId
            )

            addFeedNotification(
                message = "DONATION CONFIRMED\n${KindlyUtils.formatRm(donation.amount)} donated to ${resolvedNgoName}",
                eventType = NotificationEventType.DONATION,
                notificationId = notificationId
            )
            lastDonation = confirmed
            lastPaymentTransaction = txn
            lastDonationNgoName = resolvedNgoName
            lastDonationCampaignTitle = resolvedTitle
            return true
        } else {
            DonationRepository.updateDonationStatus(donationId, Statuses.Donation.FAILED)
            val failed = DonationRepository.getDonationById(donationId) ?: donation
            val ref = if (result.gatewayReference.isNotBlank()) result.gatewayReference else "KN-" + Instant.now().toEpochMilli()
            val txn = com.example.data.PaymentTransaction(
                paymentId = UUID.randomUUID().toString(),
                donationId = donationId,
                gatewayReference = ref,
                amount = donation.amount,
                gatewayFee = result.gatewayFee,
                paymentStatus = "failed",
                processedAt = Instant.now().toString(),
                createdAt = Instant.now().toString()
            )
            DonationRepository.insertPaymentTransaction(txn)
            lastDonation = failed
            lastPaymentTransaction = txn
            lastDonationNgoName = resolvedNgoName
            lastDonationCampaignTitle = resolvedTitle
            return true
        }
    }



    // QR / FUNDRAISING PROGRESS

    // Total money raised by EVERY user for selected NGO
    var qrRaisedAmount by mutableStateOf(0.0)
        private set

    // Fundraising target
    var qrGoalAmount by mutableStateOf(0.0)
        private set

    // Link / information encoded inside QR
    var qrContent by mutableStateOf("")
        private set

    // Donation made by currently logged-in user
    var qrMyDonation by mutableStateOf(0.0)
        private set

    // Loading state
    var qrIsLoading by mutableStateOf(false)
        private set

    // Error message
    var qrError by mutableStateOf<String?>(null)
        private set

    // =======================================================
    // QR SESSION DATA
    // Resets when app is completely closed/reopened.
    // =======================================================

    private val qrSessionRaisedAmounts =
        mutableMapOf<String, Double>()

    private val qrSessionMyDonations =
        mutableMapOf<String, Double>()

    private val qrSessionGoalAmounts =
        mutableMapOf<String, Double>()

    private val qrSessionContents =
        mutableMapOf<String, String>()

    private val qrLoadedNgoIds =
        mutableSetOf<String>()


    // Called when user selects another NGO from dropdown
    fun selectNgoForQr(ngo: Ngo) {

        selectedNgo = ngo

        loadFundraisingProgress(
            ngo.id
        )
    }

    // =======================================================
    // SIMULATE QR DONATION
    // =======================================================
    suspend fun simulateQrDonation(ngoId: String, ngoName: String): Double = withContext(Dispatchers.IO) {
        val donationAmount = (5..50).random().toDouble()
        val userId = com.example.data.KindlyUtils.currentUserUid()
        val split = com.example.data.KindlyUtils.splitFees(donationAmount)
        val now = java.time.Instant.now()
        val nowStr = now.toString()
        val donationId = java.util.UUID.randomUUID().toString()

        val confirmedDonation = com.example.data.Donation(
            donationId = donationId,
            donorId = userId,
            ngoId = ngoId,
            amount = donationAmount,
            personalMessage = "QR Simulation Donation",
            paymentMethod = "qr_sim",
            donorDisplayName = null,
            status = com.example.data.Statuses.Donation.CONFIRMED,
            platformFee = split.platformFee,
            ngoShare = split.ngoShare,
            expiresAt = null,
            createdAt = nowStr,
            updatedAt = nowStr
        )

        try {
            KindlyUtils.ensureUserRow(userId)
            SupabaseClient.client.postgrest.from(DbTables.DONATIONS).insert(confirmedDonation)

            val ref = "QR-" + now.toEpochMilli()
            val amountBd = java.math.BigDecimal.valueOf(donationAmount).setScale(2, java.math.RoundingMode.HALF_UP)
            val calculatedFee = amountBd.multiply(java.math.BigDecimal("0.01")).setScale(2, java.math.RoundingMode.HALF_UP)
            val gatewayFee = maxOf(1.00, calculatedFee.toDouble())

            val txn = com.example.data.PaymentTransaction(
                paymentId = java.util.UUID.randomUUID().toString(),
                donationId = donationId,
                gatewayReference = ref,
                amount = donationAmount,
                gatewayFee = gatewayFee,
                paymentStatus = "success",
                processedAt = nowStr,
                createdAt = nowStr
            )
            SupabaseClient.client.postgrest.from(DbTables.PAYMENT_TRANSACTIONS).insert(txn)

            // 1. Log donation & activity (recomputeNgoTotals won't overwrite fundraising_progress anymore)
            com.example.data.DonationRepository.recomputeNgoTotals(userId, ngoId)
            val notificationId = UUID.randomUUID().toString()

            com.example.data.KindlyUtils.logActivity(
                userId = userId,
                title = "DONATION CONFIRMED",
                message = "${com.example.data.KindlyUtils.formatRm(donationAmount)} to $ngoName",
                type = NotificationEventType.DONATION,
                notificationId = notificationId
            )

// 2. Fetch the latest active campaign row for this NGO
            val existingProgress = SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS)
                .select {
                    filter {
                        eq("ngo_id", ngoId)
                    }
                    order("created_at", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
                    limit(1)
                }
                .decodeList<FundraisingProgress>()

            val currentCampaign = existingProgress.firstOrNull()
            val prevRaised = currentCampaign?.startingAmount ?: 0.0
            val goalAmount = currentCampaign?.goalAmount ?: 500.0
            val newRaised = prevRaised + donationAmount

            if (currentCampaign != null) {
                @Serializable
                data class UpdateStarting(
                    @SerialName("starting_amount") val startingAmount: Double
                )
                SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS).update(
                    UpdateStarting(startingAmount = newRaised)
                ) {
                    filter {
                        eq("progress_id", currentCampaign.progressId)
                    }
                }
            } else {
                @Serializable
                data class InsertNewProgress(
                    @SerialName("progress_id") val progressId: String,
                    @SerialName("ngo_id") val ngoId: String,
                    @SerialName("created_by") val createdBy: String,
                    @SerialName("starting_amount") val startingAmount: Double,
                    @SerialName("goal_amount") val goalAmount: Double,
                    @SerialName("donation_channel_url") val donationChannelUrl: String,
                    @SerialName("created_at") val createdAt: String,
                    @SerialName("updated_at") val updatedAt: String
                )
                SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS).insert(
                    InsertNewProgress(
                        progressId = UUID.randomUUID().toString(),
                        ngoId = ngoId,
                        createdBy = userId,
                        startingAmount = newRaised,
                        goalAmount = 500.0,
                        donationChannelUrl = selectedNgo.website,
                        createdAt = nowStr,
                        updatedAt = nowStr
                    )
                )
            }

            withContext(Dispatchers.Main) {
                val donationMessage =
                    "${com.example.data.KindlyUtils.formatRm(donationAmount)} DONATED TO ${ngoName.uppercase()}"

                addFeedNotification(donationMessage, NotificationEventType.DONATION, notificationId)

                // Single clean refresh bypassing the session cache
                qrLoadedNgoIds.remove(ngoId)
                loadFundraisingProgress(ngoId, forceRefresh = true)

                checkFundraisingMilestone(
                    ngoId = ngoId,
                    ngoName = ngoName,
                    previousAmount = prevRaised,
                    currentAmount = newRaised,
                    goalAmount = currentCampaign?.goalAmount ?: 500.0
                )
            }

            donationAmount
        } catch (e: Exception) {
            Log.e("QR_DONATION", "Failed simulateQrDonation", e)
            0.0
        }
    }

    // Donor Count and Days Remaining for QrCodeScreen
    var qrDonorCount by mutableStateOf(0)
        private set

    var qrDaysRemaining by mutableStateOf(30)
        private set

    suspend fun saveManualProgressRecord(
        ngoId: String,
        startingAmount: Double,
        goalAmount: Double,
        donationChannelUrl: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        // 1. Validate numeric finiteness and basic bounds
        if (!startingAmount.isFinite()) {
            return@withContext Result.failure(IllegalArgumentException("Starting amount must be a valid number."))
        }
        if (startingAmount < 0.0) {
            return@withContext Result.failure(IllegalArgumentException("Starting amount cannot be less than RM 0.00."))
        }
        if (startingAmount < qrRaisedAmount) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    "Starting amount cannot be less than the current raised amount (RM ${String.format(Locale.US, "%.2f", qrRaisedAmount)})."
                )
            )
        }
        if (!goalAmount.isFinite()) {
            return@withContext Result.failure(IllegalArgumentException("Goal amount must be a valid number."))
        }
        if (goalAmount <= 0.0) {
            return@withContext Result.failure(IllegalArgumentException("Goal amount must be greater than zero."))
        }
        if (goalAmount < startingAmount) {
            return@withContext Result.failure(IllegalArgumentException("Goal amount cannot be less than the starting raised amount."))
        }

        val trimmedUrl = donationChannelUrl.trim()
        if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://"))) {
            return@withContext Result.failure(IllegalArgumentException("Donation channel link must be a valid http/https URL."))
        }

        try {
            val cleanUserId = loggedInEmail.trim().lowercase().ifBlank { "system_admin" }
            KindlyUtils.ensureUserRow(cleanUserId)
            val nowStr = Instant.now().toString()

            @Serializable
            data class InsertProgress(
                @SerialName("progress_id") val progressId: String,
                @SerialName("ngo_id") val ngoId: String,
                @SerialName("created_by") val createdBy: String,
                @SerialName("starting_amount") val startingAmount: Double,
                @SerialName("goal_amount") val goalAmount: Double,
                @SerialName("donation_channel_url") val donationChannelUrl: String,
                @SerialName("created_at") val createdAt: String,
                @SerialName("updated_at") val updatedAt: String
            )

            @Serializable
            data class UpdateProgress(
                @SerialName("created_by") val createdBy: String,
                @SerialName("starting_amount") val startingAmount: Double,
                @SerialName("goal_amount") val goalAmount: Double,
                @SerialName("donation_channel_url") val donationChannelUrl: String,
                @SerialName("updated_at") val updatedAt: String
            )

            // Fetch the latest active campaign row for this NGO
            val existing = SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS)
                .select {
                    filter {
                        eq("ngo_id", ngoId)
                    }
                    order("created_at", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
                    limit(1)
                }
                .decodeList<FundraisingProgress>()

            val existingRecord = existing.firstOrNull()

            // 2. Re-verify against the latest database amount in case another donation occurred concurrently
            if (existingRecord != null && startingAmount < existingRecord.startingAmount) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Starting amount cannot be less than the latest raised amount in database (RM ${String.format(Locale.US, "%.2f", existingRecord.startingAmount)})."
                    )
                )
            }

            if (existingRecord != null) {
                val updatePayload = UpdateProgress(
                    createdBy = cleanUserId,
                    startingAmount = startingAmount,
                    goalAmount = goalAmount,
                    donationChannelUrl = trimmedUrl,
                    updatedAt = nowStr
                )
                SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS).update(updatePayload) {
                    filter {
                        eq("progress_id", existingRecord.progressId)
                    }
                }
            } else {
                val insertPayload = InsertProgress(
                    progressId = UUID.randomUUID().toString(),
                    ngoId = ngoId,
                    createdBy = cleanUserId,
                    startingAmount = startingAmount,
                    goalAmount = goalAmount,
                    donationChannelUrl = trimmedUrl,
                    createdAt = nowStr,
                    updatedAt = nowStr
                )
                SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS).insert(insertPayload)
            }

            withContext(Dispatchers.Main) {
                qrRaisedAmount = startingAmount
                qrGoalAmount = goalAmount
                qrContent = trimmedUrl
                qrLoadedNgoIds.remove(ngoId)
                loadFundraisingProgress(ngoId)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to save manual progress", e)
            Result.failure(e)
        }
    }

    suspend fun deleteProgressRecord(ngoId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val existing = SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS)
                .select {
                    filter {
                        eq("ngo_id", ngoId)
                    }
                }
                .decodeList<FundraisingProgress>()

            if (existing.isNotEmpty()) {
                val progressId = existing.first().progressId
                // Delete milestone awards for this progress record
                try {
                    SupabaseClient.client.postgrest.from(DbTables.MILESTONE_AWARDS).delete {
                        filter {
                            eq("progress_id", progressId)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Failed to delete milestone awards", e)
                }
            }

            SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS).delete {
                filter {
                    eq("ngo_id", ngoId)
                }
            }
            withContext(Dispatchers.Main) {
                milestonePrefs.edit().remove(getMilestoneKey(ngoId, qrGoalAmount)).apply()
                qrLoadedNgoIds.remove(ngoId)
                qrRaisedAmount = 0.0
                qrGoalAmount = 500.0
                qrContent = selectedNgo.website
                qrMyDonation = 0.0
                qrDonorCount = 0
            }
            true
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to delete progress record", e)
            false
        }
    }

    // =======================================================
    // CAMPAIGN PERFORMANCE REPORT PDF GENERATOR
    // =======================================================
    fun generateCampaignReportPdf(
        ngoId: String = selectedNgo.id,
        ngoName: String = selectedNgo.name,
        raisedAmount: Double = qrRaisedAmount,
        goalAmount: Double = qrGoalAmount
    ): File? {
        try {
            val appCtx = getApplication<Application>()
            val reportsDir = File(appCtx.filesDir, "reports")
            if (!reportsDir.exists()) {
                reportsDir.mkdirs()
            }

            val timestampStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            val pdfFile = File(reportsDir, "Campaign_Report_${ngoId}_$timestampStr.pdf")

            val document = android.graphics.pdf.PdfDocument()
            val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 14f
                isAntiAlias = true
            }

            val titlePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#0B2545")
                textSize = 22f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val subtitlePaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#134074")
                textSize = 16f
                isFakeBoldText = true
                isAntiAlias = true
            }

            var y = 50f
            canvas.drawText("KINDLY - CAMPAIGN PERFORMANCE REPORT", 40f, y, titlePaint)
            y += 30f

            paint.textSize = 12f
            paint.color = android.graphics.Color.GRAY
            canvas.drawText("Generated on: ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))}", 40f, y, paint)
            y += 40f

            canvas.drawText("NGO Partner: $ngoName", 40f, y, subtitlePaint)
            y += 30f

            val progressPct = if (goalAmount > 0.0) ((raisedAmount / goalAmount) * 100).coerceIn(0.0, 100.0) else 0.0
            val split = KindlyUtils.splitFees(raisedAmount)

            canvas.drawText("FUNDRAISING SUMMARY", 40f, y, subtitlePaint)
            y += 25f
            paint.color = android.graphics.Color.BLACK
            canvas.drawText("• Total Raised Amount: RM ${String.format(Locale.US, "%.2f", raisedAmount)}", 60f, y, paint)
            y += 22f
            canvas.drawText("• Target Goal: RM ${String.format(Locale.US, "%.2f", goalAmount)}", 60f, y, paint)
            y += 22f
            canvas.drawText("• Final Progress Percentage: ${String.format(Locale.US, "%.1f", progressPct)}%", 60f, y, paint)
            y += 35f

            canvas.drawText("FINANCIAL BREAKDOWN", 40f, y, subtitlePaint)
            y += 25f
            canvas.drawText("• NGO Share (95%): RM ${String.format(Locale.US, "%.2f", split.ngoShare)}", 60f, y, paint)
            y += 22f
            canvas.drawText("• Platform Commission (5%): RM ${String.format(Locale.US, "%.2f", split.platformFee)}", 60f, y, paint)
            y += 35f

            canvas.drawText("MILESTONE TIMELINE & BADGES", 40f, y, subtitlePaint)
            y += 25f
            val milestones = listOf(25, 50, 75, 100)
            milestones.forEach { m ->
                val reached = progressPct >= m
                val statusText = if (reached) "[ ACHIEVED ]" else "[ PENDING ]"
                canvas.drawText("• Milestone $m% Badge: $statusText", 60f, y, paint)
                y += 22f
            }

            y += 25f
            canvas.drawText("FUNDRAISING ACTIVITY OVER TIME", 40f, y, subtitlePaint)
            y += 25f
            canvas.drawText("• Campaign initialized and active.", 60f, y, paint)
            y += 22f
            canvas.drawText("• Verified contributions logged securely via payment gateway.", 60f, y, paint)
            y += 50f

            paint.color = android.graphics.Color.GRAY
            paint.textSize = 10f
            canvas.drawText("Kindly Impact Platform — Partnership for the Goals (SDG 17)", 40f, 800f, paint)

            document.finishPage(page)
            val fos = java.io.FileOutputStream(pdfFile)
            document.writeTo(fos)
            document.close()
            fos.close()

            Log.d("MainViewModel", "Campaign PDF Report successfully saved to ${pdfFile.absolutePath}")
            addFeedNotification(
                message = "PDF Report generated for $ngoName",
                eventType = NotificationEventType.REPORT
            )
            return pdfFile
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to generate campaign report PDF", e)
            return null
        }
    }
    // LOAD FUNDRAISING PROGRESS
// =======================================================
    fun loadFundraisingProgress(
        ngoId: String = selectedNgo.id,
        forceRefresh: Boolean = false
    ) {
        if (!forceRefresh && qrLoadedNgoIds.contains(ngoId)) {
            qrRaisedAmount = qrSessionRaisedAmounts[ngoId] ?: 0.0
            qrMyDonation = qrSessionMyDonations[ngoId] ?: 0.0
            qrGoalAmount = qrSessionGoalAmounts[ngoId] ?: 500.0
            qrContent = qrSessionContents[ngoId] ?: selectedNgo.website
            qrError = null
            return
        }

        // ===================================================
        // FIRST TIME OPENING THIS NGO
        // LOAD SUPABASE / DEFAULT DATA
        // ===================================================
        viewModelScope.launch {
            qrIsLoading = true
            qrError = null

            try {
                // Fetch ONLY the latest active campaign row for this NGO
                val activeCampaign = withContext(Dispatchers.IO) {
                    SupabaseClient.client
                        .postgrest.from(DbTables.FUNDRAISING_PROGRESS)
                        .select {
                            filter {
                                eq("ngo_id", ngoId)
                            }
                            order("created_at", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
                            limit(1)
                        }
                        .decodeList<FundraisingProgress>()
                        .firstOrNull()
                }

                if (activeCampaign == null) {
                    qrRaisedAmount = 0.0
                    qrGoalAmount = 500.0
                    qrContent = selectedNgo.website
                    qrMyDonation = 0.0
                    qrError = "No campaign progress record found. Please configure campaign details."
                } else {
                    qrRaisedAmount = activeCampaign.raised_amount
                    qrGoalAmount = if (activeCampaign.goal_amount > 0.0) activeCampaign.goal_amount else 500.0
                    qrContent = activeCampaign.qr_content.ifBlank { selectedNgo.website }

                    // Calculate user's personal donations strictly within this active campaign's timeframe
                    val currentUserId = loggedInEmail.trim().lowercase()
                    qrMyDonation = if (currentUserId.isBlank()) {
                        0.0
                    } else {
                        withContext(Dispatchers.IO) {
                            val campaignStart = activeCampaign.createdAt
                            val myDonations = SupabaseClient.client
                                .postgrest.from(DbTables.DONATIONS)
                                .select {
                                    filter {
                                        eq("ngo_id", ngoId)
                                        eq("donor_id", currentUserId)
                                        eq("status", Statuses.Donation.CONFIRMED)
                                        // Only count donations made since this campaign started
                                        if (!campaignStart.isNullOrBlank()) {
                                            gte("created_at", campaignStart)
                                        }
                                    }
                                }
                                .decodeList<Donation>()

                            myDonations.sumOf { it.amount }
                        }
                    }
                }

                // ===================================================
                // SAVE INITIAL RESULT INTO SESSION
                // ===================================================
                qrSessionRaisedAmounts[ngoId] = qrRaisedAmount
                qrSessionMyDonations[ngoId] = qrMyDonation
                qrSessionGoalAmounts[ngoId] = qrGoalAmount
                qrSessionContents[ngoId] = qrContent
                qrLoadedNgoIds.add(ngoId)

            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to load fundraising progress", e)

                qrRaisedAmount = 0.0
                qrGoalAmount = 500.0
                qrContent = selectedNgo.website
                qrMyDonation = 0.0

                qrSessionRaisedAmounts[ngoId] = qrRaisedAmount
                qrSessionMyDonations[ngoId] = qrMyDonation
                qrSessionGoalAmounts[ngoId] = qrGoalAmount
                qrSessionContents[ngoId] = qrContent
                qrLoadedNgoIds.add(ngoId)

                qrError = "Supabase unavailable. Please configure campaign details."
            } finally {
                qrIsLoading = false
            }
        }
    }



    // Active dropdowns
    var activeProposalNgoId by mutableStateOf<String?>(null)

    // Ask AI Chat State ---------------------------------------------------------------------------
    private val _isAiLoading = MutableStateFlow(false)
    private val _chatText = MutableStateFlow<String>("")
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())

    val aiChatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()
    val aiChatText: StateFlow<String> = _chatText.asStateFlow()
    val isAiLoading = _isAiLoading.asStateFlow()

    private val _aiSnackbar = MutableStateFlow<String?>(null)
    val aiSnackbar = _aiSnackbar.asStateFlow()
    fun consumeAiSnackbar() { _aiSnackbar.value = null }

    val aiReactions = mutableStateMapOf<String, String>()
    fun setAiReaction(messageId: String, reaction: String) { aiReactions[messageId] = reaction }

    var currentAiContextType by mutableStateOf(Statuses.Ai.CONTEXT_GENERAL)
    var currentAiConversationId by mutableStateOf<String?>(null)

    fun onChatTextChange(value: String) { _chatText.value = value }

    fun loadAiContext(contextType: String) {
        currentAiContextType = contextType
        viewModelScope.launch {
            val userId = KindlyUtils.currentUserUid()
            val convId = AiTranscriptRepository.ensureConversation(userId, contextType)
            currentAiConversationId = convId
            if (convId != null) {
                val rawMessages = AiTranscriptRepository.getRecentMessages(convId, limit = 50)
                val chatMessages = rawMessages.map { msg ->
                    val isUser = msg.sender == Statuses.Ai.SENDER_USER
                    ChatMessage(
                        id = msg.messageId,
                        text = msg.messageText,
                        isUser = isUser,
                        senderName = if (isUser) (loggedInDisplayName.ifBlank { "Kindly User" }) else "Kindly AI",
                        initials = if (isUser) userInitials else "AI",
                        timestamp = formatMessageTimestamp(msg.createdAt)
                    )
                }
                _chatMessages.value = chatMessages
            }
        }
    }

    private fun formatMessageTimestamp(isoString: String?): String {
        if (isoString.isNullOrBlank()) return LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM-dd HH:mm"))
        return try {
            val instant = Instant.parse(isoString)
            val formatter = DateTimeFormatter.ofPattern("MMM-dd HH:mm", java.util.Locale.US).withZone(ZoneId.systemDefault())
            formatter.format(instant)
        } catch (e: Exception) {
            isoString.take(16)
        }
    }

    // Budget Screen States  -----------------------------------------------------------------------

    private val _activeBudgetDropdownId = MutableStateFlow<String?>(null)

    private val _budgets = MutableStateFlow<List<Budget>>(emptyList())

    private val _selected_budget = MutableStateFlow<Budget?>(null)
    private val _budget_search_query = MutableStateFlow<String>("")
    private val _budget_name = MutableStateFlow<String>("")
    private val _budget_description = MutableStateFlow<String>("")
    private val _sheets_link = MutableStateFlow<String>("")

    private val _create_budget_alert_isActive = MutableStateFlow<Boolean>(false)
    private val _rename_budget_alert_isActive = MutableStateFlow<Boolean>(false)
    private val _delete_budget_alert_isActive = MutableStateFlow<Boolean>(false)


    var selectedBudget = _selected_budget.asStateFlow()
    var activeBudgetDropdownId = _activeBudgetDropdownId.asStateFlow()
    var budgets = _budgets.asStateFlow()
    var budget_search_query = _budget_search_query.asStateFlow()
    var budget_name = _budget_name.asStateFlow()
    var budget_description = _budget_description.asStateFlow()
    var sheets_link = _sheets_link.asStateFlow()
    var create_budget_alert_isActive = _create_budget_alert_isActive.asStateFlow()
    var rename_budget_alert_isActive = _rename_budget_alert_isActive.asStateFlow()
    var delete_budget_alert_isActive = _delete_budget_alert_isActive.asStateFlow()

    private val _authIntent = MutableStateFlow<Intent?>(null)
    val authIntent = _authIntent.asStateFlow()
    fun onAuthIntentHandled() { _authIntent.value = null }

    fun onActiveBudgetDropdownIdChange(value: String?) { _activeBudgetDropdownId.value = value }
    fun onBudgetSearchQueryChange(value: String) { _budget_search_query.value = value }
    fun onBudgetNameChange(value: String) { _budget_name.value = value }
    fun onBudgetDescriptionChange(value: String) { _budget_description.value = value }
    fun onCreateBudgetAlertIsActiveChange(value: Boolean) { _create_budget_alert_isActive.value = value }
    fun onRenameBudgetAlertIsActiveChange(value: Boolean) { _rename_budget_alert_isActive.value = value }
    fun onDeleteBudgetAlertIsActiveChange(value: Boolean) { _delete_budget_alert_isActive.value = value }
    fun onSelectedBudgetChange(value: Budget?) { _selected_budget.value = value }
    fun onSheetLinkChange(value: String) { _sheets_link.value = value}



    // Budget Operations
    fun createNewBudget(name: String, details: String, sheetLink: String) {
        val newBudget = Budget(
            id = "budget_${UUID.randomUUID()}",
            name = name.uppercase(),
            info = "", //not needed anymore but left blank to keep compatibility
            details = details,
            sheetLink = sheetLink
        )
        _budgets.update { budgets -> budgets + newBudget }
        val notificationId = UUID.randomUUID().toString()

        addFeedNotification(
            message = "NEW BUDGET CREATED: ${name.uppercase()}",
            eventType = NotificationEventType.BUDGET,
            notificationId = notificationId
        )

        val cleanEmail = KindlyUtils.currentUserUid()

        if (cleanEmail.isNotBlank() && cleanEmail != "anonymous_user") {
            viewModelScope.launch {
                KindlyUtils.logActivity(
                    userId = cleanEmail,
                    title = "BUDGET_CREATED",
                    message = name.uppercase(),
                    type = NotificationEventType.BUDGET,
                    notificationId = notificationId
                )
            }
        }
    }

    suspend fun deleteBudget(id: String) = withContext(Dispatchers.IO) {
        val b = _budgets.value.find { it.id == id }
        val cleanEmail = KindlyUtils.currentUserUid()

        if (b != null &&
            cleanEmail.isNotBlank() &&
            cleanEmail != "anonymous_user"
        ) {
            try {
                SupabaseClient.client.postgrest
                    .from(DbTables.BUDGETS).delete {
                        filter {
                            eq("budget_id", id)
                            eq("user_id", cleanEmail)
                        }
                    }
            } catch (e: Exception) {
                Log.e(
                    "KindlyDB",
                    "Error deleting from ${DbTables.BUDGETS}: ${e.message}",
                    e
                )
                return@withContext
            }

            val notificationId = UUID.randomUUID().toString()

            withContext(Dispatchers.Main) {
                _budgets.update { budgets -> budgets - b }

                addFeedNotification(
                    message = "DELETED BUDGET: ${b.name}",
                    eventType = NotificationEventType.BUDGET,
                    notificationId = notificationId
                )
            }

            KindlyUtils.logActivity(
                userId = cleanEmail,
                title = "BUDGET_DELETED",
                message = b.name,
                type = NotificationEventType.BUDGET,
                notificationId = notificationId
            )
        }
    }

    suspend fun renameBudget(
        id: String,
        newName: String,
        newDetails: String
    ) = withContext(Dispatchers.IO) {

        val old = _budgets.value.find { it.id == id }
        val cleanEmail = KindlyUtils.currentUserUid()

        if (old != null &&
            cleanEmail.isNotBlank() &&
            cleanEmail != "anonymous_user"
        ) {
            val nowStr = Instant.now().toString()

            try {
                @Serializable
                data class BudgetUpdatePayload(
                    val name: String,
                    val description: String?,
                    @SerialName("updated_at")
                    val updatedAt: String
                )

                val payload = BudgetUpdatePayload(
                    name = newName,
                    description = newDetails.ifBlank { null },
                    updatedAt = nowStr
                )

                SupabaseClient.client.postgrest
                    .from(DbTables.BUDGETS).update(payload) {
                        filter {
                            eq("budget_id", id)
                            eq("user_id", cleanEmail)
                        }
                    }

            } catch (e: Exception) {
                Log.e(
                    "KindlyDB",
                    "Error updating ${DbTables.BUDGETS}: ${e.message}",
                    e
                )
                return@withContext
            }

            val notificationId = UUID.randomUUID().toString()
            withContext(Dispatchers.Main) {
                _budgets.update { budgets ->
                    budgets.map { budget ->
                        if (budget.id == id) {
                            budget.copy(
                                name = newName.uppercase(),
                                details = newDetails
                            )
                        } else {
                            budget
                        }
                    }
                }

                addFeedNotification(
                    message = "RENAMED BUDGET: ${old.name} TO ${newName.uppercase()}",
                    eventType = NotificationEventType.BUDGET,
                    notificationId = notificationId
                )
            }

            KindlyUtils.logActivity(
                userId = cleanEmail,
                title = "BUDGET_RENAMED",
                message = "${old.name} TO ${newName.uppercase()}",
                type = NotificationEventType.BUDGET,
                notificationId = notificationId
            )
        }
    }

    fun verifySheetOwnership(url: String, onResult: (Boolean, String?) -> Unit) {
        val fileId = extractFileIdFromUrl(url)
        if (fileId == null) {
            onResult(false, "Invalid Google Sheets URL format.")
            return
        }

        val credential = googleCredential
        if (credential == null) {
            onResult(false, "Google Drive permission not granted.")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val driveService = Drive.Builder(
                    NetHttpTransport(), //transport method
                    GsonFactory.getDefaultInstance(),
                    credential //authentication tokens
                ).setApplicationName("UniFunder").build()

                //get the file id and retrieve the email
                val file = driveService.files().get(fileId)
                    .setFields("owners(emailAddress)")
                    .execute()

                val ownerEmail = file.owners?.firstOrNull()?.emailAddress
                val isOwner = ownerEmail?.trim()?.equals(loggedInEmail.trim(), ignoreCase = true) == true

                withContext(Dispatchers.Main) {
                    if (isOwner) {
                        onResult(true, null)
                    } else {
                        onResult(false, "Ownership mismatch. Logged in as: $loggedInEmail. Owner: $ownerEmail")
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Drive API error", e)

                if (e is com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
                    withContext(Dispatchers.Main) {
                        _authIntent.value = e.intent
                        onResult(false, "Authentication required. Please authorize the app and try again.")
                    }
                    return@launch
                }

                val message = when {
                    e.message?.contains("403") == true -> "403 Forbidden: Ensure Google Drive API is enabled in Cloud Console and the permission checkbox was checked during sign-in."
                    e.message?.contains("404") == true -> "404 Not Found: The file ID does not exist or you don't have access."
                    else -> "Error verifying ownership: ${e.localizedMessage}"
                }
                withContext(Dispatchers.Main) {
                    onResult(false, message)
                }
            }
        }
    }

    private fun extractFileIdFromUrl(url: String): String? {
        val pattern = "/spreadsheets/d/([a-zA-Z0-9-_]+)".toRegex()
        return pattern.find(url)?.groupValues?.get(1)
    }

    private var _isPendingAiFromBudget = false

    fun askAiAboutProposal(mode: String, title: String, body: String, ngoName: String, documentUrl: String) {
        currentAiContextType = Statuses.Ai.CONTEXT_PROPOSAL
        loadAiContext(Statuses.Ai.CONTEXT_PROPOSAL)
        val promptText = when (mode.uppercase()) {
            "DRAFT" -> "Draft a comprehensive fundraising proposal for NGO $ngoName. Current Title: $title. Notes/Body: $body. Template link: $documentUrl"
            "REVIEW" -> "Review my draft proposal for $ngoName. Current Title: $title. Current Body: $body. Provide concrete, actionable improvement suggestions."
            "CRITERIA" -> "Check approval criteria for $ngoName (Description: $ngoName). Current Title: $title. Current Body: $body. Provide a checklist of likely missing items for NGO approval."
            else -> "Draft a comprehensive fundraising proposal for NGO $ngoName. Current Title: $title. Notes/Body: $body. Template link: $documentUrl"
        }
        onChatTextChange(promptText)
        navigateTo(Screen.AskAi)
    }

    fun askAiAboutBudget(budget: Budget) {
        currentAiContextType = Statuses.Ai.CONTEXT_BUDGET
        loadAiContext(Statuses.Ai.CONTEXT_BUDGET)
        val fileId = extractFileIdFromUrl(budget.sheetLink)

        if (fileId == null) {
            onChatTextChange("Hello Kindly AI! I'd like feedback on my budget: ${budget.name}. Unfortunately, I couldn't extract the data from the link: ${budget.sheetLink}")
            navigateTo(Screen.AskAi)
            return
        }

        // --- Simplified Credential Logic ---
        val emailToUse = loggedInEmail.trim()
        if (emailToUse.isBlank()) {
            onChatTextChange("Hello Kindly AI! Please provide feedback on my budget '${budget.name}' details: ${budget.details}. (Note: Please sign in to analyze your spreadsheet)")
            navigateTo(Screen.AskAi)
            return
        }

        // Always ensure we have a credential object with the correct name
        if (googleCredential == null || googleCredential?.selectedAccountName != emailToUse) {
            Log.d("MainViewModel", "Initializing Google credential for: [$emailToUse]")
            val newCred = GoogleAccountCredential.usingOAuth2(
                getApplication(),
                listOf(DriveScopes.DRIVE_METADATA_READONLY, "https://www.googleapis.com/auth/spreadsheets.readonly")
            )
            newCred.selectedAccountName = emailToUse
            googleCredential = newCred
        }

        val currentCredential = googleCredential!! // Guaranteed non-null by block above

        //if sheet exists, extract data
        _isAiLoading.value = true
        _isPendingAiFromBudget = true
        navigateTo(Screen.AskAi)

        viewModelScope.launch(Dispatchers.IO) {
            try {
                Log.d("MainViewModel", "Calling Sheets API with account: ${currentCredential.selectedAccountName}")
                val sheetsService = Sheets.Builder(
                    NetHttpTransport(),
                    GsonFactory.getDefaultInstance(),
                    currentCredential
                ).setApplicationName("Kindly").build()

                //limited range, but on a real application it would be increased
//                val response: ValueRange = sheetsService.spreadsheets().values()
//                    .get(fileId, "A1:J30")
//                    .execute()
//
//                val values = response.getValues()
//                val sheetData = if (values.isNullOrEmpty()) {
//                    "No data found in sheet."
//                } else {
//                    values.joinToString("\n") { row -> row.joinToString(" | ") }
//                }

                val sheetData = fetchSheetDataForAi(sheetsService, fileId)

                withContext(Dispatchers.Main) {
                    onChatTextChange(
                        "Hello Kindly AI! Here is my budget data from '${budget.name}' (${budget.details}). Please analyze it and give me feedback:\n\n$sheetData"
                    )
                    _isAiLoading.value = false
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Sheets API error", e)

                if (e is com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
                    Log.d("MainViewModel", "User action required for Sheets API")
                    _authIntent.value = e.intent
                    _isAiLoading.value = false
                    return@launch
                }

                val errorMessage = when {
                    e is com.google.api.client.googleapis.json.GoogleJsonResponseException -> {
                        "Google API Error: ${e.details?.message ?: e.statusCode}"
                    }
                    else -> e.localizedMessage ?: e.message ?: e.javaClass.simpleName
                }
                withContext(Dispatchers.Main) {
                    onChatTextChange(
                        "Hello Kindly AI! I'm linking my budget '${budget.name}' but had trouble reading the sheet directly ($errorMessage). Details: ${budget.details}. Link: ${budget.sheetLink}"
                    )
                    _isAiLoading.value = false
                }
            }
        }


    }


    fun fetchSheetDataForAi(sheetsService: Sheets, fileId: String): String {
        // 1. Fetch tab titles and visibility status
        val spreadsheet = sheetsService.spreadsheets()
            .get(fileId)
            .setFields("sheets.properties(title,hidden)")
            .execute()

        // 2. Filter out hidden tabs
        val visibleTabTitles = spreadsheet.sheets
            ?.filter { it.properties?.hidden != true }
            ?.mapNotNull { it.properties?.title }
            .orEmpty()

        if (visibleTabTitles.isEmpty()) {
            return "No visible tabs found in spreadsheet."
        }

        // 3. Batch fetch up to A1:AZ1000 for all visible tabs in one network call
        val ranges = visibleTabTitles.map { title ->
            "'${title.replace("'", "''")}'!$MAX_RANGE_PER_TAB"
        }

        val batchResponse = sheetsService.spreadsheets().values()
            .batchGet(fileId)
            .setRanges(ranges)
            .execute()

        val valueRanges = batchResponse.valueRanges.orEmpty()
        val output = StringBuilder()
        var currentChars = 0

        // 4. Parse each tab into one or more Markdown tables, respecting the character budget
        for ((index, valueRange) in valueRanges.withIndex()) {
            val tabName = visibleTabTitles.getOrNull(index) ?: "Sheet ${index + 1}"
            val rawRows = valueRange.getValues() ?: continue
            if (rawRows.isEmpty()) continue

            val formattedTabContent = formatTabWithMultipleTables(tabName, rawRows)
            if (formattedTabContent.isBlank()) continue

            val section = if (output.isEmpty()) formattedTabContent else "\n\n---\n\n$formattedTabContent"

            if (currentChars + section.length > MAX_TOTAL_CHARS) {
                val remainingSpace = MAX_TOTAL_CHARS - currentChars
                if (remainingSpace > 500) {
                    output.append(section.take(remainingSpace))
                }
                output.append("\n\n...[Data truncated to stay within AI context limits]...")
                break
            }

            output.append(section)
            currentChars += section.length
        }

        return output.toString().ifEmpty { "No data found in any visible tab." }
    }

    private fun formatTabWithMultipleTables(tabName: String, rawRows: List<List<Any>>): String {
        // Normalize grid to rectangular String matrix
        val maxCols = rawRows.maxOfOrNull { it.size } ?: return ""
        if (maxCols == 0) return ""

        val grid: List<List<String>> = rawRows.map { row ->
            List(maxCols) { colIdx ->
                row.getOrNull(colIdx)
                    ?.toString()
                    ?.replace("\n", " ")
                    ?.replace("|", "\\|")
                    ?.trim()
                    .orEmpty()
            }
        }

        // 1. Split vertically into blocks separated by completely blank rows
        val verticalBlocks = mutableListOf<List<List<String>>>()
        var currentBlock = mutableListOf<List<String>>()

        for (row in grid) {
            if (row.all { it.isEmpty() }) {
                if (currentBlock.isNotEmpty()) {
                    verticalBlocks.add(currentBlock)
                    currentBlock = mutableListOf()
                }
            } else {
                currentBlock.add(row)
            }
        }
        if (currentBlock.isNotEmpty()) verticalBlocks.add(currentBlock)

        // 2. Within each vertical block, split horizontally if 2+ consecutive blank columns separate side-by-side tables
        val detectedTables = mutableListOf<List<List<String>>>()
        for (block in verticalBlocks) {
            detectedTables.addAll(splitSideBySideTables(block))
        }

        if (detectedTables.isEmpty()) return ""

        // 3. Render each detected sub-table as its own Markdown table
        val sb = StringBuilder("### Tab: $tabName\n")
        detectedTables.forEachIndexed { tableIdx, tableRows ->
            if (detectedTables.size > 1) {
                sb.append("\n#### Table ${tableIdx + 1}\n")
            }
            sb.append(renderMarkdownTable(tableRows)).append("\n")
        }

        return sb.toString().trimEnd()
    }

    private fun splitSideBySideTables(block: List<List<String>>): List<List<List<String>>> {
        val numCols = block.first().size
        val emptyCol = BooleanArray(numCols) { col -> block.all { it[col].isEmpty() } }

        // Find column ranges separated by 2 or more consecutive empty columns
        val colRanges = mutableListOf<IntRange>()
        var startCol = -1
        var consecutiveEmpty = 0

        for (col in 0 until numCols) {
            if (emptyCol[col]) {
                consecutiveEmpty++
                if (consecutiveEmpty >= 1 && startCol != -1) {
                    colRanges.add(startCol..(col - consecutiveEmpty))
                    startCol = -1
                }
            } else {
                if (startCol == -1) startCol = col
                consecutiveEmpty = 0
            }
        }
        if (startCol != -1) {
            // Trim trailing empty columns at the far right
            var endCol = numCols - 1
            while (endCol >= startCol && emptyCol[endCol]) endCol--
            if (endCol >= startCol) colRanges.add(startCol..endCol)
        }

        return colRanges.mapNotNull { range ->
            val subTable = block.map { row -> row.slice(range) }
                .filter { row -> row.any { it.isNotEmpty() } } // Drop any leading/trailing blank rows in sub-table
            subTable.takeIf { it.isNotEmpty() }
        }
    }

    private fun renderMarkdownTable(rows: List<List<String>>): String {
        if (rows.isEmpty()) return ""
        // Trim any trailing all-empty columns specific to this sub-table
        val lastNonEmptyCol = rows.maxOf { row -> row.indexOfLast { it.isNotEmpty() } }
        if (lastNonEmptyCol < 0) return ""

        val trimmedRows = rows.map { it.take(lastNonEmptyCol + 1) }
        val colCount = trimmedRows.first().size

        val sb = StringBuilder()
        trimmedRows.forEachIndexed { rowIndex, row ->
            sb.append("| ").append(row.joinToString(" | ")).append(" |\n")
            if (rowIndex == 0) {
                val separator = List(colCount) { "---" }.joinToString(" | ")
                sb.append("| ").append(separator).append(" |\n")
            }
        }
        return sb.toString().trimEnd()
    }

    fun resetAiPromptIfPending() {
        if (_isPendingAiFromBudget) {
            onChatTextChange("")
            _isAiLoading.value = false
            _isPendingAiFromBudget = false
        }
    }

    var pendingAiSuggestion by mutableStateOf<String?>(null)

    fun applyAiSuggestion() {
        val lastAiMsg = _chatMessages.value.lastOrNull { !it.isUser }
        if (lastAiMsg != null) {
            pendingAiSuggestion = lastAiMsg.text
            _chatText.value = ""
            navigateBack()
        }
    }

    // AI Chat Operations
    fun sendChatMessage() {
        if (_chatText.value.isBlank()) return
        _isPendingAiFromBudget = false
        val promptText = _chatText.value.trim()

        //user's message
        val userMsg = ChatMessage(
            id = "msg_${UUID.randomUUID()}",
            text = promptText,
            isUser = true,
            senderName = if (loggedInDisplayName.isBlank()) "Kindly User" else loggedInDisplayName,
            initials = userInitials,
            timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM-dd HH:mm"))
        )
        _chatMessages.update { chat_msgs -> chat_msgs + userMsg }
        _chatText.value = ""
        _isAiLoading.value = true

        viewModelScope.launch {
            val userId = KindlyUtils.currentUserUid()
            val convId = currentAiConversationId ?: AiTranscriptRepository.ensureConversation(userId, currentAiContextType)
            currentAiConversationId = convId

            if (convId == null) {
                Log.e("KindlyDB", "ensureConversation returned null for context ${currentAiContextType}; continuing chat in memory.")
            } else {
                AiTranscriptRepository.appendMessage(convId, Statuses.Ai.SENDER_USER, promptText)
            }

            try {
                val historyForModel = _chatMessages.value.takeLast(21).dropLast(1)
                val aiResponse = GeminiService.getResponse(historyForModel, promptText)

                if (convId != null) {
                    AiTranscriptRepository.appendMessage(convId, Statuses.Ai.SENDER_AI, aiResponse)
                }

                val aiMsg = ChatMessage(
                    id = "msg_${UUID.randomUUID()}",
                    text = aiResponse,
                    isUser = false,
                    senderName = "Kindly AI",
                    initials = "AI",
                    timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM-dd HH:mm"))
                )
                _chatMessages.update { chat_msgs -> chat_msgs + aiMsg }
                _aiSnackbar.value = if (aiResponse.startsWith("AI is unavailable right now")) {
                    "AI offline — showing a saved suggestion"
                } else {
                    "Kindly AI replied — transcript saved"
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Gemini API call failed", e)
                _chatMessages.update { msgs -> msgs + ChatMessage(
                    id = "msg_${UUID.randomUUID()}",
                    text = "Sorry — I couldn't reach the AI service just now. Please try again in a minute.",
                    isUser = false,
                    senderName = "Kindly AI",
                    initials = "AI",
                    timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM-dd HH:mm"))
                ) }
                _aiSnackbar.value = "Couldn't reach the AI — please try again"
            } finally {
                _isAiLoading.value = false
            }
        }
    }

    @Serializable
    private data class SocialPostDto(
        @SerialName("post_id") val postId: String,
        @SerialName("user_id") val userId: String,
        @SerialName("ngo_id") val ngoId: String,
        @SerialName("platform") val platform: String,
        @SerialName("caption") val caption: String,
        @SerialName("poster_url") val posterUrl: String? = null,
        @SerialName("status") val status: String = "draft",
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("updated_at") val updatedAt: String? = null,
        @SerialName("posted_at") val postedAt: String? = null
    )

    val socialDrafts = mutableStateListOf<SocialDraft>()

    // Social media cloud synchronization state
    private val _socialSyncState = MutableStateFlow(
        SocialSyncState(
            status = SocialSyncStatus.IDLE
        )
    )
    val socialSyncState = _socialSyncState.asStateFlow()

    private fun epochMillisToIso(millis: Long): String =
        Instant.ofEpochMilli(millis).toString()

    private fun isoToEpochMillis(iso: String?): Long =
        try {
            if (iso.isNullOrBlank()) System.currentTimeMillis()
            else java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }

    // READ: Load all social posts for the current user directly from Supabase
    fun loadSocialDrafts() {
        val userId = KindlyUtils.currentUserUid()
        if (userId.isBlank() || userId == "anonymous_user") {
            socialDrafts.clear()
            _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.DISABLED)
            return
        }

        viewModelScope.launch {
            socialMutex.withLock {
                _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.SYNCING)
                try {
                    val remotePosts = KindlyModuleGateway.json.decodeFromString<List<SocialPostDto>>(
                        KindlyModuleGateway.call(userId, "social_list"))

                    val ngoLookup = ngos.associateBy { it.id }

                    val mapped = remotePosts.map { remote ->
                        val matchedNgo = ngoLookup[remote.ngoId]
                        SocialDraft(
                            id = remote.postId,
                            platform = remote.platform,
                            text = remote.caption,
                            isPosted = remote.status.equals("posted", ignoreCase = true),
                            ngoId = remote.ngoId,
                            ngoName = matchedNgo?.name ?: selectedNgo.name,
                            posterPath = posterPrefs.getString("poster_${userId}_${remote.postId}", "").orEmpty(),
                            createdAt = isoToEpochMillis(remote.createdAt),
                            updatedAt = isoToEpochMillis(remote.updatedAt),
                            postedAt = remote.postedAt?.let { isoToEpochMillis(it) }
                        )
                    }

                    withContext(Dispatchers.Main) {
                        if (isLoggedIn && loggedInEmail == userId) {
                            socialDrafts.clear()
                            socialDrafts.addAll(mapped)
                        }
                    }
                    _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.SYNCED)
                } catch (e: Exception) {
                    Log.e("SOCIAL", "Failed to load posts from Supabase", e)
                    _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.ERROR)
                }
            }
        }
    }

    // Helper: Upsert a single draft directly to Supabase
    private fun upsertSocialPostToSupabase(draft: SocialDraft, notifyPosted: Boolean = false) {
        val userId = KindlyUtils.currentUserUid()
        if (userId.isBlank() || userId == "anonymous_user") {
            _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.DISABLED)
            return
        }

        viewModelScope.launch {
            socialMutex.withLock {
                _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.SYNCING)
                try {
                    val createdIso = epochMillisToIso(draft.createdAt)
                    val updatedIso = epochMillisToIso(maxOf(draft.updatedAt, draft.createdAt))
                    val postedIso = draft.postedAt?.let { epochMillisToIso(maxOf(it, draft.createdAt)) }

                    val payload = SocialPostDto(
                        postId = draft.id,
                        userId = userId,
                        ngoId = draft.ngoId.ifBlank { selectedNgo.id },
                        platform = draft.platform.ifBlank { "INSTAGRAM" },
                        caption = draft.text,
                        posterUrl = null,
                        status = if (draft.isPosted) "posted" else "draft",
                        createdAt = createdIso,
                        updatedAt = updatedIso,
                        postedAt = postedIso
                    )

                    KindlyModuleGateway.call(userId, "social_save",
                        KindlyModuleGateway.json.encodeToJsonElement(payload).jsonObject)
                    if (notifyPosted && isLoggedIn && loggedInEmail == userId) {
                        addFeedNotification("SHARED A POST ON ${draft.platform.uppercase()}", NotificationEventType.SOCIAL_MEDIA)
                    }

                    _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.SYNCED)
                } catch (e: Exception) {
                    Log.e("SOCIAL", "Failed to upsert post ${draft.id} to Supabase", e)
                    databaseError(e)
                    _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.ERROR)
                    if (loggedInEmail == userId) loadSocialDrafts()
                }
            }
        }
    }

    // CREATE: Save a new social media draft directly to Supabase
    fun createSocialDraft(
        platform: String,
        text: String,
        ngoId: String,
        ngoName: String,
        posterPath: String = ""
    ): SocialDraft {
        val draft = SocialDraft(
            platform = platform,
            text = text,
            ngoId = ngoId,
            ngoName = ngoName,
            posterPath = posterPath,
            isPosted = false
        )

        posterPrefs.edit().putString("poster_${loggedInEmail}_${draft.id}", posterPath).apply()
        socialDrafts.add(0, draft)
        upsertSocialPostToSupabase(draft)

        return draft
    }

    // Compatibility with existing SocialMediaScreen
    fun createSocialPost(platform: String, text: String) {
        createSocialDraft(
            platform = platform,
            text = text,
            ngoId = selectedNgo.id,
            ngoName = selectedNgo.name
        )
    }

    // READ: Retrieve an individual draft from active state
    fun getSocialDraft(id: String): SocialDraft? {
        return socialDrafts.find { it.id == id }
    }

    // UPDATE: Edit caption and platform in Supabase
    fun updateSocialDraft(
        id: String,
        platform: String,
        text: String
    ) {
        val index = socialDrafts.indexOfFirst { it.id == id }
        if (index != -1) {
            val updated = socialDrafts[index].copy(
                platform = platform,
                text = text,
                updatedAt = System.currentTimeMillis()
            )
            socialDrafts[index] = updated
            upsertSocialPostToSupabase(updated)
        }
    }

    // UPDATE: Mark a draft as posted in Supabase
    fun markSocialDraftAsPosted(id: String) {
        val index = socialDrafts.indexOfFirst { it.id == id }
        if (index != -1) {
            val draft = socialDrafts[index]
            if (draft.isPosted) return

            val now = System.currentTimeMillis()
            val updated = draft.copy(
                isPosted = true,
                updatedAt = now,
                postedAt = now
            )
            socialDrafts[index] = updated
            upsertSocialPostToSupabase(updated, notifyPosted = true)
        }
    }

    // DELETE: Remove draft from Supabase and delete its local poster file
    fun deleteSocialDraft(id: String): Boolean {
        val draft = getSocialDraft(id) ?: return false
        val owner = loggedInEmail.trim().lowercase()
        if (!KindlyModuleGateway.isActive(owner)) return false

        socialDrafts.removeAll { it.id == id }

        viewModelScope.launch {
            socialMutex.withLock {
                _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.SYNCING)
                try {
                    KindlyModuleGateway.call(owner, "social_delete", buildJsonObject { put("post_id", id) })
                    posterPrefs.edit().remove("poster_${owner}_$id").apply()
                    if (draft.posterPath.isNotBlank()) {
                        try {
                            val folder = File(
                                getApplication<Application>().filesDir,
                                "social_posters"
                            ).canonicalFile

                            val poster = File(draft.posterPath).canonicalFile

                            if (poster.parentFile == folder && poster.exists()) {
                                poster.delete()
                            }
                        } catch (e: Exception) {
                            Log.e("SOCIAL", "Failed to delete poster file", e)
                        }
                    }
                    if (isLoggedIn && loggedInEmail == owner) {
                        addFeedNotification(
                            message = "SOCIAL POST DELETED\n" +
                                    "${draft.platform} post for ${draft.ngoName} " +
                                    "has been deleted.",
                            eventType = NotificationEventType.SOCIAL_MEDIA
                        )
                    }
                    _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.SYNCED)
                } catch (e: Exception) {
                    Log.e("SOCIAL", "Failed to delete post $id from Supabase", e)
                    databaseError(e)
                    _socialSyncState.value = SocialSyncState(status = SocialSyncStatus.ERROR)
                    if (loggedInEmail == owner) loadSocialDrafts()
                }
            }
        }

        return true
    }

    // Save fundraising poster permanently
    fun saveSocialPoster(bitmap: Bitmap): String? {
        var posterFile: File? = null

        return try {
            val folder = File(
                getApplication<Application>().filesDir,
                "social_posters"
            )

            if (!folder.exists() && !folder.mkdirs()) {
                return null
            }

            val file = File(
                folder,
                "poster_${UUID.randomUUID()}.png"
            )

            posterFile = file

            file.outputStream().use { output ->
                check(
                    bitmap.compress(
                        Bitmap.CompressFormat.PNG,
                        100,
                        output
                    )
                )
            }

            file.absolutePath
        } catch (e: Exception) {
            posterFile?.delete()
            Log.e("SOCIAL", "Failed to save poster", e)
            null
        }
    }

    // --- Supabase CRUD Operations ---

    // GoogleSheetObject / Budget CRUD helpers
    suspend fun insertGoogleSheet(sheet: GoogleSheetObject): GoogleSheetObject? = withContext(Dispatchers.IO) {
        val cleanEmail = KindlyUtils.currentUserUid()
        if (cleanEmail.isBlank() || cleanEmail == "anonymous_user") return@withContext null
        try {
            KindlyUtils.ensureUserRow(cleanEmail, loggedInDisplayName)
            val budgetId = UUID.randomUUID().toString()
            val nowStr = Instant.now().toString()
            val record = BudgetRecord(
                budgetId = budgetId,
                userId = cleanEmail,
                name = sheet.name,
                description = sheet.description?.ifBlank { null },
                spreadsheetUrl = sheet.sheetUrl.ifBlank { null },
                createdAt = nowStr,
                updatedAt = nowStr
            )
            SupabaseClient.client.postgrest.from(DbTables.BUDGETS).insert(record)
            sheet.copy(id = budgetId.hashCode().toLong().let { if (it < 0) -it else it })
        } catch (e: Exception) {
            Log.e("KindlyDB", "Error inserting into ${DbTables.BUDGETS}: ${e.message}", e)
            null
        }
    }

    suspend fun updateGoogleSheet(sheet: GoogleSheetObject): Boolean = withContext(Dispatchers.IO) {
        val cleanEmail = KindlyUtils.currentUserUid()
        if (cleanEmail.isBlank() || cleanEmail == "anonymous_user") return@withContext false
        try {
            @Serializable
            data class BudgetUpdate(
                val name: String,
                val description: String?,
                @SerialName("spreadsheet_url") val spreadsheetUrl: String?,
                @SerialName("updated_at") val updatedAt: String
            )
            val payload = BudgetUpdate(
                name = sheet.name,
                description = sheet.description?.ifBlank { null },
                spreadsheetUrl = sheet.sheetUrl.ifBlank { null },
                updatedAt = Instant.now().toString()
            )
            SupabaseClient.client.postgrest.from(DbTables.BUDGETS).update(payload) {
                filter {
                    eq("user_id", cleanEmail)
                }
            }
            true
        } catch (e: Exception) {
            Log.e("KindlyDB", "Error updating ${DbTables.BUDGETS}: ${e.message}", e)
            false
        }
    }

    suspend fun deleteGoogleSheet(id: Long): Boolean = withContext(Dispatchers.IO) {
        val cleanEmail = KindlyUtils.currentUserUid()
        if (cleanEmail.isBlank() || cleanEmail == "anonymous_user") return@withContext false
        try {
            SupabaseClient.client.postgrest.from(DbTables.BUDGETS).delete {
                filter {
                    eq("user_id", cleanEmail)
                }
            }
            true
        } catch (e: Exception) {
            Log.e("KindlyDB", "Error deleting from ${DbTables.BUDGETS}: ${e.message}", e)
            false
        }
    }

    // UserSheetAssociation CRUD (stubbed for compatibility)
    suspend fun associateUserWithSheet(association: UserSheetAssociation): Boolean = true

    suspend fun deleteAssociationBySheetId(sheetId: Long, userId: String): Boolean = true

    // create a new sheet record and associate it with the current user
    suspend fun createAndAssociateSheet(name: String, description: String, sheetUrl: String): Boolean = withContext(Dispatchers.IO) {
        val cleanEmail = KindlyUtils.currentUserUid()
        if (cleanEmail.isBlank() || cleanEmail == "anonymous_user") {
            Log.e("KindlyDB", "createAndAssociateSheet blocked: invalid user_id")
            return@withContext false
        }
        try {
            KindlyUtils.ensureUserRow(cleanEmail, loggedInDisplayName)
            val budgetId = UUID.randomUUID().toString()
            val nowStr = Instant.now().toString()
            val record = BudgetRecord(
                budgetId = budgetId,
                userId = cleanEmail,
                name = name,
                description = description.ifBlank { null },
                spreadsheetUrl = sheetUrl.ifBlank { null },
                createdAt = nowStr,
                updatedAt = nowStr
            )
            SupabaseClient.client.postgrest.from(DbTables.BUDGETS).insert(record)
            true
        } catch (e: Exception) {
            Log.e("KindlyDB", "Error inserting into ${DbTables.BUDGETS}: ${e.message}", e)
            false
        }
    }

    // fetches all budget sheets associated with the current user's email
    suspend fun fetchUserBudgetsFromSupabase(): Boolean = withContext(Dispatchers.IO) {
        val cleanEmail = KindlyUtils.currentUserUid()
        if (cleanEmail.isBlank() || cleanEmail == "anonymous_user") return@withContext false

        try {
            val records = SupabaseClient.client.postgrest.from(DbTables.BUDGETS)
                .select() {
                    filter {
                        eq("user_id", cleanEmail)
                    }
                }
                .decodeList<BudgetRecord>()

            val fetchedBudgets = records.map { b ->
                Budget(
                    id = b.budgetId,
                    name = b.name,
                    info = "Created: ${b.createdAt?.substringBefore("T") ?: ""}",
                    details = b.description ?: "",
                    sheetLink = b.spreadsheetUrl ?: ""
                )
            }

            _budgets.value = fetchedBudgets
            true
        } catch (e: Exception) {
            Log.e("KindlyDB", "Error fetching from ${DbTables.BUDGETS}: ${e.message}", e)
            false
        }
    }
    init {
        loadLoginState()
    }
}
