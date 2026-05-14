package com.allnow.payments.ui.payment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.allnow.payments.data.repository.PaymentRepository
import com.allnow.payments.domain.PaymentStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import javax.inject.Inject

@HiltViewModel
class PaymentViewModel @Inject constructor(
    private val repo: PaymentRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<PaymentUiState>(PaymentUiState.Loading)
    val state: StateFlow<PaymentUiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var currentPaymentId: String? = null

    fun load(paymentId: String) {
        if (currentPaymentId == paymentId) return
        currentPaymentId = paymentId
        viewModelScope.launch {
            runCatching { repo.getPayment(paymentId) }
                .onSuccess { resp ->
                    val status = PaymentStatus.from(resp.status)
                    when (status) {
                        PaymentStatus.PENDING -> {
                            _state.value = PaymentUiState.AwaitingPayment(
                                paymentId = resp.paymentId,
                                qrPayload = resp.qrPayload.orEmpty(),
                                amountSatang = resp.amountSatang ?: 0L,
                                expiresAtEpochMs = resp.expiresAt?.toEpochMsOrNull() ?: 0L,
                            )
                            startPolling()
                        }
                        PaymentStatus.PAID -> _state.value =
                            PaymentUiState.Success(resp.paymentId, resp.amountSatang ?: 0L)
                        PaymentStatus.EXPIRED -> _state.value = PaymentUiState.Expired
                        PaymentStatus.CANCELLED -> _state.value = PaymentUiState.Cancelled
                        else -> _state.value = PaymentUiState.Failed("Status: ${resp.status}")
                    }
                }
                .onFailure {
                    _state.value = PaymentUiState.Failed(it.message ?: "Cannot load payment")
                }
        }
    }

    /** Called from CheckoutScreen result so we can show QR immediately without re-fetching. */
    fun preload(
        paymentId: String,
        qrPayload: String,
        amountSatang: Long,
        expiresAtEpochMs: Long,
    ) {
        currentPaymentId = paymentId
        _state.value = PaymentUiState.AwaitingPayment(
            paymentId = paymentId,
            qrPayload = qrPayload,
            amountSatang = amountSatang,
            expiresAtEpochMs = expiresAtEpochMs,
        )
        startPolling()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                delay(POLL_INTERVAL_MS)
                val id = currentPaymentId ?: return@launch
                val cur = _state.value
                if (cur !is PaymentUiState.AwaitingPayment) return@launch
                if (System.currentTimeMillis() > cur.expiresAtEpochMs) {
                    _state.value = PaymentUiState.Expired
                    return@launch
                }
                runCatching { repo.getPayment(id) }
                    .onSuccess { resp ->
                        when (PaymentStatus.from(resp.status)) {
                            PaymentStatus.PAID -> {
                                _state.value = PaymentUiState.Success(id, resp.amountSatang ?: cur.amountSatang)
                                return@launch
                            }
                            PaymentStatus.EXPIRED -> {
                                _state.value = PaymentUiState.Expired
                                return@launch
                            }
                            PaymentStatus.CANCELLED -> {
                                _state.value = PaymentUiState.Cancelled
                                return@launch
                            }
                            PaymentStatus.FAILED, PaymentStatus.REFUNDED -> {
                                _state.value = PaymentUiState.Failed("Status: ${resp.status}")
                                return@launch
                            }
                            PaymentStatus.PENDING -> { /* continue polling */ }
                        }
                    }
            }
        }
    }

    fun cancel() {
        val id = currentPaymentId ?: return
        viewModelScope.launch {
            runCatching { repo.cancelPayment(id) }
                .onSuccess { _state.value = PaymentUiState.Cancelled }
                .onFailure { /* keep current state; user can retry */ }
        }
    }

    /**
     * Fires the dev-only "simulate paid" endpoint, which signs a TrueMoney
     * webhook event and POSTs it to the backend's real webhook route. The
     * status flip propagates back to the UI via the existing poll loop, so
     * we don't mutate state here.
     */
    fun simulatePaid() {
        val id = currentPaymentId ?: return
        viewModelScope.launch {
            runCatching { repo.simulatePaid(id) }
                .onFailure {
                    _state.value = PaymentUiState.Failed(
                        it.message ?: "Simulate failed",
                    )
                }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val POLL_INTERVAL_MS = 3_000L

        private fun String.toEpochMsOrNull(): Long? = runCatching {
            OffsetDateTime.parse(this).toInstant().toEpochMilli()
        }.getOrNull()
    }
}
