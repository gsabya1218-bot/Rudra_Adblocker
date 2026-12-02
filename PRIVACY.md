# Rudra Ad Protector — Privacy Notice

Last updated: December 2, 2026

## Information handled on your device

Rudra creates a local Android VPN interface to receive DNS requests for filtering. It compares requested domain names against a small on-device blocklist. Rudra's current design does not send browsing history or app-scan results to a Rudra-operated server.

The app's permission-review and app-install event history and the user's custom allowed-domain list are stored locally on your device. Custom allowed domains are used only to bypass matching entries in Rudra's local DNS blocklist.

Optional family controls store child nicknames, approved app package names, parent PIN verification hashes, a salted recovery-code hash, and parent-set daily app limits locally. If the parent enables Android Usage Access, Rudra reads per-app foreground-use totals for the current day on-device. On a device where Rudra has been explicitly provisioned as Android Device Owner, it can use Android Lock Task Mode and suspend approved apps after their configured daily limits. Rudra does not upload child profiles, usage totals, PINs, recovery codes, or app allowlists to a Rudra-operated server. The one-time recovery code is shown to the parent and should be stored offline.

## DNS resolver

DNS requests for domains that are not blocked are forwarded to Cloudflare DNS over HTTPS at cloudflare-dns.com (1.1.1.1). Cloudflare receives the DNS query and processes it under its own privacy policy and retention practices. Please review Cloudflare's current privacy documentation before enabling protection.

## VPN permission

Android displays its system VPN consent prompt. Rudra needs this permission to receive DNS packets through a local VPN interface. Rudra does not provide a remote VPN server and does not route general web traffic through a Rudra-operated service.

## App review

The optional app review checks selected permissions and installation-source information for visible launchable apps. Results are indicative only, are stored locally, and do not establish whether an app is malware or safe.

## Limitations

The current packet engine processes IPv4 UDP DNS only. It does not currently intercept IPv6 DNS, DNS-over-TCP, DNS-over-TLS, or app-specific encrypted DNS. DNS filtering is not antivirus protection. It cannot inspect encrypted app traffic, detect every malicious app, or guarantee that all advertising is blocked. Some games may lose rewarded-ad functionality or other features while filtering is active.

## Contact

A public support contact must be added by the publisher before broad distribution. Do not publish this notice as a complete legal privacy policy until a verified contact and final data-flow review have been added.
