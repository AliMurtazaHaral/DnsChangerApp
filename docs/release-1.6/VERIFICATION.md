# Protex.B 1.6 verification — October 13, 2026

## Delivered artifact

- Signed bundle: `releases/Protex-B-1.6.aab`, 10,249,192 bytes.
- SHA-256: `C44623429715DAB36909F93EE059CF054666AA750DBD07CC5F592B7FEB450EE9`.
- Package `com.protex.b.dns`; version code 7; version name 1.6; target SDK 36; minimum SDK 24.
- Existing signing certificate SHA-256: `29F82A584E879018F0D94D184EF9BDFEADB3CBE46F873526866382B4B0502DDC`. No replacement key was created. Play Console must still confirm this is its registered upload certificate and code 7 has not already been used.
- Bundletool 1.18.3 validation passed. Jarsigner reported `jar verified`; its self-signed certificate/no timestamp warnings are recorded in `build/bundle-1.6-signature.txt`.

## Billing and SDK proof

The final AAB's `base/root/billing.properties` reports `version=9.1.0` and `billing_client=9.1.0`. Its manifest reports `com.google.android.play.billingclient.version=9.1.0`. The resolved release dependency graph contains Billing 9.1.0, AdMob 25.5.0 and UMP 4.0.0. No older Billing implementation is resolved. Evidence: `build/release-dependencies-1.6.txt` and `build/bundle-1.6-manifest.xml`.

The merged bundle has no Advertising ID or Android Ad Services permissions. This does not mean no SDK data collection; see DATA-SAFETY-AND-RELEASE.md.

## Completed checks

1. Clean release build passed, followed by a successful final incremental build after all source changes. Tasks: bundleRelease, assembleDebug, testDebugUnitTest, lintRelease. Logs: `build/release-1.6-build.log` and `build/release-1.6-final.log`.
2. All 35 unit tests passed: 6 plan-selection, 8 purchase-processing, 8 Connect/ad-gating, 5 entitlement, 7 DNS-packet and 1 existing example test. Zero failures or errors. XML reports: `app/build-verified/test-results/testDebugUnitTest`.
3. Release lint completed with zero errors and 115 warnings, mainly unused resources, hardcoded UI text, dependency/style and icon suggestions. These warnings remain; this is not a claim of an error-free app. Report: `app/build-verified/reports/lint-results-release.html`.
4. API 36 Google Play emulator smoke test: app opens without registration, ad-consent flow can be declined, home opens, explicit DNS disclosure and Android VPN permission work, and no-ad Connect reaches Connected.
5. Live DNS packets through the VPN: Google DNS resolved a normal domain and did not block the tested advertising domain. AdGuard resolved the normal domain and returned a blocking answer for doubleclick.net. Disconnect returned the UI to Disconnected. DNS implementation was preserved during the billing fixes.
6. Final debug build was reinstalled successfully. Premium screen handled unavailable Google Play with an explanatory message, unavailable prices and disabled Buy. Restore could be invoked without a crash; Settings remained usable and displayed Ad privacy choices, Free User and version 1.6, with no sign-in flow. No Protex.B crash was observed. The emulator had a System UI startup ANR before these checks; it was not an app crash.

Runtime checks used the debug variant with Google's test advertising IDs, not a production ad auction. The signed release AAB was structurally validated but has not been installed through a Play internal track. Whole-emulator network capture is not attributable solely to this app and does not prove all SDK payloads or retention behavior.

## Automated coverage versus outstanding Play tests

Automated tests cover no-ad immediate connection, dismissal/failure callbacks, duplicate taps, callback cancellation, entitlement-based ad suppression, frequency/expiry limits, pending purchases, acknowledgement failures, restore reconciliation inputs, exact base-plan selection and prepaid handling. These are local logic tests, not completed financial transactions.

Real purchase success, pending-to-paid completion, acknowledgement through Play, premium across reinstall, renewal, expiry, cancellation through the paid period, refunds and actual preloaded-ad dismissal on a licensed Play installation remain unverified. Test these with a license tester on an internal track before production. This emulator could not reach usable Play billing and cannot establish that the Console products are available to every intended customer.

Entitlements now depend on current Play ownership results rather than a saved premium Boolean, but independent server-side token/signature verification is not configured because no backend or public licensing key was supplied. This security limitation remains explicit.

The hosted privacy policy, Play Data safety/Ads/VPN declarations and listing corrections have not been submitted. See DATA-SAFETY-AND-RELEASE.md for the account-side actions and PRIVACY-POLICY.txt for replacement policy text. The AAB is an internal-testing candidate, not a guarantee of production readiness or Play approval.
