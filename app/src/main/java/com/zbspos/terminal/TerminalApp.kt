package com.zbspos.terminal

import android.app.Application
import android.content.Context
import com.squareup.sdk.mobilepayments.MobilePaymentsSdk

class TerminalApp : Application() {

    override fun onCreate() {
        super.onCreate()
        start(this, prefs(this).getString(KEY_APP_ID, null).orEmpty())
        Binding.start(this)
    }

    companion object {
        private const val KEY_APP_ID = "square_application_id"
        private var runningId = ""

        /** True once Square's SDK has been started with an application ID. */
        val isConfigured: Boolean get() = runningId.isNotEmpty()

        /**
         * Starts Square with the application ID the server supplied. False if Square is already
         * running with a different ID: the new one is saved and applies after a restart.
         */
        fun configure(app: Application, applicationId: String): Boolean {
            if (runningId == applicationId) return true
            if (!isValid(applicationId)) return false
            prefs(app).edit().putString(KEY_APP_ID, applicationId).commit()
            start(app, applicationId)
            return runningId == applicationId
        }

        fun isValid(applicationId: String): Boolean =
            Regex("(sq0idp-|sandbox-sq0idb-)[A-Za-z0-9_-]{10,}").matches(applicationId)

        private fun start(app: Application, applicationId: String) {
            // Square allows only one initialize() call per process.
            if (isConfigured || !isValid(applicationId)) return
            MobilePaymentsSdk.initialize(applicationId, app)
            runningId = applicationId
        }

        private fun prefs(context: Context) =
            context.getSharedPreferences("config", Context.MODE_PRIVATE)
    }
}
