package com.allnow.payments.ui.payment

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.allnow.payments.BuildConfig
import com.allnow.payments.util.QrEncoder
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentScreen(
    paymentId: String,
    onPaid: (paymentId: String, amountSatang: Long) -> Unit,
    onDone: () -> Unit,
    vm: PaymentViewModel = hiltViewModel(),
) {
    LaunchedEffect(paymentId) { vm.load(paymentId) }
    val state by vm.state.collectAsStateWithLifecycle()

    // Redirect to the success screen as soon as the webhook flips status to PAID.
    LaunchedEffect(state) {
        val s = state
        if (s is PaymentUiState.Success) onPaid(s.paymentId, s.amountSatang)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("รอชำระเงิน") }) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (val s = state) {
                is PaymentUiState.Loading -> CircularProgressIndicator()

                is PaymentUiState.AwaitingPayment -> AwaitingView(
                    state = s,
                    onCancel = { vm.cancel() },
                    onSimulatePaid = { vm.simulatePaid() },
                )

                // Success transitions are handled by the LaunchedEffect above —
                // briefly show a spinner while navigation runs.
                is PaymentUiState.Success -> CircularProgressIndicator()

                PaymentUiState.Expired -> ResultView(
                    title = "QR หมดอายุ",
                    subtitle = "กรุณาสร้างใหม่",
                    color = MaterialTheme.colorScheme.error,
                    onDone = onDone,
                )

                PaymentUiState.Cancelled -> ResultView(
                    title = "ยกเลิกแล้ว",
                    subtitle = null,
                    color = MaterialTheme.colorScheme.outline,
                    onDone = onDone,
                )

                is PaymentUiState.Failed -> ResultView(
                    title = "ทำรายการไม่สำเร็จ",
                    subtitle = s.message,
                    color = MaterialTheme.colorScheme.error,
                    onDone = onDone,
                )
            }
        }
    }
}

@Composable
private fun AwaitingView(
    state: PaymentUiState.AwaitingPayment,
    onCancel: () -> Unit,
    onSimulatePaid: () -> Unit,
) {
    val qrBitmap = remember(state.qrPayload) {
        if (state.qrPayload.isNotBlank()) QrEncoder.encode(state.qrPayload) else null
    }

    var remainingSec by remember { mutableLongStateOf(remainingSeconds(state.expiresAtEpochMs)) }
    LaunchedEffect(state.expiresAtEpochMs) {
        while (true) {
            remainingSec = remainingSeconds(state.expiresAtEpochMs)
            if (remainingSec <= 0) break
            delay(1_000)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "ยอดที่ต้องชำระ ${state.amountSatang / 100} บาท",
            style = MaterialTheme.typography.titleMedium,
        )

        if (qrBitmap != null) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "TrueMoney QR",
                modifier = Modifier.size(280.dp),
            )
        } else {
            Box(modifier = Modifier.size(280.dp)) { CircularProgressIndicator() }
        }

        Text(
            "เปิดแอป TrueMoney แล้วสแกน QR นี้",
            style = MaterialTheme.typography.bodyMedium,
        )

        Text(
            "หมดอายุใน ${remainingSec / 60}:${"%02d".format(remainingSec % 60)}",
            style = MaterialTheme.typography.bodyLarge,
            color = if (remainingSec < 60) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface,
        )

        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("ยกเลิก")
        }

        if (BuildConfig.DEBUG) {
            TextButton(onClick = onSimulatePaid, modifier = Modifier.fillMaxWidth()) {
                Text("จำลองการชำระเงินสำเร็จ (Dev)")
            }
        }
    }
}

@Composable
private fun ResultView(
    title: String,
    subtitle: String?,
    color: androidx.compose.ui.graphics.Color,
    onDone: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = color)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text("กลับ")
        }
    }
}

private fun remainingSeconds(expiresAtEpochMs: Long): Long =
    ((expiresAtEpochMs - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
