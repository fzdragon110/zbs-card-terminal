package com.zbspos.terminal

import android.os.Handler
import android.os.Looper

/** Keeps the device's status fresh while a screen is showing. */
class Poller(private val onUpdate: () -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    fun start() {
        running = true
        poll()
    }

    fun stop() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun poll() {
        handler.removeCallbacksAndMessages(null)
        // Never change the Square sign-in while a card is being charged.
        if (PaymentController.state is SaleState.Processing) return schedule()
        Binding.checkIn {
            if (running) {
                onUpdate()
                schedule()
            }
        }
    }

    private fun schedule() {
        handler.postDelayed(::poll, Binding.pollDelayMillis)
    }
}
