package com.zbspos.terminal

import com.squareup.sdk.mobilepayments.MobilePaymentsSdk
import com.squareup.sdk.mobilepayments.cardreader.ReaderInfo
import com.squareup.sdk.mobilepayments.cardreader.ReaderInfo.Status
import com.squareup.sdk.mobilepayments.cardreader.ReaderInfo.Status.ReaderUnavailable.ReaderUnavailableReason

/** Turns Square's reader state into one line the cashier can act on. */
object TapToPay {

    data class Readiness(val ready: Boolean, val messageRes: Int)

    fun readiness(): Readiness {
        val manager = MobilePaymentsSdk.readerManager()
        val readers = manager.getReaders()
        // A paired Square reader, or the Sandbox mock reader, also counts as ready.
        if (readers.any { it.status is Status.Ready }) {
            return Readiness(true, R.string.tap_ready)
        }
        if (!manager.tapToPaySettings.isDeviceCapable()) {
            return Readiness(false, R.string.tap_unsupported)
        }
        val phone = readers.firstOrNull { it.model == ReaderInfo.Model.TAP_TO_PAY }
            ?: return Readiness(false, R.string.tap_connecting)

        return when (val status = phone.status) {
            is Status.Ready -> Readiness(true, R.string.tap_ready)
            is Status.ConnectingToDevice, is Status.ConnectingToSquare ->
                Readiness(false, R.string.tap_connecting)
            is Status.Faulty -> Readiness(false, R.string.tap_unavailable)
            is Status.ReaderUnavailable -> Readiness(
                false,
                when (status.reason) {
                    ReaderUnavailableReason.DEVICE_DEVELOPER_MODE -> R.string.tap_developer_mode
                    ReaderUnavailableReason.DEVICE_ROOTED -> R.string.tap_rooted
                    ReaderUnavailableReason.DEVICE_NOT_SUPPORTED -> R.string.tap_unsupported
                    ReaderUnavailableReason.SECURE_CONNECTION_NETWORK_FAILURE,
                    ReaderUnavailableReason.READER_UNAVAILABLE_OFFLINE -> R.string.tap_no_network
                    ReaderUnavailableReason.SECURE_CONNECTION_TO_SQUARE_FAILURE -> R.string.tap_signature
                    ReaderUnavailableReason.MERCHANT_NOT_ACTIVATED,
                    ReaderUnavailableReason.MERCHANT_INELIGIBLE,
                    ReaderUnavailableReason.MERCHANT_SUSPENDED -> R.string.tap_merchant
                    else -> R.string.tap_unavailable
                }
            )
        }
    }
}
