# Rudra Ad Protector

Rudra is an Android 9+ local DNS-filtering app for people who want a simple, transparent way to filter a small list of known advertising and tracking domains.

## What it does

- Uses Android's user-approved VPN permission to create a local DNS filtering interface.
- Sends allowed DNS queries to Cloudflare DNS over HTTPS (1.1.1.1).
- Lets users add and remove custom allowed domains. An allowed domain and its subdomains bypass the local blocklist.
- Keeps the app-install and permission-review event history and custom allowed-domain list on the device.
- Offers a basic review of visible launchable apps and selected risky permissions.
- Lets the user start and stop protection at any time.

## What it does not do

- It is not a full-device remote VPN, antivirus, malware scanner, banking shield, or exploit blocker.
- It cannot guarantee that all ads are blocked. Ads delivered from the same domains as app content, hard-coded IP addresses, encrypted DNS, IPv6 paths, or other unsupported transports may bypass filtering.
- The current packet engine processes IPv4 UDP DNS only. IPv6, DNS-over-TCP, DNS-over-TLS, and app-specific encrypted DNS interception are not supported.
- Some games rely on ad networks for rewarded content. Filtering may affect rewards, login, or game features; stop Rudra if a feature breaks.
- The app scan is permission screening, not malware detection, and checks visible launchable apps rather than every installed package.

## DNS and privacy

Rudra does not operate a Rudra remote VPN server. Allowed DNS requests are forwarded to Cloudflare DNS over HTTPS. Cloudflare's resolver privacy policy applies to those requests. Rudra's event history and custom allowlist are stored locally; the app does not upload them to a Rudra server.

See [PRIVACY.md](PRIVACY.md).

## Android and release

- Minimum Android version: Android 9 (API 28).
- Target SDK: 35.
- Android's VPN consent prompt is required.
- Only one Android VPN can be active at a time; Rudra may conflict with another VPN.
- CI debug APKs are for testing. They are not signed Play Store release builds.

## Distribution and store-policy note

Rudra's current cross-app DNS filtering can affect advertising in other apps. Google Play's Device and Network Abuse policy prohibits apps that block or interfere with another app displaying ads. Do not submit this feature set to Google Play without a policy-compliant product redesign and a fresh policy review. APK distribution also requires clear disclosures, a trustworthy download source, and real-device testing.

## Build

Requires JDK 17, Android SDK Platform 35 and Gradle 8.9:
```bash
gradle assembleDebug
gradle testDebugUnitTest
gradle lintDebug
```

## Release gate

A successful CI build does not prove device safety. Test on physical Android 9–16 devices where available, including Wi-Fi/mobile handover, IPv6 behavior, battery use, VPN revocation, network recovery, games, banking apps, and uninstall. Do not claim that Rudra prevents hacking or guarantees ad removal.
