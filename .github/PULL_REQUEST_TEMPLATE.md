## What changed?

Describe the behavior or documentation change and why it is needed.

## Linked issue

Closes #

## Implementation details

- 

## Tests

- [ ] Added or updated regression coverage where behavior changed.
- [ ] Ran the relevant JVM tests: `./gradlew testDebugUnitTest`.
- [ ] Ran instrumented tests on a connected device/emulator when Android Keystore or platform behavior changed.
- [ ] Updated the README or threat model when supported behavior or security assumptions changed.

## Security and scope

- [ ] Preserves the offline-only architecture and local credential protections.
- [ ] Contains no real TOTP secrets, signing material, or other sensitive data.
- [ ] Does not add GitHub Actions or unreviewed network/dependency behavior.

## Contributor certification

- [ ] Each commit is signed off with the Developer Certificate of Origin (`git commit -s`).
