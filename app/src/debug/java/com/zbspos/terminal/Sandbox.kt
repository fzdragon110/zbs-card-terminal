package com.zbspos.terminal

import com.squareup.sdk.mobilepayments.MobilePaymentsSdk
import com.squareup.sdk.mobilepayments.mockreader.ui.MockReaderUI

/** Square's floating mock reader, for testing taps without a real card. Debug builds only. */
object Sandbox {
    fun showMockReader() {
        if (MobilePaymentsSdk.isSandboxEnvironment()) MockReaderUI.show()
    }

    fun hideMockReader() {
        if (MobilePaymentsSdk.isSandboxEnvironment()) MockReaderUI.hide()
    }
}
