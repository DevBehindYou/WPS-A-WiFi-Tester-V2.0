# WPS/A Tester privacy policy

Applies to version 1.1.0 of this Android app. The debug package uses a separate app sandbox.

## Local processing

The app has no analytics, advertising or cloud reporting service. It uses the Android Wi-Fi framework and local system utilities. The application manifest does not request internet access. Wi-Fi operations can change the phone’s connection. Android, root management software and device firmware have their own network, logging and retention behavior.

- Android Wi-Fi scanning requires precise location permission and enabled Location services. The app does not request coordinates. It can display network names, access point addresses, signal strength, frequency, security advertisements and observation times.
- Device checks can request root access. Diagnostics display phone model, software versions, interface details and local tool availability. The app does not use privileged scanning to bypass permission decisions.
- The app keeps scan results and up to 500 log entries in process memory. Leaving a screen may keep them in memory. Clear logs using the Logs screen. Preferences are saved in private SharedPreferences.
- The PIN field masks input. App logs exclude shell command text, arguments and raw command output. Avoid entering sensitive information into other fields. Root tools and Android operate outside this app’s log controls.
- Logs and diagnostics can be copied after reviewing a preview. MAC addresses are omitted from exported diagnostics. The report still includes device and software details. Clipboard contents may persist or sync according to device settings. Only share with recipients you trust.
- Opening **Access Point Details** uses existing Android scan results and performs an on-demand, read-only check of the active connection’s security mode on Android 12+ (API 31+) without starting a scan or changing the connection. An observed connection mode is shown only when Android reports a matching non-redacted BSSID.
- **Likely manufacturer** uses a sanitized offline Wireshark `manuf` prefix dataset bundled inside the app (`assets/oui-prefixes.tsv`, `GPL-2.0-or-later`; notices and license texts in `assets/oui-NOTICE.txt`, `assets/oui-GPL-2.0.txt`, and `assets/oui-GPL-3.0.txt`). Lookups run strictly on the device with no network requests. Invalid, multicast, zeroed, redacted, and locally administered addresses are not mapped to a vendor.
- **Preview private summary** builds an in-memory, plain-text summary from a strict typed allowlist (band, channel, channel width, signal, freshness, security labels, WPS compatibility statuses, and Android API level). SSIDs, BSSIDs, hardware and IP addresses, PINs, credentials, raw capabilities, logs, and manufacturer labels are excluded. Preview and **Copy** use the same frozen snapshot; canceling or dismissing leaves the clipboard unchanged.

## Optional developer links

Settings → Developer includes links to Ko-fi, GitHub and the developer’s website. Tapping a link opens it in your browser or another compatible app. WPS/A Tester passes only the public URL, with no scan results, logs or device identifiers attached. Each destination has its own privacy policy. Ko-fi handles any optional contributions outside WPS/A Tester.

## Earlier releases

Version 1.0.0 could include four-digit PINs and network identifiers in diagnostic logs. Avoid sharing raw logs from that version. Clear them and remove any copied text from clipboard history.
