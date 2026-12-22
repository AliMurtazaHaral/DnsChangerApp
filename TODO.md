# Fix Plan - Buttons Not Working

## Root Cause: 
- VPN service `isRunning` flag never set to `true`, so UI always shows disconnected
- Missing `FOREGROUND_SERVICE_SPECIAL_USE` manifest permission causing silent crash on Android 14+
- BillingManager initialized in `onCreateView` with `requireContext()` can crash the fragment






## Tasks

- [x] 1. **DnsVpnService.kt** - Set `isRunning = true` after VPN interface successfully established
- [x] 2. **AndroidManifest.xml** - Add missing `FOREGROUND_SERVICE_SPECIAL_USE` permission  
- [x] 3. **PremiumSubscriptionFragment.kt** - Move BillingManager to `onCreate()`, add null safety for billing calls
- [x] 4. **SubscriptionPlansFragment.kt** - Move BillingManager to `onCreate()`, add null safety for billing calls
- [x] 5. **HomeFragment.kt** - Add `isAdded` safety checks in lifecycle methods, use `getString()` instead of `requireContext().getString()`
- [x] 6. ✅ **BUILD SUCCESSFUL** - All fixes compile without errors

## Summary of Changes

### 1. DnsVpnService.kt
- **Critical fix**: Added `isRunning = true` inside `startVpn()` right after `builder.establish()` succeeds.
- Without this, `isServiceRunning()` always returned `false`, so the HomeFragment switch always showed "Disconnected" and the UI never updated when VPN was actually running.

### 2. AndroidManifest.xml
- Added missing `<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />` 
- On Android 14+, `startForegroundService()` with `foregroundServiceType="specialUse"` requires this permission, otherwise the service silently fails to start.

### 3. & 4. PremiumSubscriptionFragment.kt & SubscriptionPlansFragment.kt
- Moved `BillingManager` initialization from `onCreateView()` to `onCreate()` with `requireActivity().applicationContext`
- Changed `billingManager` from `lateinit var` to nullable `BillingManager?` with null-safety checks
- Added try-catch guard so BillingManager failures don't prevent fragment from rendering

### 5. HomeFragment.kt
- Added `if (!isAdded) return` guard in `onResume()`, `syncUiWithServiceState()`, and `updateUiToConnected()`
- Changed `requireContext().getString()` to `getString()` (uses Fragment's context) to avoid potential crashes when fragment is detached

