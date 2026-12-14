# Android publishing workflow

The user has requested that future requested Android app fixes in this workspace
be built, tested and pushed to GitHub so the phone's updater can install them.
After completing such fixes, run `android/tools/publish-update.ps1 -Notes ...`.
This standing authorization covers publishing the Android changes and its APK;
do not ask for permission again unless a new blocker requires user action.

Use the separate `work/github-publish` checkout and its existing `main` history.
Do not push this workspace's unrelated web app history to the Android repository.
Never force-push, commit signing keys, or publish untested APKs. Preserve the
original private `android/.gradle/debug.keystore`; the build checks its public
certificate fingerprint. Keep `update.json` and its versioned APK in one commit.

Phone installation must still be approved on Android. Do not claim a real-device
scan or installer test passed unless it was actually observed.
