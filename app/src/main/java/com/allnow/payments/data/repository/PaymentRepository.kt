package com.allnow.payments.data.repository

import com.allnow.payments.data.api.PaymentsApi
import com.allnow.payments.data.api.dto.CreatePaymentRequest
import com.allnow.payments.data.api.dto.PaymentResponse
import com.allnow.payments.data.api.dto.PaymentStatusResponse
import com.allnow.payments.data.api.dto.SimulatePaidResponse
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PaymentRepository @Inject constructor(
    private val api: PaymentsApi,
) {
    suspend fun createPayment(
        orderId: String,
        amountSatang: Long,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): PaymentResponse =
        api.createPayment(
            idempotencyKey = idempotencyKey,
            body = CreatePaymentRequest(merchantId = "51ea11ee-31f0-4858-8d8e-e5f48da94d98", orderId = orderId, amountSatang = amountSatang),
        )

    suspend fun getPayment(id: String): PaymentStatusResponse = api.getPayment(id)

    suspend fun cancelPayment(id: String): PaymentStatusResponse = api.cancelPayment(id)

    suspend fun simulatePaid(id: String): SimulatePaidResponse = api.simulatePaid(id)
}
