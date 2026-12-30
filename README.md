# SecureAuth

SecureAuth is an offline Android authenticator that generates six- or eight-digit TOTP codes from a manually entered Base32 secret, with selectable 15-, 30-, or 60-second periods.

## What it is

SecureAuth stores one TOTP account locally and generates codes on the device. The secret is encrypted with AES-GCM using an Android Keystore key before it is saved in app-private SharedPreferences. The app has no backend, network access, synchronization, or password-based user account system.

## Features

- HMAC-SHA1 TOTP with six- or eight-digit codes and selectable 15-, 30-, or 60-second time steps (six digits and 30 seconds by default).
- Persisted code length and period settings stored with the encrypted account record; older records restore with the defaults.
- Configured countdown, refresh and clipboard expiry boundaries.
- Manual Base32 secret entry and optional account label.
- AES-GCM encrypted secret storage with an Android Keystore AES key.
- Account restore after app restart without repopulating the secret input.
- Explicit local account deletion that clears preferences and deletes the Keystore key.
- Backup disabled and secure-window protection enabled in non-debuggable builds.
- JVM tests for RFC 4226 and RFC 6238 vectors, Base32 normalization, and account-label validation.
- Instrumented tests for encrypted storage lifecycle and GCM tamper detection.

## Security design

| Asset or threat | Control | Where implemented | How verified |
| --- | --- | --- | --- |
| TOTP secret at rest | AES-GCM with a 256-bit Android Keystore key and a fresh provider-generated IV | SecureStorage.java, SecureStorage | SecureStorageLifecycleTest; manual review |
| Ciphertext modification | GCM authentication tag checked during decryption | SecureStorage.java, SecureStorage.loadSecret | SecureStorageLifecycleTest.tamperedCiphertextFailsAuthentication |
| Secret exposed through backup | Android backup disabled | AndroidManifest.xml | Manual review |
| Codes captured in screenshots or recents | FLAG_SECURE in non-debuggable builds | MainActivity.java, MainActivity | Manual review |
| Unnecessary background refresh | One refresh callback is scheduled while the activity is started; saves update immediately without scheduling another callback | TotpRefreshLoop.java, MainActivity.onStart/onStop/saveAccount | TotpRefreshLoopTest |
| Invalid TOTP input | Strict Base32 syntax validation (alphabet, length, terminal padding, zero trailing bits), minimum decoded secret length, and null handling | TotpGenerator.java, TotpGenerator | TotpGeneratorTest, TotpSecretValidationTest |
| Unsafe account labels | Optional label, 64-character trimmed limit, ISO control-character rejection | CredentialValidator.java, CredentialValidator | CredentialValidatorTest |
| Credential deletion | Synchronous preference clearing and Keystore key deletion | SecureStorage.java, SecureStorage.clear | SecureStorageLifecycleTest |

## How it works

~~~mermaid
flowchart TD
    A[Enter optional account label and Base32 secret] --> B[Validate label and secret]
    B --> C[Encrypt secret with Android Keystore AES-GCM]
    C --> D[Store ciphertext, IV, and label in app-private SharedPreferences]
    D --> E[Restore and decrypt on app start]
    E --> F[Generate and refresh configured TOTP code locally]
    F --> G[Delete account]
    G --> H[Clear preferences and delete Keystore key]
~~~

## Build and test

The wrapper uses Gradle 6.5 and the top-level build uses Android Gradle Plugin 4.1.1. The app targets Android SDK platform 30, specifies Build Tools 30.0.3, and compiles Java 8 bytecode. Use JDK 8 with the Android SDK platform and Build Tools installed and licensed.

Run JVM unit tests:

~~~sh
./gradlew testDebugUnitTest
~~~

Build a debug APK:

~~~sh
./gradlew assembleDebug
~~~

Run instrumented tests on a connected Android device or emulator:

~~~sh
./gradlew connectedDebugAndroidTest
~~~

JVM unit tests run on the host. Instrumented tests require an Android device or emulator and exercise Android Keystore and SharedPreferences.

## Limitations

- One active account is supported.
- Secrets must be entered manually as Base32; there is no otpauth:// import or QR scanner.
- The implementation currently supports HMAC-SHA1, six- or eight-digit codes, and 15-, 30-, or 60-second periods. SHA-256 and SHA-512 remain separate work.
- There is no biometric or device-credential gate.
- There is no backup, export, or recovery mechanism.
- The TOTP secret exists in process memory while the app is active.
- Code validity depends on the device clock.
- Debuggable builds allow screenshots; non-debuggable builds set FLAG_SECURE.
- The Android application ID is now io.github.aaqibhafeezkhan.secureauth. Version 1.2.0 installs as a separate app; accounts saved under com.example.authenticatorapp are not migrated.

## Roadmap

- Add a biometric or device-credential gate before revealing codes.
- Support multiple accounts with independently managed encrypted secrets.
- Add otpauth:// import and QR scanning.
- Support HMAC-SHA256 and HMAC-SHA512.
- Add encrypted export and import with storage format versioning and authenticated metadata.

## Release and signing

SecureAuth deliberately does **not** use GitHub Actions for routine builds. This keeps GitHub Actions usage at zero unless automation becomes necessary later. Create a release keystore outside the repository and configure signing locally. Verify release artifacts before distribution. Never commit keystores, passwords, signing properties, or real TOTP secrets.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for development setup, tests, commit requirements, and the Developer Certificate of Origin (DCO). Read the [Code of Conduct](CODE_OF_CONDUCT.md) before participating. For vulnerability reports, follow [SECURITY.md](SECURITY.md).

## License

[MIT](LICENSE).
