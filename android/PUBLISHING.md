# Publishing fixes to the phone

The source workspace contains the Android app under `android/`. A separate Git
checkout under `work/github-publish` has `origin` set to
`https://github.com/Xinramen/room-scan-android.git`. This keeps the existing web
app repository and its unrelated changes separate.

After a requested Android fix:

```powershell
./android/tools/publish-update.ps1 -Notes 'Describe what changed'
```

The command checks Git push authentication, fast-forwards the publishing
checkout, increments the app version, verifies the original signing key,
builds/lints/tests, generates the source ZIP and update manifest, copies the
authored Android source, commits, and pushes everything together to `main`.
It then downloads the public metadata and APK to verify the published checksum.
It does not force-push or overwrite uncommitted publishing-checkout changes.

Java 17, Android SDK 35, Node, Python and Git must be available. On this laptop
the workspace toolchain and caches are detected automatically. On another
machine pass `-JavaHome`, `-AndroidSdk` and optionally `-Gradle` or
`-GradleUserHome`.

Git Credential Manager stores GitHub authorization in Windows' credential
storage. No GitHub token is stored in this project. If authorization expires,
run `git credential-manager github login --username Xinramen --device` and
complete GitHub's device sign-in. Do not send passwords or tokens in chat.

The original private signing key is `android/.gradle/debug.keystore`. Keep a
private backup before moving to a new laptop; it must never be committed or
uploaded. The public certificate fingerprint is tracked in
`android/signing-cert.sha256`. A changed signing key cannot update existing
installations.

The phone must already have version 0.2.0 or later to use the updater. Open
Home and tap **Check for updates** after publication, then approve installation
in Android. Saved rooms use the same application ID and signing identity.

If push fails after a local publishing commit, inspect it and retry
`git -C work/github-publish push origin main`; do not rebuild another version
just to retry the push. If the raw GitHub endpoint is temporarily cached, wait
for it to refresh and check the published manifest again.
