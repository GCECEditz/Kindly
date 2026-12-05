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
    private const val TAG = "DonationRepository"

    suspend fun insertPendingDonation(
        donorId: String,
        ngoId: String,
        amount: Double,
        paymentMethod: String,
        personalMessage: String?,
        donorDisplayName: String?
    ): String? = withContext(Dispatchers.IO) {
        try {
            val donationId = UUID.randomUUID().toString()
            val now = Instant.now()
            val expiresAt = now.plus(7, ChronoUnit.DAYS).toString()
            val nowStr = now.toString()

            val cleanMessage = if (personalMessage.isNullOrBlank()) null else personalMessage.trim()
            val cleanDisplayName = if (donorDisplayName.isNullOrBlank()) null else donorDisplayName.trim()

            val pendingDonation = Donation(
                donationId = donationId,
                donorId = donorId,
                ngoId = ngoId,
                amount = amount,
                personalMessage = cleanMessage,
                paymentMethod = paymentMethod,
                donorDisplayName = cleanDisplayName,
                status = Statuses.Donation.PENDING,
                platformFee = null,
                ngoShare = null,
                expiresAt = expiresAt,
                createdAt = nowStr,
                updatedAt = nowStr
            )

            SupabaseClient.client.postgrest.from("DONATIONS").insert(pendingDonation)
            donationId
        } catch (e: Exception) {
            Log.e(TAG, "insertPendingDonation error", e)
            null
        }
    }

    suspend fun getMyDonations(donorId: String): List<Donation> = withContext(Dispatchers.IO) {
        try {
            val donations = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("donor_id", donorId)
                    }
                }
                .decodeList<Donation>()
                .sortedByDescending { it.createdAt ?: "" }
            donations
        } catch (e: Exception) {
            Log.e(TAG, "getMyDonations error", e)
            emptyList()
        }
    }

    suspend fun getDonationById(id: String): Donation? = withContext(Dispatchers.IO) {
        try {
            val donations = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("donation_id", id)
                    }
                }
                .decodeList<Donation>()
            donations.firstOrNull()
        } catch (e: Exception) {
            Log.e(TAG, "getDonationById error", e)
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

            @Serializable
            data class UpdatePayload(
                val amount: Double,
                @SerialName("payment_method") val paymentMethod: String,
                @SerialName("personal_message") val personalMessage: String?,
                @SerialName("donor_display_name") val donorDisplayName: String?,
                @SerialName("updated_at") val updatedAt: String
            )

            val payload = UpdatePayload(
                amount = amount,
                paymentMethod = paymentMethod,
                personalMessage = cleanMessage,
                donorDisplayName = cleanDisplayName,
                updatedAt = nowStr
            )

            SupabaseClient.client.postgrest.from("DONATIONS").update(payload) {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "updateEditableFields error", e)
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
            SupabaseClient.client.postgrest.from("DONATIONS").update(payload) {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "updateDonationStatus error", e)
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

            SupabaseClient.client.postgrest.from("DONATIONS").update(payload) {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "confirmDonation error", e)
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

            SupabaseClient.client.postgrest.from("DONATIONS").delete {
                filter {
                    eq("donation_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "deleteDonation error", e)
            false
        }
    }

    suspend fun insertPaymentTransaction(txn: PaymentTransaction): Boolean = withContext(Dispatchers.IO) {
        try {
            SupabaseClient.client.postgrest.from("PAYMENT_TRANSACTIONS").insert(txn)
            true
        } catch (e: Exception) {
            Log.e(TAG, "insertPaymentTransaction error", e)
            false
        }
    }

    suspend fun sumConfirmedByDonor(donorId: String): Double = withContext(Dispatchers.IO) {
        try {
            val confirmed = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("donor_id", donorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.sumOf { it.amount }
        } catch (e: Exception) {
            Log.e(TAG, "sumConfirmedByDonor error", e)
            0.0
        }
    }

    suspend fun countConfirmedByDonor(donorId: String): Int = withContext(Dispatchers.IO) {
        try {
            val confirmed = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("donor_id", donorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.size
        } catch (e: Exception) {
            Log.e(TAG, "countConfirmedByDonor error", e)
            0
        }
    }

    suspend fun sumConfirmedByNgo(ngoId: String): Double = withContext(Dispatchers.IO) {
        try {
            val confirmed = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("ngo_id", ngoId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.sumOf { it.amount }
        } catch (e: Exception) {
            Log.e(TAG, "sumConfirmedByNgo error", e)
            0.0
        }
    }

    suspend fun listCampaigns(userId: String): List<DonationCampaignItem> = withContext(Dispatchers.IO) {
        try {
            val proposalsNgos = ProposalRepository.getMyProposals(userId)
            val ngoMap = proposalsNgos.associateBy({ it.proposal.ngoId }, { it.ngoName })

            // Read existing "FundraisingProgress" table carries a current-user filter
            val progressList = try {
                SupabaseClient.client.postgrest["FundraisingProgress"]
                    .select() {
                        filter {
                            eq("user_id", userId)
                        }
                    }
                    .decodeList<FundraisingProgress>()
            } catch (e: Exception) {
                emptyList()
            }

            val progressByNgo = progressList.associateBy { it.ngo_id }

            // Default list of NGOs if none in DB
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
                // TODO: add campaign_title column to FundraisingProgress table in Supabase schema for dedicated campaign title storage
                DonationCampaignItem(
                    ngoId = ngoId,
                    ngoName = ngoName,
                    title = ngoName, // Showing NGO name as campaign title per dictionary gap rule
                    raisedAmount = prog?.raised_amount ?: 0.0,
                    goalAmount = prog?.goal_amount ?: 500.0,
                    qrContent = prog?.qr_content ?: "https://kindly.org/donate/$ngoId"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "listCampaigns error", e)
            emptyList()
        }
    }

    suspend fun expireStalePending(donorId: String): Int = withContext(Dispatchers.IO) {
        try {
            val nowStr = Instant.now().toString()
            val pendingList = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("donor_id", donorId)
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
            Log.e(TAG, "expireStalePending error", e)
            0
        }
    }

    suspend fun recomputeNgoTotals(donorId: String): List<NgoTotal> = withContext(Dispatchers.IO) {
        // TODO(schema sync): per-user raised rows were a UniFunder-era design — raise "should the raised total be global per NGO instead" with the QR/Progress module owner (Khor Kian Long) and the database owner (Neoh Wei Ern) at the next sync.
        // TODO: FUNDRAISING_PROGRESS write is shared with the Progress module owner
        try {
            val confirmedDonations = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("donor_id", donorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()

            val proposalsNgos = ProposalRepository.getMyProposals(donorId)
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

                // Idempotent UPDATE on user's own FundraisingProgress row for that NGO
                try {
                    @Serializable
                    data class UpdateProgress(
                        @SerialName("raised_amount") val raisedAmount: Double
                    )

                    val existingProgress = SupabaseClient.client.postgrest["FundraisingProgress"]
                        .select() {
                            filter {
                                eq("user_id", donorId)
                                eq("ngo_id", ngoId)
                            }
                        }
                        .decodeList<FundraisingProgress>()

                    if (existingProgress.isNotEmpty()) {
                        SupabaseClient.client.postgrest["FundraisingProgress"].update(UpdateProgress(confirmedSum)) {
                            filter {
                                eq("user_id", donorId)
                                eq("ngo_id", ngoId)
                            }
                        }
                    } else {
                        val newProgress = FundraisingProgress(
                            user_id = donorId,
                            ngo_id = ngoId,
                            raised_amount = confirmedSum,
                            goal_amount = 500.0,
                            qr_content = "https://kindly.org/donate/$ngoId"
                        )
                        SupabaseClient.client.postgrest["FundraisingProgress"].insert(newProgress)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error updating FundraisingProgress for NGO $ngoId", e)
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
            Log.e(TAG, "recomputeNgoTotals error", e)
            emptyList()
        }
    }

    suspend fun countDistinctConfirmedNgos(donorId: String): Int = withContext(Dispatchers.IO) {
        // NGO'S SUPPORTED: distinct ngo_id values across user's confirmed donations
        try {
            val confirmed = SupabaseClient.client.postgrest.from("DONATIONS")
                .select() {
                    filter {
                        eq("donor_id", donorId)
                        eq("status", Statuses.Donation.CONFIRMED)
                    }
                }
                .decodeList<Donation>()
            confirmed.map { it.ngoId }.distinct().size
        } catch (e: Exception) {
            Log.e(TAG, "countDistinctConfirmedNgos error", e)
            0
        }
    }
}
