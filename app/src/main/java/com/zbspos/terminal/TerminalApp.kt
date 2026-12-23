package com.zbspos.terminal

import android.app.Application
import android.content.Context
import com.squareup.sdk.mobilepayments.MobilePaymentsSdk

class TerminalApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val saved = prefs(this).getString(KEY_APP_ID, null)
        start(this, BuildConfig.SQUARE_APPLICATION_ID.ifBlank { saved.orEmpty() })
    }

    companion object {
        private const val KEY_APP_ID = "square_application_id"

        /** True once Square's SDK has been started with an application ID. */
        var isConfigured = false
            private set

        /** Saves an ID entered in Setup and starts Square. False if it is not a Square app ID. */
        fun configure(app: Application, applicationId: String): Boolean {
            if (isConfigured || !isValid(applicationId)) return isConfigured
            prefs(app).edit().putString(KEY_APP_ID, applicationId).commit()
            start(app, applicationId)
            return isConfigured
        }

        fun isValid(applicationId: String): Boolean =
            Regex("(sq0idp-|sandbox-sq0idb-)[A-Za-z0-9_-]{10,}").matches(applicationId)

        private fun start(app: Application, applicationId: String) {
            // Square allows only one initialize() call per process.
            if (isConfigured || !isValid(applicationId)) return
            MobilePaymentsSdk.initialize(applicationId, app)
            isConfigured = true
        }

        private fun prefs(context: Context) =
            context.getSharedPreferences("config", Context.MODE_PRIVATE)
    }
}
