# WPS/A Tester v1.0.1

Released **21 December 2026 (UTC)** · [GitHub release](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/tag/v1.0.1) · [Source at `0ff2d7e`](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/tree/v1.0.1)

**[Download the signed APK](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.0.1/WPS-A-Tester-v1.0.1.apk)** (1.67 MiB) · [SHA256SUMS.txt](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.0.1/SHA256SUMS.txt)

Requires Android 7.0 or later. The release uses `com.wpsa.tester` (version code 2) and the same signing certificate as v1.0.0. To keep your preferences, install the verified APK over the previous official release.

## What changed

- **Privacy** — Preview reports before copying, filter copied logs and keep PINs and hardware addresses out of exports.
- **Wi-Fi scans** — See when Android returns stale results, lacks permissions or cannot identify a security mode. The scanner uses Android’s Wi-Fi APIs. Root checks are a separate action.
- **Connection status** — The app checks for a new association and a local IP address. Android’s internet validation appears separately.
- **Session controls** — The app applies the timeout, screen wake and verbose logging settings. Cancellation requests cleanup, but a timeout cannot guarantee that an external process stopped.
- **Settings → Developer** — Find the project on GitHub, visit the developer’s website or [support development on Ko-fi](https://ko-fi.com/devbehindyou).
- **Packaging** — Debug builds now install separately as `com.wpsa.tester.debug`. The release excludes the unused vendor database.

## Verification

| SHA-256 | Digest |
| --- | --- |
| Release APK | `9cf085e8e10838a41118c4a2f3d6dd335fa6f7664aff867eafb42221a63a8457` |
| Signing certificate | `eb628594f042128b1d257aab88a8cd13e227aed49eea72076cddce6cc04b39f6` |

The signed update installed over v1.0.0 on a Xiaomi 23076RN4BI running Android 14 (API 34) and retained the selected theme. Startup, Settings, the Developer dialog and Logs passed the device checks. All 32 JVM tests passed. Release lint reported 0 errors and 94 warnings.

See the [verification report](docs/V1.0.1-VERIFICATION.md) for the test scope, including the limits of device testing. Live router sessions and root-dependent operations remain unverified.

# WPS/A Tester v1.0.0

## Highlights

- Complete WPS/A Tester rebrand and clean architecture migration
- Modern Material 3 interface with dark-first theme and custom typography
- Root-aware Wi-Fi diagnostics with fallback shell scanner
- Nearby Wi-Fi scanning with 2.4 GHz, 5 GHz, and 6 GHz spectrum indicators
- WPS Push Button Configuration (PBC) and authorized PIN workflows
- Real-time WPS state machine with timeout enforcement
- Comprehensive device diagnostics (SELinux, root provider, network interfaces, driver sockets)
- In-memory bounded runtime log viewer with severity filters and credential redaction
- Light / Dark / System themes
- Adaptive mobile and landscape navigation layouts

## Platform & Compatibility

- **minSdk**: 24 (Android 7.0 Nougat)
- **targetSdk**: 36 (Android 16 / API 36)
- **Application ID**: `com.wpsa.tester`
- **Source Package**: `com.wpsa.tester`
- **Native Architectures**: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`

## Release Verification

- **Signed Production Release**: Signed using RSA 4096-bit release key
- **Signing Scheme**: APK Signature Scheme v2
- **Certificate SHA-256**: `eb628594f042128b1d257aab88a8cd13e227aed49eea72076cddce6cc04b39f6`
- **Code Shrinking & Obfuscation**: R8 enabled
- **Resource Shrinking**: Enabled (unused resources removed)
- **Debuggable**: `false`
- **Physical Device Validation**: Completed on physical Android hardware running Android 14 / API 34
- **Update Compatibility**: Seamless over-the-air update capability verified

## Authorized Use

WPS/A Tester is intended strictly for evaluating, testing, and troubleshooting Wi-Fi networks and routers that you own or are explicitly authorized to assess.
