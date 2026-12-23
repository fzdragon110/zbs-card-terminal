package com.zbspos.terminal

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.squareup.sdk.mobilepayments.MobilePaymentsSdk
import com.squareup.sdk.mobilepayments.core.Result.Failure

/** One-time setup: grant permissions, then wait for ZBS to approve this device. */
class SetupActivity : ComponentActivity() {

    private val poller = Poller(::render)
    private var squareWasRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)
        findViewById<View>(R.id.root).padForSystemBars()
        squareWasRunning = TerminalApp.isConfigured

        text(R.id.device_code).text = DeviceCode.get(this)
        findViewById<View>(R.id.back).setOnClickListener { finish() }
        findViewById<View>(R.id.grant_permissions).setOnClickListener {
            requestPermissions(Permissions.missing(this).toTypedArray(), REQUEST_PERMISSIONS)
        }
        findViewById<View>(R.id.save_server).setOnClickListener {
            val address = ServerAddress.normalize(findViewById<EditText>(R.id.server).text.toString())
            if (address == null) {
                message(getString(R.string.setup_bad_server))
            } else {
                message("")
                Binding.setServer(address)
                render()
                poller.start()
            }
        }
        findViewById<View>(R.id.square_settings).setOnClickListener {
            MobilePaymentsSdk.settingsManager().showSettings { result ->
                if (result is Failure) message(result.errorMessage)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        render()
        poller.start()
    }

    override fun onPause() {
        poller.stop()
        super.onPause()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_PERMISSIONS) return
        val blocked = Permissions.missing(this).any { !shouldShowRequestPermissionRationale(it) }
        if (blocked && grantResults.isNotEmpty()) {
            // Android no longer shows its prompt after repeated denials; only Settings can fix it.
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null),
                )
            )
        }
        render()
    }

    private fun render() {
        // Square's SDK attaches to screens created after it starts.
        if (TerminalApp.isConfigured && !squareWasRunning) return recreate()

        val permitted = Permissions.missing(this).isEmpty()
        text(R.id.permission_status).setText(
            if (permitted) R.string.setup_permissions_ok else R.string.setup_permissions_needed
        )
        show(R.id.grant_permissions, !permitted)

        val active = Binding.state == Binding.State.ACTIVE
        text(R.id.connection_status).apply {
            text = Binding.describe(this@SetupActivity)
            setTextColor(getColor(if (active) R.color.success else R.color.ink_muted))
        }
        show(R.id.check_block, Binding.checkNumber.isNotEmpty() && !active)
        text(R.id.check_number).text = Binding.checkNumber
        // Offered until the device is approved, in case the address was mistyped.
        show(R.id.server_form, BuildConfig.SERVER_URL.isBlank() && !active)
        show(R.id.square_settings, active && TerminalApp.isConfigured)
    }

    private fun message(value: String) {
        text(R.id.setup_message).text = value
    }

    private fun text(id: Int): TextView = findViewById(id)

    private fun show(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private companion object {
        const val REQUEST_PERMISSIONS = 1
    }
}
