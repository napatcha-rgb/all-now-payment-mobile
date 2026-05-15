package com.allnow.payments.ui.checkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.allnow.payments.data.repository.PaymentRepository
import com.allnow.payments.data.repository.PendingPaymentExistsException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CheckoutUiState(
    val orderId: String = "ORD-DEMO-001",
    val amountBaht: String = "150",
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class CheckoutViewModel @Inject constructor(
    private val repo: PaymentRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CheckoutUiState())
    val state: StateFlow<CheckoutUiState> = _state.asStateFlow()

    fun setAmount(value: String) {
        _state.update { it.copy(amountBaht = value.filter(Char::isDigit)) }
    }

    fun setOrderId(value: String) {
        _state.update { it.copy(orderId = value) }
    }

    fun createPayment(onCreated: (paymentId: String) -> Unit) {
        val s = _state.value
        val amountSatang = (s.amountBaht.toLongOrNull() ?: 0L) * 100
        if (amountSatang < 100) {
            _state.update { it.copy(error = "ยอดเงินต้องไม่น้อยกว่า 1 บาท") }
            return
        }
        if (s.orderId.isBlank()) {
            _state.update { it.copy(error = "กรุณากรอกหมายเลขคำสั่งซื้อ") }
            return
        }

        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                repo.createPayment(orderId = s.orderId, amountSatang = amountSatang)
            }.onSuccess { resp ->
                _state.update { it.copy(isLoading = false) }
                onCreated(resp.paymentId)
            }.onFailure { e ->
                _state.update { it.copy(isLoading = false) }
                when (e) {
                    is PendingPaymentExistsException -> onCreated(e.paymentId)
                    else -> _state.update { it.copy(error = e.message ?: "เกิดข้อผิดพลาด") }
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
