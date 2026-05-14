package com.allnow.payments.domain

enum class PaymentStatus(val raw: String) {
    PENDING("pending"),
    PAID("paid"),
    EXPIRED("expired"),
    CANCELLED("cancelled"),
    FAILED("failed"),
    REFUNDED("refunded");

    val isTerminal: Boolean
        get() = this != PENDING

    companion object {
        fun from(raw: String?): PaymentStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: FAILED
    }
}
