package com.example.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.UUID

data class PaymentResult(
    val success: Boolean,
    val gatewayReference: String,
    val gatewayFee: Double,
    val failureReason: String? = null
)

interface PaymentGatewayService {
    suspend fun authorize(pendingDonation: Donation): PaymentResult
}

/**
 * Sandbox implementation of PaymentGatewayService for UI and flow integration testing.
 * TODO(iPay88): replace with the iPay88 Mobile SDK when merchant credentials exist — the interface is the swap point.
 */
class SandboxPaymentGateway : PaymentGatewayService {
    override suspend fun authorize(pendingDonation: Donation): PaymentResult {
        val ref = "KN-" + Instant.now().toEpochMilli().toString() + "-" + UUID.randomUUID().toString().take(4).uppercase()

        // Gateway fee: 1% of donation amount, minimum RM 1.00, rounded to 2 decimal places.
        // Borne by NGO share, NEVER added to what the donor pays.
        val amountBd = BigDecimal.valueOf(pendingDonation.amount).setScale(2, RoundingMode.HALF_UP)
        val calculatedFee = amountBd.multiply(BigDecimal("0.01")).setScale(2, RoundingMode.HALF_UP)
        val gatewayFee = maxOf(1.00, calculatedFee.toDouble())

        // Test-failure trigger amount: RM 13.13
        if (pendingDonation.amount == 13.13) {
            return PaymentResult(
                success = false,
                gatewayReference = ref,
                gatewayFee = gatewayFee,
                failureReason = "Test failure triggered by amount RM 13.13"
            )
        }

        return PaymentResult(
            success = true,
            gatewayReference = ref,
            gatewayFee = gatewayFee,
            failureReason = null
        )
    }
}
