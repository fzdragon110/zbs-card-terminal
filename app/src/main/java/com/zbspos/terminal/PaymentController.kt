package com.zbspos.terminal

import android.app.Activity
import android.content.Context
import com.squareup.sdk.mobilepayments.MobilePaymentsSdk
import com.squareup.sdk.mobilepayments.core.Result.Failure
import com.squareup.sdk.mobilepayments.core.Result.Success
import com.squareup.sdk.mobilepayments.payment.AdditionalPaymentMethod
import com.squareup.sdk.mobilepayments.payment.CardPaymentDetails.EntryMethod
import com.squareup.sdk.mobilepayments.payment.Money
import com.squareup.sdk.mobilepayments.payment.Payment
import com.squareup.sdk.mobilepayments.payment.Payment.OfflinePayment
import com.squareup.sdk.mobilepayments.payment.Payment.OnlinePayment
import com.squareup.sdk.mobilepayments.payment.PaymentErrorCode
import com.squareup.sdk.mobilepayments.payment.PaymentParameters
import com.squareup.sdk.mobilepayments.payment.ProcessingMode
import com.squareup.sdk.mobilepayments.payment.PromptMode
import com.squareup.sdk.mobilepayments.payment.PromptParameters
import java.util.UUID

sealed interface SaleState {
    data object Idle : SaleState
    data object Processing : SaleState
    data class Approved(
        val minorUnits: Long,
        val currency: String,
        val cardLine: String,
        val reference: String,
        val receiptUrl: String?,
    ) : SaleState

    data class NotCompleted(val canceled: Boolean, val message: String) : SaleState
}

/**
 * Runs one Square payment at a time. Lives outside the Activity so a result is never lost if
 * Android recreates the screen while Square's payment sheet is on top.
 *
 * Card data (NFC or keyed) is collected on Square's own screens. It never reaches this app.
 */
object PaymentController {

    var state: SaleState = SaleState.Idle
        private set

    /** Called on the main thread whenever [state] changes. */
    var onChange: (() -> Unit)? = null

    fun reset() {
        if (state != SaleState.Processing) update(SaleState.Idle)
    }

    /** Confirms with ZBS that this device is still on, then opens Square's payment screen. */
    fun charge(activity: Activity, minorUnits: Long) {
        if (state == SaleState.Processing || minorUnits <= 0) return
        update(SaleState.Processing)
        Binding.checkIn {
            when {
                Binding.state != Binding.State.ACTIVE -> update(notCompleted(Binding.describe(activity)))
                // The cashier left the app while we were checking; do not charge unattended.
                activity.isFinishing || activity.isDestroyed -> update(SaleState.Idle)
                else -> startPayment(activity, minorUnits)
            }
        }
    }

    private fun startPayment(context: Context, minorUnits: Long) {
        val location = MobilePaymentsSdk.authorizationManager().location
        if (location == null) {
            update(notCompleted(context.getString(R.string.error_not_authorized)))
            return
        }

        val store = PendingSaleStore(context)
        val currency = location.currencyCode
        val deviceCode = DeviceCode.get(context)
        // e.g. ZT-7K3FQ-9M2XA-T1A2B3C4D5; shows in Square which device took the sale.
        val reference = "$deviceCode-${newSaleId()}"
        if (!store.save(PendingSaleStore.PendingSale(reference, minorUnits, currency.name))) {
            update(notCompleted(context.getString(R.string.error_storage)))
            return
        }

        val payment = PaymentParameters.Builder(
            amount = Money(minorUnits, currency),
            // Online only: the sale is approved or declined on the spot, with no stored
            // offline payments that could be declined later.
            processingMode = ProcessingMode.ONLINE_ONLY,
            allowCardSurcharge = false,
            // Must be new for every attempt; Square uses it to block duplicate charges.
            paymentAttemptId = UUID.randomUUID().toString(),
        )
            .referenceId(reference)
            .note("Terminal $deviceCode")
            .autocomplete(true)
            .build()

        // Square's prompt accepts an NFC tap and also offers manual card entry.
        val prompt = PromptParameters(
            mode = PromptMode.DEFAULT,
            additionalPaymentMethods = listOf(AdditionalPaymentMethod.Type.KEYED),
        )

        val app = context.applicationContext
        MobilePaymentsSdk.paymentManager().startPaymentActivity(payment, prompt) { result ->
            store.clear()
            update(
                when (result) {
                    is Success -> onPayment(app, result.value, reference)
                    is Failure -> SaleState.NotCompleted(
                        canceled = result.errorCode == PaymentErrorCode.CANCELED,
                        message = describe(app, result.errorCode, result.errorMessage),
                    )
                }
            )
        }
    }

    private fun onPayment(context: Context, payment: Payment, reference: String): SaleState =
        when (payment) {
            is OnlinePayment -> when (payment.status) {
                Payment.Status.COMPLETED -> SaleState.Approved(
                    minorUnits = payment.totalMoney.amount,
                    currency = payment.totalMoney.currencyCode.name,
                    cardLine = cardLine(context, payment),
                    reference = reference,
                    receiptUrl = payment.receiptUrl,
                )
                Payment.Status.CANCELED, Payment.Status.FAILED ->
                    notCompleted(context.getString(R.string.error_failed))
                // Never call an unclear result "approved" or "declined".
                Payment.Status.APPROVED, Payment.Status.UNKNOWN ->
                    notCompleted(context.getString(R.string.error_check_square, reference))
            }
            // Not expected with ONLINE_ONLY.
            is OfflinePayment ->
                notCompleted(context.getString(R.string.error_check_square, reference))
        }

    private fun cardLine(context: Context, payment: OnlinePayment): String {
        val details = payment.cardDetails ?: return ""
        val brand = details.card.brand.name.replace('_', ' ')
        val entry = when (details.entryMethod) {
            EntryMethod.CONTACTLESS -> R.string.entry_contactless
            EntryMethod.KEYED -> R.string.entry_keyed
            EntryMethod.EMV -> R.string.entry_chip
            EntryMethod.SWIPED -> R.string.entry_swiped
            EntryMethod.ON_FILE -> R.string.entry_on_file
        }
        return context.getString(
            R.string.card_line, brand, details.card.lastFourDigits, context.getString(entry)
        )
    }

    private fun describe(context: Context, code: PaymentErrorCode, sdkMessage: String): String =
        when (code) {
            PaymentErrorCode.CANCELED -> context.getString(R.string.error_canceled)
            PaymentErrorCode.NOT_AUTHORIZED -> context.getString(R.string.error_not_authorized)
            PaymentErrorCode.LOCATION_SERVICES_DISABLED -> context.getString(R.string.error_location)
            PaymentErrorCode.DEVICE_CLOCK_SKEWED -> context.getString(R.string.error_clock)
            PaymentErrorCode.TIMEOUT -> context.getString(R.string.error_timeout)
            PaymentErrorCode.OBSOLETE_SDK -> context.getString(R.string.error_update_app)
            else -> sdkMessage
        }

    private fun notCompleted(message: String) = SaleState.NotCompleted(canceled = false, message)

    private fun newSaleId(): String =
        "T" + UUID.randomUUID().toString().replace("-", "").take(9).uppercase()

    private fun update(next: SaleState) {
        state = next
        onChange?.invoke()
    }
}
