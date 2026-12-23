package com.zbspos.terminal

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import com.squareup.sdk.mobilepayments.MobilePaymentsSdk
import com.squareup.sdk.mobilepayments.core.CallbackReference
import com.squareup.sdk.mobilepayments.core.Result.Failure
import com.squareup.sdk.mobilepayments.core.Result.Success
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.Executors
import org.json.JSONObject

/**
 * Ties this device to one merchant and location. ZBS approves the device in the admin page, and the
 * server then supplies a short-lived Square token. Without an active binding the app cannot charge.
 *
 * Call everything here from the main thread.
 */
object Binding {

    enum class State {
        NO_SERVER, CONNECTING, WAITING, ACTIVE, DISABLED, MERCHANT_UNAVAILABLE,
        UNREACHABLE, NEEDS_PERMISSIONS, SQUARE_FAILED, RESTART_NEEDED,
    }

    var state = State.CONNECTING
        private set
    var squareError = ""
        private set

    private lateinit var app: Application
    private val main = Handler(Looper.getMainLooper())
    private val network = Executors.newSingleThreadExecutor()
    private val waiting = mutableListOf<() -> Unit>()
    private var busy = false
    private var authorizing: CallbackReference? = null

    private val prefs get() = app.getSharedPreferences("binding", Context.MODE_PRIVATE)

    val server: String get() = BuildConfig.SERVER_URL.ifBlank { prefs.getString("server", "").orEmpty() }
    val checkNumber: String get() = prefs.getString("check_number", "").orEmpty()
    val placeName: String get() = prefs.getString("place", "").orEmpty()

    fun start(application: Application) {
        app = application
        state = when {
            server.isEmpty() -> State.NO_SERVER
            recentlyActive() -> State.ACTIVE
            else -> State.CONNECTING
        }
    }

    fun setServer(address: String) {
        prefs.edit().putString("server", address).commit()
        state = State.CONNECTING
    }

    /** How soon to ask again: quickly while someone is standing by for approval. */
    val pollDelayMillis: Long
        get() = if (state == State.ACTIVE) 10 * 60_000L else 5_000L

    /** Asks the server for this device's status, applies it, then calls [done]. */
    fun checkIn(done: () -> Unit = {}) {
        if (server.isEmpty()) {
            state = State.NO_SERVER
            done()
            return
        }
        waiting += done
        if (busy) return
        busy = true
        val address = server
        val secret = secret()
        val code = DeviceCode.get(app)
        network.execute {
            val reply = try { request(address, secret, code) } catch (_: Exception) { null }
            main.post { apply(reply) }
        }
    }

    private fun request(address: String, secret: String, code: String): ServerReply {
        val connection = URL("$address/api/device/checkin").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 5_000
            connection.readTimeout = 12_000
            connection.instanceFollowRedirects = false // never carry the secret to another address
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $secret")
            val body = JSONObject()
                .put("code", code)
                .put("model", "${Build.MANUFACTURER} ${Build.MODEL}")
                .put("appVersion", BuildConfig.VERSION_NAME)
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            return ServerReply.parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun apply(reply: ServerReply?) {
        if (reply == null) {
            // A short outage must not stop sales. If the device was turned off meanwhile, its
            // Square token has already been ended on Square's side.
            return finish(if (recentlyActive()) State.ACTIVE else State.UNREACHABLE)
        }
        prefs.edit().putString("check_number", reply.checkNumber).apply()
        val grant = reply.grant
        if (grant == null) {
            prefs.edit().remove("last_active").remove("token_id").remove("place").commit()
            deauthorize()
            return finish(
                when (reply.status) {
                    ServerReply.Status.DISABLED -> State.DISABLED
                    ServerReply.Status.MERCHANT_UNAVAILABLE -> State.MERCHANT_UNAVAILABLE
                    else -> State.WAITING
                }
            )
        }
        if (!TerminalApp.configure(app, grant.applicationId)) return finish(State.RESTART_NEEDED)
        if (Permissions.missing(app).isNotEmpty()) return finish(State.NEEDS_PERMISSIONS)

        val square = MobilePaymentsSdk.authorizationManager()
        val current = square.authorizationState.isAuthorized &&
            square.location?.locationId == grant.locationId &&
            prefs.getString("token_id", null) == grant.tokenId
        if (current) return activated(grant)

        // Square needs the old sign-in cleared before it accepts a new one.
        square.deauthorize()
        authorizing = square.authorize(grant.accessToken, grant.locationId) { result ->
            when (result) {
                is Success -> activated(grant)
                is Failure -> {
                    prefs.edit().remove("last_active").remove("token_id").commit()
                    squareError = result.errorMessage
                    finish(State.SQUARE_FAILED)
                }
            }
        }
    }

    private fun activated(grant: ServerReply.Grant) {
        prefs.edit()
            .putString("token_id", grant.tokenId)
            .putString("place", "${grant.merchantName}, ${grant.locationName}")
            .putLong("last_active", System.currentTimeMillis())
            .commit()
        finish(State.ACTIVE)
    }

    private fun finish(next: State) {
        state = next
        busy = false
        authorizing = null
        val callbacks = waiting.toList()
        waiting.clear()
        callbacks.forEach { it() }
    }

    private fun deauthorize() {
        if (TerminalApp.isConfigured) MobilePaymentsSdk.authorizationManager().deauthorize()
    }

    private fun recentlyActive(): Boolean {
        val age = System.currentTimeMillis() - prefs.getLong("last_active", 0)
        return age in 0..24 * 60 * 60_000L
    }

    /** Created once per install. It proves this is the approved phone; the code alone does not. */
    private fun secret(): String = prefs.getString("secret", null) ?: run {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            .also { prefs.edit().putString("secret", it).commit() }
    }
}
