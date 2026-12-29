<div align="center">

<img src="docs/images/icon.png" width="96" height="96" alt="WPS/A Tester App Icon" />

# WPS/A Tester
### Modern Android Wi-Fi Security Diagnostic & WPS Audit Utility

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%20--%2016%20(API%2024--36)-green.svg)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Language-Kotlin%202.3-purple.svg)](https://kotlinlang.org)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20%7C%20Material%203-blue.svg)](https://developer.android.com/jetpack/compose)
[![Architecture](https://img.shields.io/badge/Architecture-MVVM%20%2F%20Hilt-orange.svg)](https://developer.android.com/topic/architecture)
[![Privacy](https://img.shields.io/badge/Privacy-Local%20%7C%20Zero%20Telemetry-success.svg)](PRIVACY_POLICY.md)
[![Purpose](https://img.shields.io/badge/Purpose-Wi--Fi%20Security%20Testing%20Only-red.svg)](TERMS_AND_CONDITIONS.md)

**[Download WPS/A Tester v1.1.0 for Android](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.1.0/WPS-A-Tester-v1.1.0.apk)** · 2.18 MiB · Android 7.0 or later

[GitHub release](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/tag/v1.1.0) · [Release notes](RELEASE_NOTES.md) · [SHA256SUMS.txt](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.1.0/SHA256SUMS.txt) · [Wireshark source archive](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.1.0/wireshark-manuf-2026-12-25.gz)

<p align="center">
  <b>WPS/A Tester</b> is a high-performance, open-source Android security diagnostic utility engineered natively with <b>Jetpack Compose</b> and <b>Material 3</b>. It is designed specifically for system administrators, network engineers, and security researchers to audit Wi-Fi Protected Setup (WPS) implementations, verify router push-button configurations, and diagnose wireless networking subsystems. Nearby Wi-Fi scanning works without root using Android permissions, while some advanced diagnostics and authorized WPS operations depend on device support and root access.
</p>

[Key Features](#-full-features--functions) • [Screenshots](#-visual-walkthrough--screenshots) • [Legal Warning](#-strict-warning--legal-disclaimer) • [Roadmap & Support](#upcoming-features-and-support) • [Privacy Policy](PRIVACY_POLICY.md) • [Building](#-building-from-source) • [Attribution](#-license--attribution)

</div>

## Install or update to v1.1.0

Compare the downloaded APK’s SHA-256 with the value below before installing. If you already have the official v1.0.1 installed, open the verified APK and choose **Update** to keep your settings. The debug app installs separately.

```text
1d86a10aaea4e7301cf468292d7bd6604df07b8ac58aec35c71cb893d1521d03
```

The signed update from v1.0.1 retained the Light theme on a Xiaomi 23076RN4BI running Android 14. We checked startup, Settings, Developer, Logs, Access Point Details, and the private summary preview. [v1.1.0 verification](RELEASE_NOTES.md#v110-verification)

---

# ⚠️ STRICT WARNING & LEGAL DISCLAIMER

> ### 🛑 CRITICAL NOTICE: AUTHORIZED TESTING & EVALUATION PURPOSES ONLY
>
> **WPS/A Tester is intended solely and strictly for testing Wi-Fi network security, evaluating router WPS configuration weaknesses, and conducting authorized administrative diagnostics.**
>
> **YOU MAY ONLY USE THIS APPLICATION ON WIRELESS NETWORKS AND CLIENT HARDWARE THAT YOU PERSONALLY OWN OR FOR WHICH YOU HAVE OBTAINED FORMAL, EXPLICIT, WRITTEN AUTHORIZATION FROM THE RIGHTFUL OWNER.**
>
> Auditing, interacting with, or attempting authentication handshakes against third-party wireless infrastructure without authorization is strictly prohibited and constitutes a criminal offense under computer crime legislation, including:
> - **United States**: The Computer Fraud and Abuse Act (CFAA), 18 U.S.C. § 1030
> - **United Kingdom**: The Computer Misuse Act 1990
> - **European Union**: Directive 2013/40/EU on attacks against information systems
> - **International**: Applicable local, municipal, national, and international cybersecurity laws
>
> **Violators are subject to severe civil liability and criminal penalties, including substantial monetary fines and imprisonment.**
>
> The developers, contributors, and copyright holders of this project **expressly disclaim all liability** for damages, system downtime, network disruption, or legal consequences resulting from the use or misuse of this software.
>
> For full legal terms, consult [TERMS_AND_CONDITIONS.md](TERMS_AND_CONDITIONS.md).

---

## Upcoming Features and Support

### ❤️ Support the Development

**WPS/A Tester has passed 600 APK downloads.** Thank you to everyone who tried it, shared it, or took the time to report a problem.

I’m [Ashutosh Sharma (DevBehindYou)](https://www.devbehindyou.com), the independent maintainer of [WPS/A Tester on GitHub](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0). A Wi-Fi check can work on one Android phone and give a different result on another. Your support helps me cover the time and equipment needed to reproduce those differences, test fixes on real routers, and keep the app free and open source.

**[☕ Support WPS/A Tester on Ko-fi](https://ko-fi.com/devbehindyou)**

Contributions are optional. You can also [report a compatibility issue](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/issues/new) with your phone model, Android version, app version, and what you expected to see. Please leave out network names, hardware addresses, PINs, passwords, and raw logs.

> **v1.2.0 release candidate is in preparation.** v1.1.0 remains the current published release. Planned follow-up order is v1.2.0 → v1.2.1 → v1.3.0 → v1.3.1 (3–4 days between publications once scheduled; no release dates are set yet). [Share feedback or request a feature](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/issues/new).

### v1.1.0 — Router details and security modes

*My router offers WPA3. Which mode did my phone actually use?*

| Included in v1.1.0 | What you can check |
| --- | --- |
| Router details without root | See the selected access point’s band, channel, channel width, signal and last observation in one place. |
| Advertised vs. connected security | Compare the modes offered by your router with the mode Android reports for your current connection, including WPA2/WPA3 transition networks. |
| WPS compatibility | See what the scan observed and what device evidence is available. The read-only detail view reports the session outcome as unavailable. |
| Device compatibility guide | Find out whether a missing result comes from permissions, an Android limitation or unavailable device support. |
| Offline vendor lookup | Identify a likely manufacturer from a local reference list when available, with an explicit unknown state. |
| Private diagnostic summaries | Preview and share a short report that excludes credentials and network identifiers. |

### v1.2.0 — Compare changes and troubleshoot coverage

*I changed a router setting. Did it help?*

- **Before-and-after checks** — Compare two observations of the same access point and highlight changes in security modes, WPS advertisements, channel and signal.
- **Channel overlap view** — See which nearby Wi-Fi channels overlap on 2.4, 5 and 6 GHz, with scan age shown alongside the chart.
- **Signal history** — Follow signal changes as you move a router or walk between rooms.
- **Multi-band comparison** — Compare the bands of your own network side by side and spot differences in their advertised settings.
- **Connection health** — Distinguish a Wi-Fi association, a usable local address and Android’s internet validation.
- **Guided configuration review** — Get a checklist of settings to confirm in your router’s admin panel and a local report of what changed.

### v1.2.1 — WPA3 security details

*My router advertises WPA3. How is my phone connected, and can it fall back to WPA2?*

| Proposed feature | What you could check |
| --- | --- |
| SAE and PSK | See which authentication methods the router advertises and, when Android reports it, whether your phone used WPA3-Personal (SAE) or WPA2-Personal (PSK). |
| Protected Management Frames (PMF) | Check whether the access point requires, allows or disables PMF and whether the current connection uses it, when available. |
| WPA2/WPA3 transition mode | Spot access points offering both modes so you can review whether you still need WPA2 compatibility. |
| Transition Disable | On supported devices, see whether the network has signaled your phone to stop falling back to WPA2. |

These checks would only read network advertisements and connection details. Missing information would appear as **Unknown**. The app would never force a downgrade or change the network’s security mode.

### v1.3.0 — Wi-Fi Easy Connect readiness and rogue access point alerts

#### Wi-Fi Easy Connect (DPP)

*Can I use Easy Connect to set up another device on this network?*

- **Router support** — Check whether the selected access point advertises Wi-Fi Easy Connect, also called Device Provisioning Protocol (DPP).
- **Phone support** — See whether your phone can act as a DPP configurator to help another device join the network.
- **Known limitations** — Review links to published advisories for DPP implementations in `hostapd` and `wpa_supplicant` alongside the compatibility result.

#### Possible evil twin alerts

*Several access points share my network’s name. What looks different?*

- **Duplicate names** — Flag a network name (SSID) that appears under multiple access point identifiers (BSSIDs).
- **Differences to review** — Highlight mismatched security modes, different channels or sudden changes in signal strength.
- **Passive checks** — Use existing Android scan results without sending additional probes, connecting to a flagged access point or trying to identify its operator.

Mesh systems and multi-band routers can share one network name. An alert would prompt you to review the differences. It would never establish that someone is impersonating your router.

### v1.3.1 — Read-only firmware advisories

*Has anyone published a security advisory for my router’s firmware version?*

| Proposed feature | What you could check |
| --- | --- |
| Vendor, model and firmware lookup | Use detected details where available or enter them manually to look for matching public CVE, NVD and CERT records. |
| Clear results | See **No matching advisory found** when the lookup returns no match. The app would explain that a missing result cannot establish that the router is unaffected. |
| Original advisories | Follow links to the vendor’s or CERT’s own guidance. The app would neither bundle nor fetch exploit code or default credentials. |

### Outside the roadmap

All releases exclude WPS PIN brute-forcing, Pixie Dust and WCF attacks, default PIN databases, backdoor generation, and credential harvesting, interception or exfiltration. The app will never attempt to join or act on a network without authorization.

### More ideas for future releases

These ideas are open for feedback and have no assigned version.

- **Mesh roaming timeline** — Show when your phone switches between access points as you move through your home.
- **Room-by-room coverage map** — Label measurements on a floor plan you provide, with no GPS tracking or cloud upload.
- **Guest network comparison** — Compare the security modes advertised by your main and guest networks and flag differences for review.
- **Offline demo mode** — Explore sample router configurations and learn what each result means without connecting to a router.

---

## 🎯 Sole Purpose: Wi-Fi Security Testing & Diagnostics

To prevent misuse and adhere to ethical security practices, **WPS/A Tester is strictly limited in scope**:

| What WPS/A Tester IS | What WPS/A Tester IS NOT |
| :--- | :--- |
| ✅ **An Administrative Wi-Fi Diagnostic Tool** | ❌ **A Wi-Fi Password Cracking Tool** |
| ✅ **A WPS Push Button (PBC) Implementation Tester** | ❌ **A Brute-Force or Dictionary Attack Engine** |
| ✅ **A Supplicant Socket & Driver Diagnostic Suite** | ❌ **A Pixie Dust or WCF Attack Tool** |
| ✅ **A Wi-Fi Scan and Signal Viewer** | ❌ **A Default PIN Database or Backdoor Generator** |
| ✅ **A Local Diagnostics Utility** | ❌ **A Credential Harvesting or Exfiltration Tool** |

---

## 📸 Visual Walkthrough & Screenshots

These screenshots show v1.0.0. Version 1.0.1 updates readiness checks, permission prompts, security labels and report previews. It also adds **Developer** below **About** in Settings.

> [!NOTE]
> **Privacy Sanitization Notice**: In accordance with privacy and security requirements, all sensitive data—including real-world Network Names (SSIDs), hardware MAC addresses (BSSIDs), specific mobile device hardware serials, and carrier calling indicators—have been **blurred and redacted** in the demonstration captures below.

<div align="center">

| Nearby Wi-Fi networks | Deep Root & Hardware Diagnostics |
| :---: | :---: |
| <img src="docs/images/screenshot_home.png" width="360" alt="Wi-Fi Scanner Screen (Sanitized)" /> | <img src="docs/images/screenshot_diagnostics.png" width="360" alt="Hardware Diagnostics Screen (Sanitized)" /> |
| *Multi-band AP discovery with signal dBm, frequency badges, and sanitized SSIDs.* | *SELinux status, Magisk/KernelSU root environment, supplicant sockets, and interface audits.* |

| Material 3 Settings & Compliance | Adaptive Landscape / Tablet View |
| :---: | :---: |
| <img src="docs/images/screenshot_settings.png" width="360" alt="Settings & Legal Compliance Screen" /> | <img src="docs/images/screenshot_landscape.png" width="540" alt="Adaptive Landscape Navigation Rail Layout" /> |
| *Appearance preferences, session controls, timeout settings, and in-app legal dialogs.* | *Adaptive Material 3 NavigationRail responsive layout for landscape phones and tablets.* |

</div>

---

## ⚡ Full Features & Functions

### 1. Wi-Fi scanner

Android supplies the nearby access points. Each result includes signal level, band, a security label and last observation time. A refresh waits for Android and distinguishes rejected or stale scans from a completed empty scan. On Android 13 and later the app also reads structured security types. “Unknown” means there was insufficient evidence. These labels describe advertisements. They cannot prove the security of an active connection.

Scanning uses Android permissions. Grant precise location when you want to scan and enable system Location. Android may throttle requests. See the [scan requirements](https://developer.android.com/develop/connectivity/wifi/wifi-scan). No root is needed for this screen.

### 2. Device compatibility and authorized WPS

A root check and device diagnostics are separate from scanning. The presence of a system utility, a candidate directory or a listed command does not guarantee that a session will work. Android deprecated its [public WPS client API](https://developer.android.com/reference/android/net/wifi/WifiManager#startWps(android.net.wifi.WpsInfo,%20android.net.wifi.WifiManager.WpsCallback)) in API 28. Many devices cannot support these operations.

The method sheet restricts actions to recent WPS advertisements and compatible device checks. Use only on your own equipment or with explicit authorization. Missing WPS advertisements cannot confirm that a router has disabled or locked WPS. The app does not test lockout behavior.

A new connection requires an observed change to the selected access point with a usable local IP address. Android internet validation is reported separately. Unavailable evidence yields an unconfirmed result. A new association alone cannot prove which onboarding mechanism caused it. Cancellation ends app monitoring and requests cleanup. It cannot guarantee restoration of prior system connections.

### 3. Privacy and settings

Settings controls the theme, interface selection, session deadline, display wake behavior and debug logging. After changing the interface, recheck the device. The in-memory log holds up to 500 entries. Copy previews use the selected rows. Device reports omit MAC addresses. Review the [privacy policy](PRIVACY_POLICY.md) and [terms](TERMS_AND_CONDITIONS.md) before sharing reports.

## 🏗️ Building from Source

Use JDK 21, Android SDK 36 and the included Gradle wrapper.

```sh
git clone https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0.git
cd WPS-A-WiFi-Tester-V2.0
./gradlew testOpenDebugUnitTest lintOpenDebug assembleOpenDebug
```

The debug application ID is `com.wpsa.tester.debug`. Find its APK in `app/build/outputs/apk/open/debug/`. The production app uses `com.wpsa.tester`. Follow the [signing guide](docs/RELEASE_SIGNING.md) for production builds. Obtain published builds from [GitHub Releases](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases) and use the corresponding tag for the release source.

## 📜 License & Attribution

This project is licensed under the **GNU Affero General Public License, Version 3.0 (AGPL-3.0)** — see the [LICENSE](LICENSE) file for the complete license text.

### Upstream Attribution
- **Original Project Name**: WiFi WPS WPA Tester - Open Source
- **Original Author & Copyright Holder**: **Alessandro Sangiorgi**
- **Original Repository**: [https://github.com/fulvius31/wifi-wps-wpa-tester-opensource](https://github.com/fulvius31/wifi-wps-wpa-tester-opensource)
- **Original Concept**: Inspired by the original *WIFI WPS WPA TESTER* utility created by Alessandro Sangiorgi.

### Open-Source Acknowledgments
- **[libsu](https://github.com/topjohnwu/libsu)** by John Wu (topjohnwu) — Apache License 2.0 (Superuser shell abstraction)
- **[Android Jetpack & Compose](https://developer.android.com/jetpack)** by Google LLC — Apache License 2.0
- **[Dagger Hilt](https://dagger.dev/hilt/)** by Google LLC — Apache License 2.0
- **[Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines)** by JetBrains s.r.o. — Apache License 2.0
- **[wpa_supplicant](https://w1.fi/wpa_supplicant/)** by Jouni Malinen — BSD License
