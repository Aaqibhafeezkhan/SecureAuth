# Contributing to SecureAuth

Thanks for considering a contribution. Please keep changes focused on SecureAuth's current purpose: generating TOTP codes locally on Android and protecting the single locally stored credential.

## Before you start

- Read the [README](README.md), [threat model](docs/THREAT-MODEL.md), [security policy](SECURITY.md), and [Code of Conduct](CODE_OF_CONDUCT.md).
- Search existing issues and pull requests before opening a new issue.
- For substantial changes, discuss the approach in an issue first. One issue should map to one focused pull request.
- Do not publish real TOTP secrets, QR exports, release keystores, signing passwords, or other private material in issues, pull requests, screenshots, or test fixtures.

## Project boundaries

SecureAuth is an offline, local-only Android application. It has no backend, remote identity provider, network API, synchronization service, or server-side session model. Do not introduce backend authentication, web authorization, or token/session abstractions as placeholders for features that do not exist.

Security-sensitive changes should explain the relevant trust boundary and update `docs/THREAT-MODEL.md` when the threat model changes. Preserve the existing Android Keystore and encrypted-storage guarantees. Do not weaken backup, screenshot, or credential-deletion protections to make a test easier.

## Development environment

The project uses the checked-in Gradle wrapper, Gradle 6.5, Android Gradle Plugin 4.1.1, Java 8 source compatibility, Android SDK platform 30, and Build Tools 30.0.3.

Install:

- JDK 8.
- Android SDK platform 30 and Build Tools 30.0.3.
- Android SDK licenses accepted locally.
- An Android device or emulator for instrumented tests.

No release signing credentials are needed for local debug builds.

## Build and test

Run JVM unit tests:

~~~sh
./gradlew testDebugUnitTest
~~~

On Windows:

~~~powershell
.\gradlew.bat testDebugUnitTest
~~~

Build the debug application:

~~~sh
./gradlew assembleDebug
~~~

Run instrumented tests on a connected device or emulator:

~~~sh
./gradlew connectedDebugAndroidTest
~~~

The JVM suite covers TOTP/RFC vectors, Base32 validation, and credential-label rules. Instrumented tests exercise encrypted storage lifecycle and Android Keystore behavior. Run the relevant tests for the code you change; security-sensitive storage and cryptographic changes should include both host-side and device-side regression coverage where applicable.

## Contribution guidelines

- Keep each change small and limited to its linked issue.
- Add regression tests for behavior changes and boundary cases.
- Do not add dependencies or network access without a concrete need and a documented security review.
- Keep secrets, signing material, generated APKs, IDE state, and local configuration out of commits.
- Update README or threat-model documentation when supported behavior or security assumptions change.
- Do not add GitHub Actions. Builds, tests, signing, tags, and releases remain local/manual.
- Use clear Conventional Commit messages, for example `fix: reject malformed Base32 secrets` or `test: cover credential deletion failures`.

## Developer Certificate of Origin

Every commit in a contribution must include a DCO sign-off. Use:

~~~sh
git commit -s -m "fix: describe the change"
~~~

The resulting commit message must contain a `Signed-off-by` trailer matching the commit author's name and email. Do not sign off on behalf of another contributor.

## Pull requests

- Target `main`.
- Link the issue with `Closes #<issue-number>` when the pull request completes it.
- Keep one issue per pull request and one clean, DCO-signed commit.
- Explain the behavior changed and the security implications, if any.
- List the relevant tests actually run and any device/emulator requirements.
- Do not claim a check passed unless it was run and observed.

Maintainers review contributions for correctness, security boundaries, regression coverage, and consistency with the current offline-only product scope.
