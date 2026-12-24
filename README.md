# ZBS Terminal

A basic Android card terminal on the Square Mobile Payments SDK 2.7.0. Enter an amount, press **Charge**, then tap a card or phone (NFC) or choose manual entry and key in the card number.

Square's screens collect all card data. This app never sees or stores a card number.

## How a device is bound

1. On first launch the app shows a **device code**, such as `ZT-7K3FQ-9M2XA`, and a six-digit **check number**.
2. ZBS compares both in the admin page, then approves the device for one merchant and location.
3. The ZBS server gives the device its own Square token, which lasts 24 hours and is renewed automatically. Nobody types a token.
4. ZBS can turn off any single device. Its Square token is ended at once and the app stops charging.

The app checks with the server before every sale. If the server can't be reached, a device that was approved within the last 24 hours keeps working.

The code survives updates and reinstalls, but a reinstalled app needs approval again. A factory reset gives the device a new code. Every sale carries the code in Square: the note is `Terminal <code>` and the reference is `<code>-<sale ID>`.

## Requirements

A phone Square lists as compatible: Android 9+, NFC on, Developer options off, not rooted. Tablets cannot take taps.

Square Developer Console needs package `com.zbspos.terminal` and the SHA-256 of the signing key under **Mobile Payments SDK > Add Signature**.

## Builds

Each push to `main` runs unit tests and lint, then builds the release APK and puts it, **unsigned**, on the `builds` branch (split into parts, because it is over 100 MB). It must be signed with the ZBS key before it will install. Signed APKs are under Releases.

GitHub builds include the live ZBS server address; the repository variable `SERVER_URL` overrides it. Local builds without `SERVER_URL` ask for the address in Setup. To build locally, use Android Studio with Android SDK 37 and Gradle 9.3.1.

**Never commit an access token or the signing key to this repository.**

Not included: tips, refunds, sales history, receipt printing, surcharging, staff logins.
