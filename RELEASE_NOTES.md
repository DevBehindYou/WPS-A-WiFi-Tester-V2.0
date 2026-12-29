# WPS/A Tester v1.2.0 (Draft Release Candidate — Unreleased)

**Status:** Release candidate in preparation from `master` at `7b35ea7` (PR #28 merged). Not yet signed with the production key, tagged, or published. `v1.1.0` remains the current official release.

Planned release metadata: package `com.wpsa.tester`, version code `4`, Android 7.0 (API 24) or later. Debug candidate installs separately as `com.wpsa.tester.debug`. The application manifest requests no `INTERNET` permission.

## What changed since v1.1.0

- **Before-and-after scan comparison** (PR #24) — Save one in-memory baseline for a fresh, unambiguous access point inside **Access Point Details** and compare advertised security (order-independent), WPS advertisement, channel/frequency, channel width, and signal strength with a signed delta against a strictly newer fresh observation of the same normalized BSSID. Keeps missing/cached/duplicate/different-AP states explicit, provides a Networks banner when the saved AP disappears, and clears on permission loss.
- **Channel overlap view** (PR #25) — Local, read-only spectrum overlap view from **Networks** covering 2.4, 5, and 6 GHz using nominal frequency intervals (primary frequency for 20 MHz, Android-reported centers for wider widths, split segments for 80+80 MHz, edge-touching distinct, invalid/missing metadata flagged unknown). Captures a frozen snapshot with observation age and cached status, localized in English, Spanish, and Italian, and explains that overlap alone cannot establish interference.
- **Opt-in signal history** (PR #26) — Track up to 30 fresh, unique, valid RSSI readings in memory for one selected access point across **Access Point Details** reopenings, preserving missing-AP gaps and distinct **Stop/Resume** pauses (with a Resume wait for a strictly newer observation). Exposes **Stop** and **Clear** from **Networks** when the tracked AP disappears, clears on permission loss or target change, and excludes history from logs, exports, and private summaries.
- **Multi-band comparison** (PR #27) — Read-only side-by-side comparison from **Networks** allowing explicit selection of two distinct access points on different known bands from a frozen scan snapshot. Reuses channel mapping and shared band/width rules, highlights differences only when both values are known, explains that matching names can belong to different hardware, exposes accessible `Role.RadioButton` selection state, and localizes English, Spanish, and Italian.
- **Connection health & guided router review** (PR #28) — Timestamped, on-demand **Connection health** panel in **Diagnostics** showing default route, Wi-Fi association (`SupplicantState.COMPLETED`, rechecked after reading `LinkProperties`), usable IPv4/IPv6 local address availability, and Android internet validation separately. Prefers network-scoped `NetworkCapabilities.getTransportInfo()` (API 29+) and refuses to attribute cellular or VPN validation to Wi-Fi. When only the network-scoped BSSID is redacted on synchronous Android queries, surfaces address availability and Android validation labeled **(default Wi-Fi)** while keeping `singleNetworkVerified = false` and explaining that AP identity remains unconfirmed. Includes an in-memory **Guided router review** manual checklist and frozen typed-allowlist **Preview review** separating Android observations from user-confirmed changes.

## Dataset provenance & licensing

Unchanged from v1.1.0: Wireshark `manuf` automated dataset (`Last-Modified: Fri, 25 Dec 2026 10:40:05 GMT`, `GPL-2.0-or-later`), packaged as `assets/oui-prefixes.tsv` with `assets/oui-NOTICE.txt`, `assets/oui-metadata.json`, `assets/oui-GPL-2.0.txt`, and `assets/oui-GPL-3.0.txt`. Legacy `vendor.db` remains excluded.

- `sourceCompressedSha256` (`wireshark-manuf-2026-12-25.gz`, `824,305` B): `ab04b8b50fcf82a37e91af334b23f9c1a7cf0149fcc8d94baa4999f55cfbcbd4`
- `sourceSha256` (uncompressed `manuf`, `3,211,537` B): `3f2d71a844f907de289a2e6e268ea08058cb3044d178845e8adc7f4ac21cbbad`
- `outputSha256` (`assets/oui-prefixes.tsv`, LF, `1,091,823` B): `094cfcb4fccea875ad588cc2901b3b8599cfd52ad649df45d2c8d273316ab9af`

## Candidate verification (debug only — pending production signing)

- **Debug candidate APK (`com.wpsa.tester.debug`, `versionCode 4`, `versionName 1.2.0`):** `20,412,404` B, SHA-256 `0a74bfda06e20753718554827aedf323c094dae37f3e54cfbb25214df95a5503`
- **Debug AndroidTest APK:** `1,178,526` B, SHA-256 `dbd7e88320e5c3ff8ebe504d2efb259b55d0aba44d003e62ac0263ca48ccf0b9`
- **Checks:** `git diff --check` clean; `lintOpenDebug` `0` errors / `99` warnings; `testOpenDebugUnitTest` `21` suites / `117` tests / `0` failures; `HAS_INTERNET_PERMISSION=False`; `HAS_VENDOR_DB=False`.
- **Xiaomi `23076RN4BI` (Android 14 / API 34, gesture nav, settings preserved):** full suite `OK (31 tests)` at `440 dpi / 1.0x`; compact cross-feature suite `OK (23 tests)` at `540 dpi / 1.3x` (`ScanComparisonUiTest`, `ChannelOverlapUiTest`, `SignalHistoryUiTest`, `MultiBandComparisonUiTest`, `ConnectionHealthUiTest`, `PrivateDiagnosticSummaryUiTest`); live 5-tab check confirmed **Networks** (overlap & compare-bands buttons), **Diagnostics** (connection health panel, redacted-BSSID note, zero-leak **Preview review**), **Logs**, and **Settings** (`Version 1.2.0`, `com.wpsa.tester.debug`). Live **Access Point Details** was not opened during the 5-tab smoke pass because system Location was off (`location_mode=0`, left unchanged).

## Known limits and planned sequence

- Live WPS router sessions, root-dependent operations, captive portal, local-only Wi-Fi, IPv4/IPv6-only, mid-read route changes, cellular/VPN defaults, unredacted `VERIFIED_NETWORK_SCOPED`, live permission revocation, API 24–30 hardware, three-button navigation, and wide-screen `NavigationRail` layouts remain outside this candidate’s physical device coverage.
- Planned publication order once dates are set by the maintainer: `v1.2.0` → `v1.2.1` → `v1.3.0` → `v1.3.1` (3–4 days between publications). Production signing, upgrade testing over `v1.1.0`, tagging, and GitHub Release publication require explicit maintainer authorization.

## Support development

Optional contributions help fund Android device and router compatibility testing. [Support WPS/A Tester on Ko-fi](https://ko-fi.com/devbehindyou)

---

# WPS/A Tester v1.1.0

Released **26 December 2026 (UTC)** · [GitHub release](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/tag/v1.1.0) · [Source at `2f3e82e`](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/tree/v1.1.0)

**[Download the signed APK](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.1.0/WPS-A-Tester-v1.1.0.apk)** (2.18 MiB) · [SHA256SUMS.txt](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.1.0/SHA256SUMS.txt) · [Wireshark source archive](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.1.0/wireshark-manuf-2026-12-25.gz)

Requires Android 7.0 (API 24) or later. Package `com.wpsa.tester` (version code 3). Debug builds continue to install separately as `com.wpsa.tester.debug`. The application manifest requests no `INTERNET` permission.

## What changed

- **Access Point Details (read-only)** — Inspect band, channel, channel width, signal strength, and last observation time using existing Android scan results (no root or extra scan required). Unknown or unmapped values (such as off-grid frequencies) display as `Unknown`, and cached observations remain clearly labeled.
- **Advertised vs. connected security** — Compare what an access point advertises with what Android reports for the active connection on Android 12+ (API 31+). Observed connection modes appear only when Android reports a matching non-redacted BSSID; use **Refresh connection** to re-read connection state on demand with a visible timestamp.
- **Compatibility & missing-data guidance** — Clearer read-only guidance for Wi-Fi off, Location off, missing or revoked precise Location permission, cached/unverified scan results, API < 31 limitations, and missing device-side WPS evidence. Returning from Android Settings refreshes Diagnostics Wi-Fi/Location flags without automatically re-running full root diagnostics. WPS advertisement, device support, and session outcome are displayed separately.
- **Private diagnostic summary preview** — Preview and copy an identifier-free, vendor-free plain-text summary directly from **Access Point Details** using a strict typed allowlist (band, channel, width, signal, freshness, security labels, WPS compatibility statuses, and Android API level). Preview and **Copy** use the same frozen snapshot; **Cancel** and Back/dismiss leave the clipboard untouched.
- **Offline likely manufacturer lookup** — Read-only **Likely manufacturer** row in **Access Point Details** backed by a sanitized offline Wireshark `manuf` dataset (`GPL-2.0-or-later`, compatible with `AGPL-3.0`, 58,726 entries across 24/28/36-bit prefixes). Rejects invalid, multicast, zeroed, and Android-redacted addresses, labels locally administered addresses explicitly, and excludes manufacturer names from copied diagnostic summaries. Legacy `vendor.db` remains excluded.
- **Phone layout fix** — Fixed double status-bar inset on the phone navigation scaffold across Networks, Diagnostics, Logs, and Settings (PR #17).
- **Documentation** — Clarified in README that ordinary Wi-Fi scanning works without root while advanced diagnostics depend on device support and root access (PR #15).

## Dataset provenance & licensing

- **Source:** Wireshark `manuf` automated dataset (`Last-Modified: Fri, 25 Dec 2026 10:40:05 GMT`, `GPL-2.0-or-later`), assembled from IEEE Registration Authority public registries.
- **Packaged notices & license texts:** `assets/oui-NOTICE.txt`, `assets/oui-metadata.json`, `assets/oui-GPL-2.0.txt`, `assets/oui-GPL-3.0.txt`.
- **Checksums:**
  - `sourceCompressedSha256` (`wireshark-manuf-2026-12-25.gz`, `824,305` B): `ab04b8b50fcf82a37e91af334b23f9c1a7cf0149fcc8d94baa4999f55cfbcbd4`
  - `sourceSha256` (uncompressed `manuf`, `3,211,537` B): `3f2d71a844f907de289a2e6e268ea08058cb3044d178845e8adc7f4ac21cbbad`
  - `outputSha256` (`assets/oui-prefixes.tsv`, LF, `1,091,823` B): `094cfcb4fccea875ad588cc2901b3b8599cfd52ad649df45d2c8d273316ab9af`

## v1.1.0 verification

| SHA-256 | Digest |
| --- | --- |
| Signed APK | `1d86a10aaea4e7301cf468292d7bd6604df07b8ac58aec35c71cb893d1521d03` |
| Signing certificate, unchanged from v1.0.1 | `eb628594f042128b1d257aab88a8cd13e227aed49eea72076cddce6cc04b39f6` |

Verify the APK against `SHA256SUMS.txt` before installing. If the official v1.0.1 APK is already installed, choose **Update** to keep your settings.

The signed APK installed over v1.0.1 on a Xiaomi 23076RN4BI running Android 14 (API 34). Android preserved the original installation time and the Light theme. The installed APK matched the published SHA-256. Startup, Settings, Developer, Logs, read-only Access Point Details, and the private summary preview passed the device checks. The app recorded no crashes during that check.

All 73 JVM tests passed on the candidate. Release lint reported 0 errors and 87 warnings. The public APK, source archive, and checksum file were re-downloaded and verified. [Post-merge Android CI](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/actions/runs/51831877759)

## Known limits and follow-up releases

- Live WPS router sessions and root-dependent operations remain outside v1.1.0 verification.
- The physical device test covered Android 14 with gesture navigation. The debug candidate’s compact layout was checked at a simulated 320 dp with large text. Older Android hardware, three-button navigation, and wide-screen devices remain outside this release’s device coverage.
- Later roadmap versions (`v1.2.0`, `v1.2.1`, `v1.3.0`, `v1.3.1`) remain planned follow-up releases.

## Support development

Optional contributions help fund Android device and router compatibility testing. [Support WPS/A Tester on Ko-fi](https://ko-fi.com/devbehindyou)

---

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
