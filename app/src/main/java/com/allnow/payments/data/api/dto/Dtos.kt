package com.allnow.payments.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class CreatePaymentRequest(
    var merchantId: String,
    val orderId: String,
    val amountSatang: Long,
)

@Serializable
data class PaymentResponse(
    val paymentId: String,
    val qrPayload: String,
    val expiresAt: String,
    val amountSatang: Long,
    val status: String,
)

@Serializable
data class PaymentStatusResponse(
    val paymentId: String,
    val status: String,
    val amountSatang: Long? = null,
    val qrPayload: String? = null,
    val paidAt: String? = null,
    val expiresAt: String? = null,
)

@Serializable
data class ErrorResponse(
    val error: String,
    val message: String? = null,
    val details: ErrorDetails? = null,
)

@Serializable
data class ErrorDetails(
    val paymentId: String? = null,
)

@Serializable
data class SimulatePaidRequest(
    val markUpstream: Boolean = true,
)

@Serializable
data class SimulatePaidResponse(
    val webhookStatus: Int,
    val eventId: String,
    val transactionId: String,
)
