package com.example.data

import android.util.Log
import com.example.SupabaseClient
import com.example.model.FundraisingProgress
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

data class DonationCampaignItem(
    val ngoId: String,
    val ngoName: String,
    val title: String,
    val raisedAmount: Double,
    val goalAmount: Double,
    val qrContent: String
)

data class NgoTotal(
    val ngoId: String,
    val ngoName: String,
    val confirmedSum: Double,
    val fee: Double,
    val toNgo: Double
)

object DonationRepository {
    private const val TAG = "KindlyDB"

    suspend fun insertPendingDonation(
        donorId: String,
        ngoId: String,
        amount: Double,
        paymentMethod: String,
        personalMessage: String?,
        donorDisplayName: String?
    ): String? = withContext(Dispatchers.IO) {
        val cleanDonorId = donorId.trim().lowercase()
        if (cleanDonorId.isBlank() || cleanDonorId == "anonymous_user") {
            Log.e(TAG, "insertPendingDonation blocked: invalid donor_id [$donorId]")
            return@withContext null
        }
        try {
            KindlyUtils.ensureUserRow(cleanDonorId)
            val donationId = UUID.randomUUID().toString()
            val now = Instant.now()
            val expiresAt = now.plus(7, ChronoUnit.DAYS).toString()
            val nowStr = now.toString()

            val cleanMessage = if (personalMessage.isNullOrBlank()) null else personalMessage.trim()
            val cleanDisplayName = if (donorDisplayName.isNullOrBlank()) null else donorDisplayName.trim()
            val split = KindlyUtils.splitFees(amount)

            val pendingDonation = Donation(
                donationId = donationId,
                donorId = cleanDonorId,
                ngoId = ngoId,
                amount = amount,
                personalMessage = cleanMessage,
                paymentMethod = paymentMethod,
                donorDisplayName = cleanDisplayName,
                status = Statuses.Donation.PENDING,
                platformFee = split.platformFee,
                ngoShare = split.ngoShare,
                expiresAt = expiresAt,
                createdAt = nowStr,
                updatedAt = nowStr
            )

            SupabaseClient.client.postgrest.from(DbTables.DONATIONS).insert(pendingDonation)
            donationId
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting into ${DbTables.DONATIONS}: ${e.message}", e)
            null
        }
    }

    suspend fun getMyDonations(donorId: String): List<Donation> = withContext(Dispatchers.IO) {
        val cleanDonorId = donorId.trim().lowercase()
        if (cleanDonorId.isBlank() || cleanDonorId == "anonymous_user") return@withContext emptyList()
        try {
            val donations = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("donor_id", cleanDonorId)
                    }
                }
                .decodeList<Donation>()
                .sortedByDescending { it.createdAt ?: "" }
            donations
        } catch (e: Exception) {
            Log.e(TAG, "Error selecting from ${DbTables.DONATIONS}: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun getDonationById(id: String): Donation? = withContext(Dispatchers.IO) {
        try {
            val donations = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("donation_id", id)
                    }
                }
                .decodeList<Donation>()
            donations.firstOrNull()
        } catch (e: Exception) {
            Log.e(TAG, "Error selecting from ${DbTables.DONATIONS}: ${e.message}", e)
            null
        }
    }

    suspend fun updateEditableFields(
        id: String,
        amount: Double,
        paymentMethod: String,
        personalMessage: String?,
        donorDisplayName: String?
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val existing = getDonationById(id) ?: return@withContext false
            if (existing.status != Statuses.Donation.PENDING) {
                Log.w(TAG, "Cannot update donation $id: status is ${existing.status}")
                return@withContext false
            }

            val nowStr = Instant.now().toString()
            val cleanMessage = if (personalMessage.isNullOrBlank()) null else personalMessage.trim()
            val cleanDisplayName = if (donorDisplayName.isNullOrBlank()) null else donorDisplayName.trim()
            val split = KindlyUtils.splitFees(amount)

            @Serializable
            data class UpdatePayload(
                val amount: Double,
                @SerialName("payment_method") val paymentMethod: String,
                @SerialName("personal_message") val personalMessage: String?,
                @SerialName("donor_display_name") val donorDisplayName: String?,
                @SerialName("platform_fee") val platformFee: Double,
                @SerialName("ngo_share") val ngoShare: Double,
                @SerialName("updated_at") val updatedAt: String
            )

            val payload = UpdatePayload(
                amount = amount,
                paymentMethod = paymentMethod,
                personalMessage = cleanMessage,
                donorDisplayName = cleanDisplayName,
                platformFee = split.platformFee,
                ngoShare = split.ngoShare,
                updatedAt = nowStr
            )

            SupabaseClient.client.postgrest.from(DbTables.DONATIONS).update(payload) {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error updating ${DbTables.DONATIONS}: ${e.message}", e)
            false
        }
    }

    suspend fun updateDonationStatus(id: String, status: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val nowStr = Instant.now().toString()

            @Serializable
            data class StatusPayload(
                val status: String,
                @SerialName("updated_at") val updatedAt: String
            )

            val payload = StatusPayload(status = status, updatedAt = nowStr)
            SupabaseClient.client.postgrest.from(DbTables.DONATIONS).update(payload) {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error updating status on ${DbTables.DONATIONS}: ${e.message}", e)
            false
        }
    }

    suspend fun confirmDonation(
        id: String,
        platformFee: Double,
        ngoShare: Double
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val nowStr = Instant.now().toString()

            @Serializable
            data class ConfirmPayload(
                val status: String,
                @SerialName("platform_fee") val platformFee: Double,
                @SerialName("ngo_share") val ngoShare: Double,
                @SerialName("updated_at") val updatedAt: String
            )

            val payload = ConfirmPayload(
                status = Statuses.Donation.CONFIRMED,
                platformFee = platformFee,
                ngoShare = ngoShare,
                updatedAt = nowStr
            )

            SupabaseClient.client.postgrest.from(DbTables.DONATIONS).update(payload) {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error confirming donation in ${DbTables.DONATIONS}: ${e.message}", e)
            false
        }
    }

    suspend fun deleteDonation(id: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val existing = getDonationById(id) ?: return@withContext false
            val deletableStatuses = setOf(
                Statuses.Donation.FAILED,
                Statuses.Donation.RETRACTED,
                Statuses.Donation.EXPIRED,
                Statuses.Donation.REFUNDED,
                Statuses.Donation.VOIDED
            )
            if (existing.status !in deletableStatuses) {
                Log.w(TAG, "Cannot delete donation $id: status is ${existing.status}")
                return@withContext false
            }

            SupabaseClient.client.postgrest.from(DbTables.DONATIONS).delete {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting from ${DbTables.DONATIONS}: ${e.message}", e)
            false
        }
    }

    suspend fun insertPaymentTransaction(txn: PaymentTransaction): Boolean = withContext(Dispatchers.IO) {
        try {
            SupabaseClient.client.postgrest.from(DbTables.PAYMENT_TRANSACTIONS).insert(txn)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting into ${DbTables.PAYMENT_TRANSACTIONS}: ${e.message}", e)
            false
        }
    }

    suspend fun sumConfirmedByDonor(donorId: String): Double = withContext(Dispatchers.IO) {
        val cleanDonorId = donorId.trim().lowercase()
        if (cleanDonorId.isBlank() || cleanDonorId == "anonymous_user") return@withContext 0.0
        try {
            val confirmed = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("donor_id", cleanDonorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.sumOf { it.amount }
        } catch (e: Exception) {
            Log.e(TAG, "Error selecting from ${DbTables.DONATIONS}: ${e.message}", e)
            0.0
        }
    }

    suspend fun countConfirmedByDonor(donorId: String): Int = withContext(Dispatchers.IO) {
        val cleanDonorId = donorId.trim().lowercase()
        if (cleanDonorId.isBlank() || cleanDonorId == "anonymous_user") return@withContext 0
        try {
            val confirmed = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("donor_id", cleanDonorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.size
        } catch (e: Exception) {
            Log.e(TAG, "Error counting from ${DbTables.DONATIONS}: ${e.message}", e)
            0
        }
    }

    suspend fun sumConfirmedByNgo(ngoId: String): Double = withContext(Dispatchers.IO) {
        try {
            val confirmed = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("ngo_id", ngoId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.sumOf { it.amount }
        } catch (e: Exception) {
            Log.e(TAG, "Error calculating sum by NGO from ${DbTables.DONATIONS}: ${e.message}", e)
            0.0
        }
    }

    suspend fun listCampaigns(userId: String): List<DonationCampaignItem> = withContext(Dispatchers.IO) {
        val cleanUserId = userId.trim().lowercase()
        if (cleanUserId.isBlank() || cleanUserId == "anonymous_user") return@withContext emptyList()
        try {
            val proposalsNgos = ProposalRepository.getMyProposals(cleanUserId)
            val ngoMap = proposalsNgos.associateBy({ it.proposal.ngoId }, { it.ngoName })

            val progressList = try {
                SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS)
                    .select() {
                        filter {
                            eq("created_by", cleanUserId)
                        }
                    }
                    .decodeList<FundraisingProgress>()
            } catch (e: Exception) {
                Log.e(TAG, "Error selecting from ${DbTables.FUNDRAISING_PROGRESS}: ${e.message}", e)
                emptyList()
            }

            val progressByNgo = progressList.associateBy { it.ngoId }
            val defaultNgoIds = listOf("mt_miriam", "habitat", "kawan", "st_nicholas", "wcc")
            val allNgoIds = (ngoMap.keys + progressByNgo.keys + defaultNgoIds).distinct()

            allNgoIds.map { ngoId ->
                val ngoName = ngoMap[ngoId] ?: when(ngoId) {
                    "mt_miriam" -> "Mount Miriam Cancer Hospital"
                    "habitat" -> "The Habitat Foundation"
                    "kawan" -> "Kawan"
                    "st_nicholas" -> "St. Nicholas Home, Penang"
                    "wcc" -> "Women's Centre for Change (WCC) Penang"
                    else -> ngoId
                }
                val prog = progressByNgo[ngoId]
                DonationCampaignItem(
                    ngoId = ngoId,
                    ngoName = ngoName,
                    title = ngoName,
                    raisedAmount = prog?.startingAmount ?: sumConfirmedByNgo(ngoId),
                    goalAmount = prog?.goalAmount ?: 500.0,
                    qrContent = prog?.donationChannelUrl ?: "https://kindly.org/donate/$ngoId"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in listCampaigns: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun expireStalePending(donorId: String): Int = withContext(Dispatchers.IO) {
        val cleanDonorId = donorId.trim().lowercase()
        if (cleanDonorId.isBlank() || cleanDonorId == "anonymous_user") return@withContext 0
        try {
            val nowStr = Instant.now().toString()
            val pendingList = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("donor_id", cleanDonorId)
                        eq("status", Statuses.Donation.PENDING)
                    }
                }
                .decodeList<Donation>()

            val staleList = pendingList.filter { donation ->
                val exp = donation.expiresAt ?: ""
                exp.isNotBlank() && exp < nowStr
            }

            var count = 0
            for (stale in staleList) {
                val updated = updateDonationStatus(stale.donationId, Statuses.Donation.EXPIRED)
                if (updated) count++
            }
            count
        } catch (e: Exception) {
            Log.e(TAG, "Error expiring stale pending in ${DbTables.DONATIONS}: ${e.message}", e)
            0
        }
    }

    suspend fun recomputeNgoTotals(donorId: String): List<NgoTotal> = withContext(Dispatchers.IO) {
        val cleanDonorId = donorId.trim().lowercase()
        if (cleanDonorId.isBlank() || cleanDonorId == "anonymous_user") return@withContext emptyList()
        try {
            KindlyUtils.ensureUserRow(cleanDonorId)
            val confirmedDonations = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("donor_id", cleanDonorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()

            val proposalsNgos = ProposalRepository.getMyProposals(cleanDonorId)
            val ngoNameMap = proposalsNgos.associateBy({ it.proposal.ngoId }, { it.ngoName }).toMutableMap()

            val defaultNgos = mapOf(
                "mt_miriam" to "Mount Miriam Cancer Hospital",
                "habitat" to "The Habitat Foundation",
                "kawan" to "Kawan",
                "st_nicholas" to "St. Nicholas Home, Penang",
                "wcc" to "Women's Centre for Change (WCC) Penang"
            )
            defaultNgos.forEach { (id, name) ->
                if (!ngoNameMap.containsKey(id)) ngoNameMap[id] = name
            }

            val grouped = confirmedDonations.groupBy { it.ngoId }
            val result = mutableListOf<NgoTotal>()

            for ((ngoId, list) in grouped) {
                val confirmedSum = list.sumOf { it.amount }
                val ngoName = ngoNameMap[ngoId] ?: ngoId
                val split = KindlyUtils.splitFees(confirmedSum)

                try {
                    @Serializable
                    data class UpdateProgress(
                        @SerialName("starting_amount") val startingAmount: Double,
                        @SerialName("updated_at") val updatedAt: String
                    )

                    val existingProgress = SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS)
                        .select() {
                            filter {
                                eq("created_by", cleanDonorId)
                                eq("ngo_id", ngoId)
                            }
                        }
                        .decodeList<FundraisingProgress>()

                    val nowStr = Instant.now().toString()
                    if (existingProgress.isNotEmpty()) {
                        SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS).update(UpdateProgress(confirmedSum, nowStr)) {
                            filter {
                                eq("created_by", cleanDonorId)
                                eq("ngo_id", ngoId)
                            }
                        }
                    } else {
                        val newProgress = FundraisingProgress(
                            progressId = UUID.randomUUID().toString(),
                            ngoId = ngoId,
                            createdBy = cleanDonorId,
                            startingAmount = confirmedSum,
                            goalAmount = 500.0,
                            donationChannelUrl = "https://kindly.org/donate/$ngoId",
                            createdAt = nowStr,
                            updatedAt = nowStr
                        )
                        SupabaseClient.client.postgrest.from(DbTables.FUNDRAISING_PROGRESS).insert(newProgress)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error updating ${DbTables.FUNDRAISING_PROGRESS} for NGO $ngoId: ${e.message}", e)
                }

                result.add(
                    NgoTotal(
                        ngoId = ngoId,
                        ngoName = ngoName,
                        confirmedSum = confirmedSum,
                        fee = split.platformFee,
                        toNgo = split.ngoShare
                    )
                )
            }

            result
        } catch (e: Exception) {
            Log.e(TAG, "Error in recomputeNgoTotals: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun countDistinctConfirmedNgos(donorId: String): Int = withContext(Dispatchers.IO) {
        val cleanDonorId = donorId.trim().lowercase()
        if (cleanDonorId.isBlank() || cleanDonorId == "anonymous_user") return@withContext 0
        try {
            val confirmed = SupabaseClient.client.postgrest.from(DbTables.DONATIONS)
                .select() {
                    filter {
                        eq("donor_id", cleanDonorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.map { it.ngoId }.distinct().size
        } catch (e: Exception) {
            Log.e(TAG, "Error counting distinct NGOs from ${DbTables.DONATIONS}: ${e.message}", e)
            0
        }
    }
}
