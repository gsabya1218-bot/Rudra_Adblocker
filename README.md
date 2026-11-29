# Rudra Ad Protector

Android 9+ local DNS filtering prototype. Public source repository for controlled technical testing.

## Safety model

- Protection starts only after the user taps Start and approves Android's VPN permission dialog.
- Rudra creates a split-tunnel VPN interface routing only DNS packets addressed to its private virtual DNS endpoint (10.111.0.2). It does not route general web traffic through a remote VPN.
- It does not change Wi-Fi, mobile-data, APN, or system-wide DNS settings.
- It does not request contacts, SMS, storage, accessibility, device-admin, or location permissions.
- Stopping/revoking the VPN closes the interface; Android restores normal routing.
- A persistent notification is shown while the service is active.
- Allowed DNS queries are sent to Cloudflare DNS-over-HTTPS (1.1.1.1 bootstrap). Cloudflare's resolver privacy policy applies.

## Important limitations

This alpha only processes IPv4 UDP DNS packets and a small local advertising-domain list. It does not yet support IPv6 packet interception, DNS-over-TCP, DNS-over-TLS, app-specific encrypted DNS, hard-coded IP ad calls, full malware scanning, or exploit prevention. It is not antivirus and cannot guarantee a phone cannot be hacked. A DNS blocklist is not a substitute for Android security updates or Play Protect.

It may conflict with another VPN. Android supports one active VPN service at a time. Do not enable Rudra alongside a work VPN or another ad-blocking VPN.

## Build

Requires JDK 17, Android SDK Platform 35 and Gradle 8.9:
```bash
gradle assembleDebug
gradle testDebugUnitTest
```

GitHub Actions builds debug and release variants and uploads temporary QA artifacts. These are not Play Store releases. No release signing key is stored in this repository.

## Manual test plan

1. Install only on a spare/test Android 9+ device first.
2. Start Rudra and accept the Android VPN consent dialog.
3. Confirm the ongoing notification and normal web/app connectivity.
4. Test ordinary DNS lookups and a domain from the local blocklist.
5. Stop Rudra; confirm normal connectivity returns immediately.
6. Revoke VPN permission from Android settings; confirm service exits safely.
7. Repeat on Wi-Fi and mobile data; test network handover and screen-off behavior.
8. Check app battery and memory use over at least 24 hours.
9. Test calls, messaging, banking apps, streaming and other VPN-dependent apps.
10. Do not share with family until real-device tests are completed.

## Release gate

A successful CI build and unit tests do not prove device safety. Before public APK distribution, complete Android emulator and physical-device tests for Android 9, 10, 11, 12, 13, 14 and 15/16 as available, including IPv6 leak and DNS behavior testing, background lifecycle, battery use, and uninstall/recovery.
