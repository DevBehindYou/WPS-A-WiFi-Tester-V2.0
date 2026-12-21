# WPS/A Tester privacy policy

Applies to version 1.0.1 of this Android app. The debug package uses a separate app sandbox.

## Local processing

The app has no analytics, advertising or cloud reporting service. It uses the Android Wi-Fi framework and local system utilities. The application manifest does not request internet access. Wi-Fi operations can change the phone’s connection. Android, root management software and device firmware have their own network, logging and retention behavior.

- Android Wi-Fi scanning requires precise location permission and enabled Location services. The app does not request coordinates. It can display network names, access point addresses, signal strength, frequency, security advertisements and observation times.
- Device checks can request root access. Diagnostics display phone model, software versions, interface details and local tool availability. The app does not use privileged scanning to bypass permission decisions.
- The app keeps scan results and up to 500 log entries in process memory. Leaving a screen may keep them in memory. Clear logs using the Logs screen. Preferences are saved in private SharedPreferences.
- The PIN field masks input. App logs exclude shell command text, arguments and raw command output. Avoid entering sensitive information into other fields. Root tools and Android operate outside this app’s log controls.
- Logs and diagnostics can be copied after reviewing a preview. MAC addresses are omitted from exported diagnostics. The report still includes device and software details. Clipboard contents may persist or sync according to device settings. Only share with recipients you trust.

## Optional developer links

Settings → Developer includes links to Ko-fi, GitHub and the developer’s website. Tapping a link opens it in your browser or another compatible app. WPS/A Tester passes only the public URL, with no scan results, logs or device identifiers attached. Each destination has its own privacy policy. Ko-fi handles any optional contributions outside WPS/A Tester.

## Earlier releases

Version 1.0.0 could include four-digit PINs and network identifiers in diagnostic logs. Avoid sharing raw logs from that version. Clear them and remove any copied text from clipboard history.
