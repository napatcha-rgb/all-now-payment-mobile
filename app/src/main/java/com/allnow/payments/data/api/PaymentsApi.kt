package com.allnow.payments.data.api

import com.allnow.payments.data.api.dto.CreatePaymentRequest
import com.allnow.payments.data.api.dto.PaymentResponse
import com.allnow.payments.data.api.dto.PaymentStatusResponse
import com.allnow.payments.data.api.dto.SimulatePaidRequest
import com.allnow.payments.data.api.dto.SimulatePaidResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.GET
import retrofit2.http.Path

interface PaymentsApi {
    @POST("v1/payments")
    suspend fun createPayment(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Header("x-merchant-code") merchantCode: String,
        @Body body: CreatePaymentRequest,
    ): PaymentResponse

    @GET("v1/payments/{id}")
    suspend fun getPayment(
        @Path("id") id: String,
    ): PaymentStatusResponse

    @POST("v1/payments/{id}/cancel")
    suspend fun cancelPayment(
        @Path("id") id: String,
    ): PaymentStatusResponse

    @POST("v1/dev/payments/{id}/simulate-paid")
    suspend fun simulatePaid(
        @Path("id") id: String,
        @Body body: SimulatePaidRequest = SimulatePaidRequest(),
    ): SimulatePaidResponse
}
