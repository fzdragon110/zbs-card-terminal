package com.zbspos.terminal

import android.view.View

/** Android 15+ draws apps edge to edge; keep content clear of system bars and the keyboard. */
@Suppress("DEPRECATION") // the replacement needs API 30; this works from API 28 up
fun View.padForSystemBars() {
    setOnApplyWindowInsetsListener { view, insets ->
        view.setPadding(
            insets.systemWindowInsetLeft,
            insets.systemWindowInsetTop,
            insets.systemWindowInsetRight,
            insets.systemWindowInsetBottom,
        )
        insets
    }
}
