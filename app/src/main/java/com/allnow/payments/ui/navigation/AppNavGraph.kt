package com.allnow.payments.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.allnow.payments.ui.checkout.CheckoutScreen
import com.allnow.payments.ui.payment.PaymentScreen
import com.allnow.payments.ui.success.SuccessScreen

object Routes {
    const val Checkout = "checkout"
    const val Payment = "payment/{paymentId}"
    fun payment(paymentId: String) = "payment/$paymentId"
    const val Success = "success/{paymentId}/{amountSatang}"
    fun success(paymentId: String, amountSatang: Long) = "success/$paymentId/$amountSatang"
}

@Composable
fun AppNavGraph() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.Checkout) {
        composable(Routes.Checkout) {
            CheckoutScreen(
                onPaymentCreated = { paymentId ->
                    nav.navigate(Routes.payment(paymentId))
                },
            )
        }
        composable(
            Routes.Payment,
            arguments = listOf(navArgument("paymentId") { type = NavType.StringType }),
        ) { entry ->
            val paymentId = entry.arguments?.getString("paymentId").orEmpty()
            PaymentScreen(
                paymentId = paymentId,
                onPaid = { paidId, amountSatang ->
                    nav.navigate(Routes.success(paidId, amountSatang)) {
                        // Drop the QR screen from the back stack so the user
                        // can't navigate back to a stale "pending" view.
                        popUpTo(Routes.Checkout) { inclusive = false }
                    }
                },
                onDone = { nav.popBackStack(Routes.Checkout, inclusive = false) },
            )
        }
        composable(
            Routes.Success,
            arguments = listOf(
                navArgument("paymentId") { type = NavType.StringType },
                navArgument("amountSatang") { type = NavType.LongType },
            ),
        ) { entry ->
            val paymentId = entry.arguments?.getString("paymentId").orEmpty()
            val amountSatang = entry.arguments?.getLong("amountSatang") ?: 0L
            SuccessScreen(
                paymentId = paymentId,
                amountSatang = amountSatang,
                onDone = {
                    nav.popBackStack(Routes.Checkout, inclusive = false)
                },
            )
        }
    }
}
