package com.allnow.payments.ui.payment

sealed interface PaymentUiState {
    data object Loading : PaymentUiState

    data class AwaitingPayment(
        val paymentId: String,
        val qrPayload: String,
        val amountSatang: Long,
        val expiresAtEpochMs: Long,
    ) : PaymentUiState

    data class Success(val paymentId: String, val amountSatang: Long) : PaymentUiState

    data object Expired : PaymentUiState

    data object Cancelled : PaymentUiState

    data class Failed(val message: String) : PaymentUiState
}
