# ZBS Terminal

A basic Android card terminal on the Square Mobile Payments SDK 2.7.0. Enter an amount, press **Charge**, then tap a card or phone (NFC) or choose manual entry and key in the card number.

Square's screens collect all card data. This app never sees or stores a card number.

## Device codes

Each device shows its own code, such as `ZT-7K3FQ-9M2XA`, on the main screen and in Setup. Every sale carries it in Square: the note is `Terminal <code>` and the reference is `<code>-<sale ID>`. The code survives updates and reinstalls. A factory reset gives the device a new code.

The code identifies a device. It does not lock or authorize it.

## Go live

1. In [Square Developer Console](https://developer.squareup.com/apps), open the application and switch to **Production**.
2. Under **Mobile Payments SDK > Add Signature**, register package `com.zbspos.terminal` and the SHA-256 of the signing key. If you publish through Google Play, register the Play app signing key too.
3. Install the APK on a phone Square lists as compatible: Android 9+, NFC on, Developer options off, not rooted. Tablets cannot take taps.
4. In the app, open **Setup**. Grant permissions, then enter the application ID, access token and location ID.
5. Take one small real sale and refund it in Square Dashboard.

To change the application ID later, clear the app's storage in Android settings.

**Never commit an access token or the signing key to this repository.**

## Before giving it to other merchants

Typing in an access token suits a pilot on your own Square account. For other merchants, add a server that runs Square OAuth (`MERCHANT_PROFILE_READ`, `PAYMENTS_WRITE`, `PAYMENTS_WRITE_IN_PERSON`) and refreshes tokens, which expire after 30 days.

## Builds

Each push to `main` runs unit tests and lint, then builds the release APK and puts it, **unsigned**, on the `builds` branch (split into parts, because it is over 100 MB). It must be signed with the ZBS key before it will install. Signed APKs are under Releases. To build locally, use Android Studio with Android SDK 37 and Gradle 9.3.1.

Sandbox testing: run a debug build with a `sandbox-sq0idb-...` application ID to get Square's mock reader.

Not included: tips, refunds, sales history, receipt printing, surcharging, staff logins.
