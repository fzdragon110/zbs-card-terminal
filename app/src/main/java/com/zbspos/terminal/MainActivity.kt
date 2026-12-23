package com.zbspos.terminal

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.squareup.sdk.mobilepayments.MobilePaymentsSdk
import com.squareup.sdk.mobilepayments.core.CallbackReference

/** The terminal: enter an amount, press Charge, take the card. */
class MainActivity : ComponentActivity() {

    private var entry = AmountEntry()
    private val callbacks = mutableListOf<CallbackReference>()
    private var pendingWarningShown = false
    private var squareWasRunning = false
    private val poller = Poller(::render)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.root).padForSystemBars()
        squareWasRunning = TerminalApp.isConfigured
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        text(R.id.device_code).text = DeviceCode.get(this)
        entry = AmountEntry(savedInstanceState?.getLong(KEY_AMOUNT) ?: 0)

        DIGIT_KEYS.forEachIndexed { digit, id -> key(id) { entry.press(digit) } }
        key(R.id.key_00) { entry.pressDoubleZero() }
        key(R.id.key_back) { entry.backspace() }
        findViewById<View>(R.id.key_back).setOnLongClickListener {
            entry = AmountEntry()
            render()
            true
        }

        findViewById<View>(R.id.charge).setOnClickListener {
            PaymentController.charge(this, entry.minorUnits)
        }
        findViewById<View>(R.id.setup).setOnClickListener { openSetup() }
        for (id in listOf(R.id.new_sale, R.id.start_over)) {
            findViewById<View>(id).setOnClickListener {
                entry = AmountEntry()
                PaymentController.reset()
            }
        }
        findViewById<View>(R.id.try_again).setOnClickListener { PaymentController.reset() }
    }

    override fun onResume() {
        super.onResume()
        PaymentController.onChange = ::render
        if (TerminalApp.isConfigured) {
            callbacks += MobilePaymentsSdk.authorizationManager()
                .setAuthorizationStateChangedCallback {
                    render()
                    // Square ended the sign-in, usually because the token expired. Get a new one.
                    if (!it.isAuthorized && Binding.state == Binding.State.ACTIVE) poller.start()
                }
            callbacks += MobilePaymentsSdk.readerManager().setReaderChangedCallback { render() }
            if (isAuthorized()) Sandbox.showMockReader()
        }
        render()
        poller.start()
        warnAboutUnfinishedSale()
    }

    override fun onPause() {
        poller.stop()
        callbacks.forEach { it.clear() }
        callbacks.clear()
        super.onPause()
    }

    override fun onDestroy() {
        if (isFinishing) PaymentController.onChange = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_AMOUNT, entry.minorUnits)
    }

    private fun key(id: Int, change: () -> AmountEntry) {
        findViewById<View>(id).setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            entry = change()
            render()
        }
    }

    private fun render() {
        // Square's SDK attaches to screens created after it starts.
        if (TerminalApp.isConfigured && !squareWasRunning) return recreate()
        val state = PaymentController.state
        val authorized = isAuthorized()

        show(R.id.keypad_screen, state is SaleState.Idle || state is SaleState.Processing)
        show(R.id.result_screen, state is SaleState.Approved || state is SaleState.NotCompleted)

        renderHeader(authorized)
        when (state) {
            is SaleState.Idle, is SaleState.Processing ->
                renderKeypad(authorized, busy = state is SaleState.Processing)
            is SaleState.Approved -> renderApproved(state)
            is SaleState.NotCompleted -> renderNotCompleted(state)
        }
    }

    private fun renderHeader(authorized: Boolean) {
        val location = if (authorized) MobilePaymentsSdk.authorizationManager().location else null
        text(R.id.merchant).text = location?.businessName ?: getString(R.string.app_name)
        show(R.id.test_mode, TerminalApp.isConfigured && MobilePaymentsSdk.isSandboxEnvironment())

        val (ready, message) = when {
            Binding.state != Binding.State.ACTIVE -> false to Binding.describe(this)
            !authorized -> false to getString(R.string.binding_connecting)
            else -> TapToPay.readiness().let { it.ready to getString(it.messageRes) }
        }
        text(R.id.status).apply {
            text = message
            setTextColor(getColor(if (ready) R.color.success else R.color.warning))
        }
    }

    private fun renderKeypad(authorized: Boolean, busy: Boolean) {
        val amount = MoneyFormat.format(entry.minorUnits, currency())
        text(R.id.amount).text = amount
        findViewById<Button>(R.id.charge).apply {
            // Key-in works without NFC, so tap readiness does not block charging.
            isEnabled = authorized && !busy && !entry.isZero
            text = when {
                busy -> getString(R.string.processing)
                entry.isZero -> getString(R.string.charge)
                else -> getString(R.string.charge_amount, amount)
            }
        }
        (DIGIT_KEYS + R.id.key_00 + R.id.key_back + R.id.setup).forEach {
            findViewById<View>(it).isEnabled = !busy
        }
    }

    private fun renderApproved(sale: SaleState.Approved) {
        text(R.id.result_title).apply {
            setText(R.string.approved)
            setTextColor(getColor(R.color.success))
        }
        text(R.id.result_amount).text = MoneyFormat.format(sale.minorUnits, sale.currency)
        text(R.id.result_detail).text =
            listOf(sale.cardLine, getString(R.string.reference, sale.reference))
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        show(R.id.try_again, false)
        show(R.id.start_over, false)
        show(R.id.new_sale, true)
        findViewById<View>(R.id.receipt).apply {
            visibility = if (sale.receiptUrl != null) View.VISIBLE else View.GONE
            setOnClickListener { sale.receiptUrl?.let(::openLink) }
        }
    }

    private fun renderNotCompleted(sale: SaleState.NotCompleted) {
        text(R.id.result_title).apply {
            setText(if (sale.canceled) R.string.canceled else R.string.not_completed)
            setTextColor(getColor(if (sale.canceled) R.color.ink else R.color.danger))
        }
        text(R.id.result_amount).text = MoneyFormat.format(entry.minorUnits, currency())
        text(R.id.result_detail).text = sale.message
        show(R.id.try_again, true)
        show(R.id.start_over, true)
        show(R.id.new_sale, false)
        show(R.id.receipt, false)
    }

    /** The app was killed during a payment, so we do not know whether the card was charged. */
    private fun warnAboutUnfinishedSale() {
        if (pendingWarningShown || PaymentController.state is SaleState.Processing) return
        val store = PendingSaleStore(this)
        val sale = store.load() ?: return
        pendingWarningShown = true
        AlertDialog.Builder(this)
            .setTitle(R.string.unfinished_title)
            .setMessage(
                getString(
                    R.string.unfinished_message,
                    MoneyFormat.format(sale.minorUnits, sale.currency),
                    sale.reference,
                )
            )
            .setCancelable(false)
            .setPositiveButton(R.string.unfinished_checked) { _, _ -> store.clear() }
            .show()
    }

    private fun isAuthorized(): Boolean = Binding.state == Binding.State.ACTIVE &&
        TerminalApp.isConfigured &&
        MobilePaymentsSdk.authorizationManager().authorizationState.isAuthorized

    private fun currency(): String =
        (if (isAuthorized()) MobilePaymentsSdk.authorizationManager().location else null)
            ?.currencyCode?.name ?: "USD"

    private fun openSetup() = startActivity(Intent(this, SetupActivity::class.java))

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: android.content.ActivityNotFoundException) {
            text(R.id.result_detail).append("\n$url")
        }
    }

    private fun text(id: Int): TextView = findViewById(id)

    private fun show(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private companion object {
        const val KEY_AMOUNT = "amount"
        val DIGIT_KEYS = listOf(
            R.id.key_0, R.id.key_1, R.id.key_2, R.id.key_3, R.id.key_4,
            R.id.key_5, R.id.key_6, R.id.key_7, R.id.key_8, R.id.key_9,
        )
    }
}
