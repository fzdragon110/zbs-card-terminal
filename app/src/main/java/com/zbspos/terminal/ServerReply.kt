package com.zbspos.terminal

import org.json.JSONObject

/** What the ZBS server says about this device. */
data class ServerReply(
    val status: Status,
    val checkNumber: String,
    val grant: Grant?,
) {
    enum class Status { WAITING, ACTIVE, DISABLED, MERCHANT_UNAVAILABLE }

    /** A 24-hour Square token for this device only. Handed to Square's SDK and never stored. */
    class Grant(
        val applicationId: String,
        val merchantName: String,
        val locationName: String,
        val locationId: String,
        val tokenId: String,
        val accessToken: String,
    )

    companion object {
        /** Throws if the reply is not one of ours, such as a Wi-Fi sign-in page. */
        fun parse(text: String): ServerReply {
            val json = JSONObject(text)
            val status = when (val name = json.getString("status")) {
                "pending" -> Status.WAITING
                "active" -> Status.ACTIVE
                "disabled" -> Status.DISABLED
                "merchant_unavailable" -> Status.MERCHANT_UNAVAILABLE
                else -> throw IllegalArgumentException("Unknown status $name")
            }
            return ServerReply(
                status = status,
                checkNumber = json.getString("checkNumber"),
                grant = if (status != Status.ACTIVE) null else Grant(
                    applicationId = json.getString("applicationId"),
                    merchantName = json.getString("merchantName"),
                    locationName = json.getString("locationName"),
                    locationId = json.getString("locationId"),
                    tokenId = json.getString("tokenId"),
                    accessToken = json.getString("accessToken"),
                ),
            )
        }
    }
}
