# HatCut privacy release checklist

## Current Android app

- Publish [privacy.html](privacy.html) as a public HTML page over HTTPS. Confirm the developer name, email, retention practices and effective date. Test the final URL without signing in, then enter it in Play Console. The Android build bundles the same file under Settings → Privacy Policy. Rebuild whenever that file changes. [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311)
- Check the final release bundle's merged permissions and dependencies. Confirm there is no broad photo, video, audio or storage access. Check the merged AD_ID permission and complete the advertising ID declaration. The app uses [Android Photo Picker](https://developer.android.com/training/data-storage/shared/photopicker) or the system file picker. Android can grant persistent access to individual items saved to Sounds. Forget saved sounds releases those grants.
- Review Data safety against the shipped version and network traffic. Local-only edits, recordings and project copies stay on the device. Check third-party download destinations, IP addresses, request metadata, purpose, retention and any added SDKs before certifying responses. Test optional downloads and the offline path. [Data safety guidance](https://support.google.com/googleplay/android-developer/answer/10787469)
- Review [Play In-App Updates data safety](https://developer.android.com/guide/playcore/in-app-updates#data-safety) for device metadata, app version and installed modules and asset packs. Feedback opens a user-reviewed email draft.
- Production requires Google sign-in. Supply Play reviewers with working access instructions. Review account email, name, identifiers, profile URL where provided, diagnostics and network metadata under [Firebase SDK disclosures](https://firebase.google.com/docs/android/play-data-disclosure). Assess template data and reports as user-generated content. Document the moderation process, terms, block and reporting flows. Declare that the production app contains ads.
- Use the existing developer website’s published privacy and account deletion URLs in Play Console. Verify both signed out. Confirm the inbox is monitored and requests are fulfilled. See [template operations](templates.md).
- Declare foreground service use in Play Console for both types present in the bundle. Suggested explanation follows.

> The user starts a video or GIF export from the editor. HatCut encodes the selected project locally and saves the result to the gallery. Interrupting this work can leave the export incomplete. A foreground service keeps the export running when the user switches apps. It uses mediaProcessing on Android 15 and later and dataSync for local file processing on earlier supported versions. Progress and cancellation are available in the export screen. With notifications enabled the user also sees progress outside the app. The service ends on completion, failure, cancellation or system timeout.

Record a short demonstration showing export, background progress, reopening and cancellation. Verify completion separately. [Foreground service declarations](https://support.google.com/googleplay/android-developer/answer/13392821)

## Device checks

1. Test clean installation and an upgrade from the previous build. Open an existing project and import content with no broad library permissions. Cancel each picker and confirm the editor remains usable.
2. Try a single photo, a collage of two to nine photos, a mixed video project, and an audio document. Restart, check Sounds, then forget saved sounds. Confirm existing projects still play.
3. Deny microphone access and import audio. Grant access, record a voice-over and leave the app. Verify recording stops.
4. Deny notifications and export anyway. Enable notifications in Settings, repeat, and cancel a background export. Check Android 14 and 15 or newer.
5. Read the policy in airplane mode, test the contact link, then verify the hosted page matches the bundled text.

## Project and diagnostics tests

- Restore a trusted archive on another phone and confirm timeline edits, custom masks, audio, and embedded media. Verify the original project still opens. Test low storage and incomplete archives.
- Check Report a bug with and without a local crash report. Confirm the user can remove the report and that the email draft contains diagnostic details only when selected.
- Check the [Play review flow](https://developer.android.com/guide/playcore/in-app-review/test) on an eligible testing track. The app requests a review after successful exports and never asks for a particular rating. Review the [Play SDK data safety notes](https://developer.android.com/guide/playcore/in-app-review#data-safety).

## AdMob release checks

- [AdMob setup](https://developers.google.com/admob/android/quick-start) does not require users to sign in. Use `-Phatcut.testAds=true` on a QA release to use [Google’s demo units](https://developers.google.com/admob/android/test-ads). Do not interact with live ads. Verify that `hatcut.testAds` is absent or false for store distribution.
- Set the Google Play developer website to https://aiwolfie.online and verify [app-ads.txt](https://aiwolfie.online/app-ads.txt) in AdMob. Link the production Play listing when available.
- For dashboard and editor banners reserve separate space away from navigation, timeline gestures and frequently tapped controls. Never cover the preview or move a button as an ad loads. [Banner placement](https://support.google.com/admob/answer/6275345)
- Verify a single preloaded [standard interstitial](https://developers.google.com/admob/android/interstitial) can show at the transition after a successful gallery save, including 720p, 1080p, GIF and photos. Test no fill, stale ad, failed or canceled export, background completion and return from the ad. The file must remain available without watching an ad.
- Configure applicable privacy messages, update [UMP consent information](https://developers.google.com/admob/android/privacy) each launch, show required forms, check canRequestAds before requesting ads and expose privacy choices when required. Review age, audience and regional obligations.
- Update the policy, store listing, Ads declaration, advertising ID declaration and Data safety answers before shipping SDKs. Review [Mobile Ads disclosures](https://developers.google.com/admob/android/privacy/play-data-disclosure), mediation partners and actual configuration for IP addresses, device identifiers, interaction data and diagnostics. Never send project content or sign-in details to advertising providers.
- For Firebase Authentication, describe account identifiers, email, authentication metadata, purpose, retention and deletion. Provide in-app account deletion and an external request page when accounts can be created. Delete associated data, verify requests and document any required retention. Signing out alone leaves the account in place. [Firebase privacy](https://firebase.google.com/support/privacy/) and [Play account deletion requirements](https://support.google.com/googleplay/android-developer/answer/13327111)
