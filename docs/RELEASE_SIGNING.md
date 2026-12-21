# WPS/A Tester — Release Signing & Verification Guide

## Verify a downloaded APK

Download [WPS-A-Tester-v1.0.1.apk](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.0.1/WPS-A-Tester-v1.0.1.apk) and [SHA256SUMS.txt](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/download/v1.0.1/SHA256SUMS.txt) from the [official release](https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0/releases/tag/v1.0.1). Save both files in the same folder and run the following commands there.

**PowerShell**

```powershell
$expected = ((Get-Content -LiteralPath .\SHA256SUMS.txt -Raw) -split '\s+')[0]
$actual = (Get-FileHash -LiteralPath .\WPS-A-Tester-v1.0.1.apk -Algorithm SHA256).Hash
if ($actual -ne $expected) { throw 'APK checksum mismatch. Do not install.' }
$actual.ToLowerInvariant()
```

**Linux**

The published checksum file uses Windows line endings. Strip the carriage return before checking the filename.

```sh
tr -d '\r' < SHA256SUMS.txt | sha256sum --check -
```

The official v1.0.1 APK has SHA-256 `9cf085e8e10838a41118c4a2f3d6dd335fa6f7664aff867eafb42221a63a8457`. If the checksum differs, stop and download both files again. The [verification report](V1.0.1-VERIFICATION.md) lists the separate signing certificate fingerprint and the results of the v1.0.0 upgrade test.

The remaining sections cover building and signing releases. You can check the downloaded APK’s signature using the command in section 5 with the downloaded filename.

---

## 1. Security Architecture

- **Keystore Isolation**: The production keystore is stored outside the Git repository at:
  ```text
  C:\AndroidKeys\WPS-A-Tester\wps-a-tester-release.jks
  ```
- **Key Specifications**:
  - Key Algorithm: RSA 4096-bit
  - Key Alias: `wps_a_tester`
  - Valid: Through 2054
- **Secret Protection**:
  - `.gitignore` strictly ignores `keystore.properties`, `*.jks`, and `*.keystore`.
  - Passwords are never hardcoded in Gradle or committed to source control.
  - Same-key signature preserves seamless over-the-air and direct APK updates.

---

## 2. Local Configuration (`keystore.properties`)

A template file is provided at `keystore.properties.example`:

```properties
storeFile=C:/AndroidKeys/WPS-A-Tester/wps-a-tester-release.jks
storePassword=YOUR_KEYSTORE_PASSWORD
keyAlias=wps_a_tester
keyPassword=YOUR_KEY_PASSWORD
```

For local release builds:
1. Copy `keystore.properties.example` to `keystore.properties`.
2. Fill in `storePassword` and `keyPassword`.
3. Do not commit `keystore.properties`.

---

## 3. CI/CD Environment Variables

In automated environments (such as GitHub Actions), signing credentials can be supplied as encrypted secrets:

- `WPS_KEYSTORE_FILE` or `KEYSTORE_FILE`: Absolute path to keystore
- `WPS_KEYSTORE_PASSWORD` or `KEYSTORE_PASSWORD`: Keystore password
- `WPS_KEY_ALIAS` or `KEY_ALIAS`: Key alias (`wps_a_tester`)
- `WPS_KEY_PASSWORD` or `KEY_PASSWORD`: Key password

---

## 4. Building the Signed Release APK

Execute:

```powershell
.\gradlew assembleOpenRelease --no-daemon
```

- If signing credentials are missing, Gradle halts with a clean error message and will not generate an insecure build.
- Debug builds (`assembleOpenDebug`, `testOpenDebugUnitTest`) remain unblocked and never require release credentials.

Output artifact:
```text
app/build/outputs/apk/open/release/app-open-release.apk
```

---

## 5. Signature & Cryptographic Verification

Locate `apksigner.bat` from Android SDK Build Tools (API 35+):

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --verbose --print-certs "app/build/outputs/apk/open/release/app-open-release.apk"
```

### Expected Verification Criteria
- `apksigner` must exit successfully (exit code 0), and verbose verification must indicate that the APK verifies. Different Android Build Tools versions may format the output slightly differently.
- Verification must confirm the active signing scheme (e.g. `Verified using v2 scheme (APK Signature Scheme v2): true` or `Verified using v3 scheme`).
- `Signer #1 certificate DN: CN=DevBehindYou, OU=DevBehindYou, O=DevBehindYou, L=_, ST=_, C=_`
- `Signer #1 certificate SHA-256 digest: eb628594f042128b1d257aab88a8cd13e227aed49eea72076cddce6cc04b39f6`

---

## 6. Computing APK Checksum

```powershell
Get-FileHash "app/build/outputs/apk/open/release/app-open-release.apk" -Algorithm SHA256
```

---

## 7. Installation & Update Verification

### Installation checks

Debug builds install separately as `com.wpsa.tester.debug`. A production update keeps `com.wpsa.tester`, increments the version code and must use the original signing key. Compare the certificate above before performing any upgrade test.

On a dedicated test device with the signed previous release installed, record a non-sensitive preference, install the verified update in place, confirm that the preference survived and check the displayed version. Do not uninstall the previous release when testing an upgrade.
