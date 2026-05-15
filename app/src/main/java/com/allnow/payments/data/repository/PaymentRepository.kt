package com.allnow.payments.data.repository

import com.allnow.payments.data.api.PaymentsApi
import com.allnow.payments.data.api.dto.CreatePaymentRequest
import com.allnow.payments.data.api.dto.ErrorResponse
import com.allnow.payments.data.api.dto.PaymentResponse
import com.allnow.payments.data.api.dto.PaymentStatusResponse
import com.allnow.payments.data.api.dto.SimulatePaidResponse
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

class PendingPaymentExistsException(val paymentId: String) : Exception(
    "มีรายการชำระเงินค้างอยู่แล้ว"
)

@Singleton
class PaymentRepository @Inject constructor(
    private val api: PaymentsApi,
    private val json: Json,
) {
    suspend fun createPayment(
        orderId: String,
        amountSatang: Long,
        merchantCode: String = DEFAULT_MERCHANT_CODE,
        idempotencyKey: String = UUID.randomUUID().toString(),
    ): PaymentResponse {
        try {
            return api.createPayment(
                idempotencyKey = idempotencyKey,
                merchantCode = merchantCode,
                body = CreatePaymentRequest(
                    orderId = orderId,
                    amountSatang = amountSatang,
                ),
            )
        } catch (e: HttpException) {
            if (e.code() == 409) {
                val errorBody = e.response()?.errorBody()?.string()
                if (errorBody != null) {
                    val parsed = runCatching {
                        json.decodeFromString<ErrorResponse>(errorBody)
                    }.getOrNull()
                    val paymentId = parsed?.details?.paymentId
                    if (paymentId != null) {
                        throw PendingPaymentExistsException(paymentId)
                    }
                }
            }
            throw e
        }
    }

    suspend fun getPayment(id: String): PaymentStatusResponse = api.getPayment(id)

    suspend fun cancelPayment(id: String): PaymentStatusResponse = api.cancelPayment(id)

    suspend fun simulatePaid(id: String): SimulatePaidResponse = api.simulatePaid(id)

    private companion object {
        const val DEFAULT_MERCHANT_CODE = "BANGSAN"
    }
}
