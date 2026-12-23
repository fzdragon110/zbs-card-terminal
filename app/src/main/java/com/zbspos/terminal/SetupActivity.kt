package com.zbspos.terminal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.squareup.sdk.mobilepayments.MobilePaymentsSdk
import com.squareup.sdk.mobilepayments.core.CallbackReference
import com.squareup.sdk.mobilepayments.core.Result.Failure
import com.squareup.sdk.mobilepayments.core.Result.Success

/** One-time setup: grant permissions, then connect this phone to a Square location. */
class SetupActivity : ComponentActivity() {

    private var authorizing: CallbackReference? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)
        findViewById<View>(R.id.root).padForSystemBars()
        // Keep the access token out of screenshots and the recent-apps preview.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        findViewById<TextView>(R.id.device_code).text =
            getString(R.string.setup_device_code, DeviceCode.get(this))
        findViewById<View>(R.id.save_app_id).setOnClickListener {
            val id = findViewById<EditText>(R.id.app_id).text.toString().trim()
            // recreate() lets Square's SDK attach to this screen now that it is running.
            if (TerminalApp.configure(application, id)) recreate()
            else message(getString(R.string.setup_bad_app_id))
        }
        findViewById<View>(R.id.back).setOnClickListener { finish() }
        findViewById<View>(R.id.grant_permissions).setOnClickListener {
            requestPermissions(missingPermissions().toTypedArray(), REQUEST_PERMISSIONS)
        }
        findViewById<View>(R.id.connect).setOnClickListener { connect() }
        findViewById<View>(R.id.disconnect).setOnClickListener {
            MobilePaymentsSdk.authorizationManager().deauthorize()
            Sandbox.hideMockReader()
            render()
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
    }

    override fun onDestroy() {
        authorizing?.clear()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_PERMISSIONS) return
        val blocked = missingPermissions().any { !shouldShowRequestPermissionRationale(it) }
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

    private fun connect() {
        val tokenField = findViewById<EditText>(R.id.access_token)
        val token = tokenField.text.toString().trim()
        val locationId = findViewById<EditText>(R.id.location_id).text.toString().trim()
        if (token.isEmpty() || locationId.isEmpty()) {
            message(getString(R.string.setup_fill_both))
            return
        }
        if (authorizing != null) return

        findViewById<Button>(R.id.connect).isEnabled = false
        message(getString(R.string.setup_connecting))
        // Square's SDK keeps the authorization itself; this app never stores the token.
        authorizing = MobilePaymentsSdk.authorizationManager()
            .authorize(token, locationId) { result ->
                authorizing = null
                when (result) {
                    is Success -> {
                        tokenField.text.clear()
                        message("")
                    }
                    is Failure -> message(result.errorMessage)
                }
                render()
            }
    }

    private fun render() {
        val configured = TerminalApp.isConfigured
        val missing = missingPermissions()
        val location = if (configured) MobilePaymentsSdk.authorizationManager().location else null

        findViewById<TextView>(R.id.permission_status).setText(
            if (missing.isEmpty()) R.string.setup_permissions_ok else R.string.setup_permissions_needed
        )
        show(R.id.grant_permissions, missing.isNotEmpty())

        findViewById<TextView>(R.id.connection_status).text = when {
            !configured -> getString(R.string.setup_enter_app_id)
            location != null -> getString(
                R.string.setup_connected, location.businessName, location.name
            )
            else -> getString(R.string.setup_not_connected)
        }
        show(R.id.app_id_form, !configured)
        show(R.id.connect_form, configured && location == null)
        show(R.id.connected_actions, location != null)
        findViewById<Button>(R.id.connect).isEnabled = missing.isEmpty() && authorizing == null
    }

    private fun missingPermissions(): List<String> = buildList {
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        }
    }.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    private fun message(value: String) {
        findViewById<TextView>(R.id.setup_message).text = value
    }

    private fun show(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private companion object {
        const val REQUEST_PERMISSIONS = 1
    }
}
