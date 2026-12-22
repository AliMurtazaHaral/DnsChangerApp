# Protex.B 1.4 (version code 5)

Only the AdGuard button now uses AdGuard filtering DNS over HTTPS (dns.adguard-dns.com, bootstrap addresses 94.140.14.14 and 94.140.15.15). Google DNS, Cloudflare, and OpenDNS retain their prior Google DNS behavior. All button names are unchanged. AdGuard has its own first-use disclosure; existing Google consent does not imply AdGuard consent. Subscription behavior is unchanged.

DNS filtering blocks supported ad/tracker domains, not every ad or requests from apps that bypass system DNS. Official endpoint information: https://adguard-dns.io/en/public-dns.html

The following sections describe the previous 1.3 release and its verification history.
# Protex.B release 1.3 (version code 4)

Package: com.protex.b.dns. This update retains the existing release signing key and subscription product IDs: premium_weekly, premium_monthly, premium_6months, premium_yearly.

All four DNS buttons retain their names and use Google DNS over HTTPS. The app requests consent before enabling the Android VPN. Only DNS traffic is routed through the local tunnel; it is not a full-traffic privacy VPN and does not block ads in other apps.

Subscription prices and recurring base-plan offer tokens come from Google Play. Pending payments do not enable Premium. Confirmed purchases are acknowledged, restored on refresh, and remove in-app ads. The local entitlement cache expires after 24 hours without verification and is excluded from backups. Purchase verification is currently client-side; there is no Google Play server verifier or real-time developer notification integration in this project.

## Building

Use JDK 21, the checked-in Gradle wrapper, and the Android SDK configured in local.properties. Keep keystore.properties and the existing signing key private. Never generate a replacement key for this existing app.

Run assembleRelease, bundleRelease, testDebugUnitTest, and lintRelease for the app module. This Windows machine requires JAVA_TOOL_OPTIONS to set jdk.net.unixdomain.tmpdir and java.io.tmpdir to the existing build/jtmp directory. The verification build uses build/verified-build.gradle to place outputs in app/build-verified, avoiding Windows locks on previous build outputs.

## Before production rollout

The previous local version was 3, so this build uses version code 4. The source cannot show versions uploaded separately to Play Console: ensure 4 exceeds every uploaded version, or rebuild with -PreleaseVersionCode set to a higher integer.

Install through a Play internal test track and verify each configured product/base plan, successful payment, pending payment, cancellation, restore, expiration, and ad removal using license testers. These account-side settings cannot be verified from source code. Verify that Play Console accepts the existing upload certificate, and complete the VPN declaration, Data safety, ads declaration, and public privacy-policy URL consistently with the app's Google DNS and AdMob disclosures.

## Verified release files

- releases/Protex-B-1.3.apk: signed installable APK.
- releases/Protex-B-1.3.aab: signed Play upload bundle.
- releases/SHA256SUMS.txt: file hashes.

Verification completed on September 9, 2026: assembleRelease and bundleRelease succeeded; 13 unit tests passed; release lint reported zero errors (warnings remain); APK signature and 16 KB alignment checks passed. Certificate SHA-256: 29f82a584e879018f0d94d184ef9bdfeadb3cbe46f873526866382b4b0502ddc, matching the previous local release.

The exact release APK installed successfully on the Android 16 emulator. Each of Google DNS, Cloudflare DNS, AdGuard DNS, and Open DNS connected, returned a direct DNS response with a successful result and answer records via the virtual DNS address, and disconnected successfully. Display names were retained. No AndroidRuntime crash was logged during these checks. Earlier checks also verified disclosure cancellation and the Google Play connection-error state. Successful real subscription payments were not tested; use the internal-track checks above before production rollout.


## Version 1.4 verification (September 15, 2026)

The signed APK installed on Android 16. Selecting AdGuard showed the provider-specific disclosure, connected, blocked doubleclick.net with a 0.0.0.0 DNS answer, and resolved google.com normally. Switching the active VPN to Google resolved the same advertising domain without filtering; disconnect passed. No AndroidRuntime crash was logged during these checks. All 13 unit tests passed, including coverage that only AdGuard uses the filtering endpoint. Release lint: zero errors. APK signature and alignment checks passed.

Deliverables: releases/Protex-B-1.4.apk and releases/Protex-B-1.4.aab. Version code 5. Existing signing key retained.
