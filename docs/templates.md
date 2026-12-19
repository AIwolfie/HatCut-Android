# HatCut production templates

## Production configuration

- Firebase project `hatcut-df2e4` serves the release application `online.aiwolfie.hatcut`. Google sign-in gates production. The local debug variant has no Firebase registration or service SDKs.
- Register the SHA-1 of the Play app signing certificate in Firebase Project settings → Your apps. Add the release signing certificate too if distributing a separately signed APK. Register SHA-256 as well when available. Check the Android OAuth client matches the package and certificate. Download the updated configuration after enabling Google sign-in.
- Place the JSON in `src/crates/hatcut-android/android/app/src/release/google-services.json`. It is ignored by Git. For GitHub Actions, store its complete contents in the repository secret `HATCUT_GOOGLE_SERVICES_JSON`. Never put service account credentials in the app.
- Verify sign-in, sign-out, credential cancellation, app review access, reauthentication, deletion and restoration of a session with the production signing certificate. Confirm Firestore, Auth and Hosting usage and quotas in the console. No Cloud Storage bucket or media hosting is used.
- Play Console links are [privacy](https://hatcut-df2e4.web.app/privacy.html) and [account deletion](https://hatcut-df2e4.web.app/delete-account.html). Complete App access and Data safety for the release. Monitor the deletion inbox and the report queue.

## How it works

Projects → ⋯ → Share as template creates a link-only template by default. Publishing to the gallery is opt-in. All readers sign in. A link grants access to anyone signed in who has its code. Keep it private if needed. The web page passes the code to HatCut on Android and also displays it for manual entry under Templates → Link. If an edit is already open, return to Home for the pending link.

The format uses versioned numeric slots and local dictionaries. It supports a single active timeline with 1–50 visual slots, up to 20 audio slots, 200 clips, 64 tracks and a 48,000-character recipe limit. Each media clip becomes an independent slot. Use a still or a video of sufficient length for visuals and a sound file for each audio slot. Each replacement starts at the beginning of the selected file. Text becomes editable “Your text”. The new project is separate from the original.

Timing, layout, common text and shape styling, clip keys, speed curves, transitions and supported built-in effect parameters are retained. Custom fonts, LUTs, word-level formatting, advanced mask geometry, animated effect parameters and source-dependent processing may be omitted or replaced with defaults. The template carries no image previews, file locations, user-defined names or text. Local projects are device-wide across accounts.

## Moderation and deletion

- Inspect `templateReports` using the Firebase console. Each report names a template code, reason, reporting UID and time. Look up the code in `templates` to identify the publisher. Remove abusive posts, resolve reports promptly and remove resolved reports when no longer needed.
- To restrict publishing, an administrator creates `blockedPublishers/{uid}` with a boolean field such as `blocked: true`. Existence blocks new posts. Review the restriction and remove the document when appropriate. Clients cannot edit this collection. Blocking in the app hides a creator on that device.
- Settings → My templates → Delete revokes the link. Account deletion reauthenticates with Google and removes the user's templates and submitted reports before deleting the Auth account. These operations span services and can require a retry. For email requests, verify identity first. Remove documents owned by that UID from both collections, review any remaining moderation records, remove the Firebase Authentication user and confirm the outcome. Review orphaned records after manual account changes. Signing out preserves local projects.

## Verification and deployment

The local rules suite requires Node, the Firebase CLI and Java 25. Run from the repository root in PowerShell.

```powershell
npm.cmd install --prefix build/hatcut-rule-tests --ignore-scripts --no-save @firebase/rules-unit-testing firebase
$env:NODE_PATH = (Resolve-Path 'build/hatcut-rule-tests/node_modules').Path
npx.cmd --yes firebase-tools@latest emulators:exec --only firestore --project demo-hatcut "node scripts/test-template-rules.cjs"
```

The test suite uses fake identities on localhost. The Android unit tests in `TemplateRecipeTest.kt` check placeholder conversion and rejection of malformed recipes.

Review the existing rules, indexes and Hosting contents before deployment. The Hosting predeploy hook copies the same privacy document that Android packages. A deployment publishes the hosting directory as a complete site.

```powershell
npx.cmd --yes firebase-tools@latest deploy --project hatcut-df2e4 --only "firestore:rules,firestore:indexes,hosting"
```
