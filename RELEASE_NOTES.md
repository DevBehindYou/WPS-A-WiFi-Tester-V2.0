# WPS/A Tester v1.0.1 · candidate

- Add a Developer popup below About in Settings with optional Ko-fi support and external profile links.

- Protect PINs, filter copied logs, preview reports and omit hardware addresses from exports.
- Distinguish modern Wi-Fi advertisements, unknown security, stale results and permission failures.
- Make root checks explicit on the scanner and require method-specific evidence before offering a session.
- Check for a new association and local IP before reporting a connection. Display internet validation separately.
- Apply the session deadline, cancellation, display wake and verbose logging settings.
- Separate the debug package from production and exclude the unused vendor database from packaging.
- Production version code 2. This entry describes source changes. Release signing, distribution and update acceptance are separate steps.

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
