package com.example.data

import android.util.Log
import com.example.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID

data class ProposalWithNgo(
    val proposal: Proposal,
    val ngoName: String,
    val ngoInitials: String,
    val ngoContactEmail: String,
    val ngoTemplateUrl: String
)

@Serializable
data class NgoRecord(
    @SerialName("ngo_id") val ngoId: String? = null,
    val id: String? = null,
    val name: String,
    val email: String,
    @SerialName("doc_template_url") val docTemplateUrl: String? = null,
    val initials: String? = null
)

object ProposalRepository {

    private val fallbackNgos = listOf(
        NgoRecord(
            id = "mt_miriam",
            name = "Mount Miriam Cancer Hospital",
            email = "fundraising@mountmiriam.com",
            docTemplateUrl = "https://docs.google.com/document/d/1LeLGtoNpPN26ljF8cv7iRGjnhNJTW8iXs2NI4sFI6mU/copy",
            initials = "MM"
        ),
        NgoRecord(
            id = "habitat",
            name = "The Habitat Foundation",
            email = "info@habitatfoundation.org.my",
            docTemplateUrl = "https://docs.google.com/document/d/1iBrvuj032V2WNTEzO1pwCqlmucCoigVSo7k4ZfPdVuA/copy",
            initials = "HF"
        ),
        NgoRecord(
            id = "kawan",
            name = "Kawan",
            email = "contact@kawanngo.org",
            docTemplateUrl = "https://docs.google.com/document/d/17_Tc1j1k_rXmmewOeUSfPwMx6zqaRSZhRob4mTcjsEk/copy",
            initials = "KW"
        ),
        NgoRecord(
            id = "st_nicholas",
            name = "St. Nicholas Home, Penang",
            email = "info@stnicholashome.org.my",
            docTemplateUrl = "https://docs.google.com/document/d/1KX2d1gN6C25kSn_jUz5xodyyQ2-zBrC0L6wFR_V2IMc/copy",
            initials = "SN"
        ),
        NgoRecord(
            id = "wcc",
            name = "Women's Centre for Change (WCC) Penang",
            email = "support@wccpenang.org",
            docTemplateUrl = "https://docs.google.com/document/d/1eAp7xxN1fpHmVg-VQbFai5AwFCfZ_sc93ciIf6Vh534/copy",
            initials = "WC"
        )
    )

    private suspend fun fetchNgosMap(): Map<String, NgoRecord> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<String, NgoRecord>()
        for (ngo in fallbackNgos) {
            val key = ngo.id ?: ngo.ngoId ?: ""
            if (key.isNotBlank()) map[key] = ngo
        }
        try {
            val remoteNgos = SupabaseClient.client.postgrest.from("NGOS").select().decodeList<NgoRecord>()
            for (ngo in remoteNgos) {
                val key = ngo.id ?: ngo.ngoId ?: ""
                if (key.isNotBlank()) map[key] = ngo
            }
        } catch (e: Exception) {
            Log.d("ProposalRepository", "Using fallback NGOs: ${e.message}")
        }
        map
    }

    private fun deriveInitials(name: String): String {
        val words = name.trim().split("\\s+".toRegex())
        return when {
            words.isEmpty() -> "NG"
            words.size == 1 -> words[0].take(2).uppercase()
            else -> "${words[0].take(1)}${words[1].take(1)}".uppercase()
        }
    }

    suspend fun getMyProposals(userId: String): List<ProposalWithNgo> = withContext(Dispatchers.IO) {
        try {
            val proposals = SupabaseClient.client.postgrest.from("PROPOSALS")
                .select() {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeList<Proposal>()
                .sortedByDescending { it.updatedAt ?: it.createdAt ?: "" }

            val ngosMap = fetchNgosMap()

            proposals.map { p ->
                val ngo = ngosMap[p.ngoId]
                val ngoName = ngo?.name ?: p.ngoId
                val ngoInitials = ngo?.initials ?: deriveInitials(ngoName)
                val ngoContactEmail = ngo?.email ?: ""
                val ngoTemplateUrl = ngo?.docTemplateUrl ?: ""
                ProposalWithNgo(
                    proposal = p,
                    ngoName = ngoName,
                    ngoInitials = ngoInitials,
                    ngoContactEmail = ngoContactEmail,
                    ngoTemplateUrl = ngoTemplateUrl
                )
            }
        } catch (e: Exception) {
            Log.e("ProposalRepository", "getMyProposals error", e)
            emptyList()
        }
    }

    suspend fun getProposalById(id: String): ProposalWithNgo? = withContext(Dispatchers.IO) {
        try {
            val proposals = SupabaseClient.client.postgrest.from("PROPOSALS")
                .select() {
                    filter {
                        eq("proposal_id", id)
                    }
                }
                .decodeList<Proposal>()

            val p = proposals.firstOrNull() ?: return@withContext null
            val ngosMap = fetchNgosMap()
            val ngo = ngosMap[p.ngoId]
            val ngoName = ngo?.name ?: p.ngoId
            val ngoInitials = ngo?.initials ?: deriveInitials(ngoName)
            val ngoContactEmail = ngo?.email ?: ""
            val ngoTemplateUrl = ngo?.docTemplateUrl ?: ""

            ProposalWithNgo(
                proposal = p,
                ngoName = ngoName,
                ngoInitials = ngoInitials,
                ngoContactEmail = ngoContactEmail,
                ngoTemplateUrl = ngoTemplateUrl
            )
        } catch (e: Exception) {
            Log.e("ProposalRepository", "getProposalById error", e)
            null
        }
    }

    suspend fun getNgoById(ngoId: String): ProposalWithNgo? = withContext(Dispatchers.IO) {
        try {
            val ngosMap = fetchNgosMap()
            val ngo = ngosMap[ngoId] ?: return@withContext null
            val ngoName = ngo.name
            val ngoInitials = ngo.initials ?: deriveInitials(ngoName)
            val ngoContactEmail = ngo.email
            val ngoTemplateUrl = ngo.docTemplateUrl ?: ""

            val blankProposal = Proposal(
                proposalId = "",
                userId = "",
                ngoId = ngoId,
                title = "",
                body = "",
                documentUrl = ngoTemplateUrl,
                status = Statuses.Proposal.DRAFT,
                createdAt = null,
                updatedAt = null,
                sentAt = null
            )

            ProposalWithNgo(
                proposal = blankProposal,
                ngoName = ngoName,
                ngoInitials = ngoInitials,
                ngoContactEmail = ngoContactEmail,
                ngoTemplateUrl = ngoTemplateUrl
            )
        } catch (e: Exception) {
            Log.e("ProposalRepository", "getNgoById error", e)
            null
        }
    }

    suspend fun insertProposal(
        userId: String,
        ngoId: String,
        title: String,
        body: String,
        documentUrl: String?
    ): String? = withContext(Dispatchers.IO) {
        try {
            val proposalId = UUID.randomUUID().toString()
            val now = Instant.now().toString()
            val cleanDocUrl = if (documentUrl.isNullOrBlank()) null else documentUrl.trim()

            val newProposal = Proposal(
                proposalId = proposalId,
                userId = userId,
                ngoId = ngoId,
                title = title.trim(),
                body = body.trim(),
                documentUrl = cleanDocUrl,
                status = Statuses.Proposal.DRAFT,
                createdAt = now,
                updatedAt = now,
                sentAt = null
            )

            SupabaseClient.client.postgrest.from("PROPOSALS").insert(newProposal)
            proposalId
        } catch (e: Exception) {
            Log.e("ProposalRepository", "insertProposal error", e)
            null
        }
    }

    suspend fun updateProposalContent(
        id: String,
        title: String,
        body: String,
        documentUrl: String?
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val now = Instant.now().toString()
            val cleanDocUrl = if (documentUrl.isNullOrBlank()) null else documentUrl.trim()

            @Serializable
            data class UpdatePayload(
                val title: String,
                val body: String,
                @SerialName("document_url") val documentUrl: String?,
                @SerialName("updated_at") val updatedAt: String
            )

            val payload = UpdatePayload(
                title = title.trim(),
                body = body.trim(),
                documentUrl = cleanDocUrl,
                updatedAt = now
            )

            SupabaseClient.client.postgrest.from("PROPOSALS").update(payload) {
                filter {
                    eq("proposal_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e("ProposalRepository", "updateProposalContent error", e)
            false
        }
    }

    suspend fun updateProposalStatus(
        id: String,
        status: String,
        sentAt: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val now = Instant.now().toString()
            if (sentAt != null) {
                @Serializable
                data class PayloadWithSent(
                    val status: String,
                    @SerialName("sent_at") val sentAt: String,
                    @SerialName("updated_at") val updatedAt: String
                )
                val p = PayloadWithSent(status = status, sentAt = sentAt, updatedAt = now)
                SupabaseClient.client.postgrest.from("PROPOSALS").update(p) {
                    filter { eq("proposal_id", id) }
                }
            } else {
                @Serializable
                data class PayloadStatusOnly(
                    val status: String,
                    @SerialName("updated_at") val updatedAt: String
                )
                val p = PayloadStatusOnly(status = status, updatedAt = now)
                SupabaseClient.client.postgrest.from("PROPOSALS").update(p) {
                    filter { eq("proposal_id", id) }
                }
            }
            true
        } catch (e: Exception) {
            Log.e("ProposalRepository", "updateProposalStatus error", e)
            false
        }
    }

    suspend fun deleteProposal(id: String): Boolean = withContext(Dispatchers.IO) {
        try {
            SupabaseClient.client.postgrest.from("PROPOSALS").delete {
                filter {
                    eq("proposal_id", id)
                }
            }
            true
        } catch (e: Exception) {
            Log.e("ProposalRepository", "deleteProposal error", e)
            false
        }
    }

    suspend fun countMyProposals(userId: String): Int = withContext(Dispatchers.IO) {
        try {
            val list = SupabaseClient.client.postgrest.from("PROPOSALS")
                .select() {
                    filter { eq("user_id", userId) }
                }
                .decodeList<Proposal>()
            list.size
        } catch (e: Exception) {
            0
        }
    }

    suspend fun countMyProposalsByStatus(userId: String, status: String): Int = withContext(Dispatchers.IO) {
        try {
            val list = SupabaseClient.client.postgrest.from("PROPOSALS")
                .select() {
                    filter {
                        eq("user_id", userId)
                        eq("status", status)
                    }
                }
                .decodeList<Proposal>()
            list.size
        } catch (e: Exception) {
            0
        }
    }

    suspend fun countDistinctNgos(userId: String): Int = withContext(Dispatchers.IO) {
        try {
            val list = SupabaseClient.client.postgrest.from("PROPOSALS")
                .select() {
                    filter { eq("user_id", userId) }
                }
                .decodeList<Proposal>()
            list.map { it.ngoId }.distinct().size
        } catch (e: Exception) {
            0
        }
    }
}
