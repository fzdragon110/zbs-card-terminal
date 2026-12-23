package com.zbspos.terminal

import android.content.Context

/** One line telling the user where this device stands and what to do. */
fun Binding.describe(context: Context): String = when (state) {
    Binding.State.NO_SERVER -> context.getString(R.string.binding_no_server)
    Binding.State.CONNECTING -> context.getString(R.string.binding_connecting)
    Binding.State.WAITING -> context.getString(R.string.binding_waiting, checkNumber)
    Binding.State.ACTIVE -> context.getString(R.string.binding_active, placeName)
    Binding.State.DISABLED -> context.getString(R.string.binding_disabled)
    Binding.State.MERCHANT_UNAVAILABLE -> context.getString(R.string.binding_merchant)
    Binding.State.UNREACHABLE -> context.getString(R.string.binding_unreachable)
    Binding.State.NEEDS_PERMISSIONS -> context.getString(R.string.binding_permissions)
    Binding.State.SQUARE_FAILED -> context.getString(R.string.binding_square_failed, squareError)
    Binding.State.RESTART_NEEDED -> context.getString(R.string.binding_restart)
}
