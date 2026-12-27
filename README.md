# Zyro Photo & PDF Tools: v2.0.19

**Other apps shrink photos. Zyro passes forms.**

![Zyro Photo & PDF Tools poster](branding/zyro-poster.png)


A premium, fully **offline** Android app (Liquid Glass design, dark + light,
no green, no login, no server, zero running cost). Every tool is real and
fully usable in this build: nothing is locked or faked.

- Package: `com.zyro.phototools` · Version: 2.0.19 (versionCode 21)
- Min Android: 10 (API 29) · Target: Android 14 (API 34)
- APK: `dist/Zyro-Photo-PDF-Tools-v2.0.19.apk`
- Design: Apple Liquid Glass material + Google clean search/labels +
  Meta friendly rounded shapes (share only after a result) + Microsoft
  precise tool grid and command buttons. Mockups: `branding/logo-options-v2/`
  (`four-companies-fusion-v2.png`, `liquid-glass-concept.png`).

## Promo video

Watch the short promo: [Zyro Photo & PDF Tools promo video](branding/zyro-promo.mp4) (25 seconds). Wide poster: [branding/zyro-poster-wide.png](branding/zyro-poster-wide.png).

## What's new in v2.0.19

- **Complete name in the header.** Home now reads ZYRO on the first line
  and Photo & PDF Tools on the second line, exact center in the same
  Orbitron style, auto-shrinking to fit one line, search exact below.
  The About identity card matches. Nothing else
  changed; the Settings About card is untouched.
- Full audit run before release: screens, contrast, chip behaviour,
  duplicate buttons, updater states, permissions and tests.
- Same release signing key as v2.0.15 to v2.0.18, installs in place.

## What's new in v2.0.18

Full audit fix release. Design unchanged (Settings About card and the
Developer : Z.A.K cards untouched); every fix below is behaviour,
contrast or safety:

- **Light mode fixed properly.** Status/navigation bar icons now switch
  with the theme, dialogs are monochrome in the current mode (no blue
  buttons, no dark splash or dark dialog in light mode), and the ZYRO /
  Developer gradient uses darker blue-violet-pink stops in light mode
  for real contrast (dark mode unchanged). Hero and Premium small text
  sits on a deepened gradient.
- **No session wipe.** System dark/light, font scale and locale changes
  are handled in place: picked photos and typed values survive, a theme
  flip re-themes the same screen at the same scroll position, and the
  Appearance switch keeps your scroll place too.
- **Work finishes where you are.** If you leave a tool while it works,
  it no longer yanks you back: you get a toast and the result waits on
  its screen. Pick buttons lock while busy, and results always match
  the photo that was actually saved.
- **Honest Premium.** The trial button now reads "Ads not connected
  yet" and is disabled until real ads exist. Form Pass wording now says
  exactly what is checked (size, dimensions, format: PASS or CHECK);
  the background line is labelled a reminder to check yourself.
- **Search understands you.** Compress, sign, CNIC, passport and more
  now find the right tool. History Open/Share checks the file still
  exists and says so plainly when it was deleted or moved. Tool cards
  are focusable with spoken labels and pressed feedback.
- **Safer under the hood.** Huge photos are decode-capped before they
  can run the phone out of memory, mirrored (front-camera) photos are
  flipped correctly, failed saves leave no orphan files, the updater
  only downloads from github.com / githubusercontent.com with a size
  cap, stale update files and notifications clean themselves up, and
  the checker now rejects truncated JPGs. 151 unit tests pass.
- Same release signing key as v2.0.15 to v2.0.17, installs in place.

## What's new in v2.0.17

- **Cleaner Settings.** The Theme, Current version, Last checked,
  How updates work and Saved files rows are back to the clean text-only
  layout (no icon tiles), with short lines locked to a single line each
  so nothing wraps ragged. The About card and Developer card are
  untouched, and Home, Form Pass, About feature and tab icons stay.
- Full audit run before release: screens, contrast, chip behaviour,
  duplicate buttons, updater states, permissions and tests.
- Same release signing key as v2.0.15 and v2.0.16, installs in place.

## What's new in v2.0.16

- **Premium vector icons everywhere.** The old letter tiles (KB, ID) and
  font glyphs are gone. Every tool now has a clean drawn line icon in the
  Font Awesome style: Photo Size (image with shrink arrows), Passport
  Photo (ID card with person), Image to PDF, PDF to Images, Resize and
  Convert, plus Form Pass Photo, Signature and CNIC icons. About rows,
  Settings rows, the search field and the bottom tab bar use the same
  icon set, same tile colours, crisp in dark and light mode.
- Full audit run before release: screens, contrast, chip behaviour,
  duplicate buttons, updater states, permissions and tests.
- Same release signing key as v2.0.15, so this update installs in place.

## What's new in v2.0.15

- Signed with the proper **release key** (`signing/release.keystore`,
  RSA 4096, CN=Zyro Prime Tools) instead of the old debug key, so the
  app has a real developer identity. **Important:** phones with a
  debug-signed build (v2.0.14 and older) must **uninstall the old app
  first**, then install v2.0.15. Android does not allow updating across
  different signing keys. Saved photos/PDFs in Pictures/ZyroTools and
  Documents/ZyroTools stay on the phone; only in-app history is cleared.
  All future updates use this same release key and install in place.
- Note: Play Protect may still show a one-time scan prompt for sideloaded
  installs until the app is on the Play Store. That is Google policy for
  new apps outside the store, not something signing alone removes.

## What's new in v2.0.14

- Smooth premium updates: download progress shows in the notification
  (percent, size and speed) even while using other apps, then morphs
  into "Update ready" with an Install action. In the app, a premium
  dialog offers Install Now / Later, Settings shows a live progress bar,
  and returning from the install-permission screen resumes the install
  automatically. Failure shows a Retry action. One notification only,
  never duplicates.
- Faster receive: background check every 15 minutes (JobScheduler
  minimum) plus a 15 minute app-start throttle; manual check is always
  immediate. Raw `update.json` stays primary, no API rate limit.
- Download-once and package/version/signing verification unchanged.

## What's new in v2.0.13

- Updater no longer depends on the GitHub API rate limit (the 403 some
  phones saw): it reads the repo `update.json` raw file first, with the
  GitHub Releases API only as fallback, and shows a plain retry message
  if GitHub is busy.

## What's new in v2.0.12

- Full pre-release audit fixes: Passport Photo shows only one labelled
  Open/Share pair for the latest saved file (no duplicates); About keeps
  Developer : Z.A.K only in the footer; ZYRO and Developer gradients span
  the full word blue to violet to pink in light and dark mode; slider
  thumbs are monochrome like the buttons; Resize result Open/Share always
  uses the saved file's own format.

## What's new in v2.0.11

- Settings button label is now simply "About". Nothing else changed.

## What's new in v2.0.10

- Premium About screen, opened from Settings -> About: liquid logo,
  ZYRO in Orbitron gradient exact center, version and tagline,
  "Developer : Z.A.K" gradient card, and every real feature grouped in
  premium glass cards with icon chips: Form Pass (presets, exact size,
  checker report, complete Form Pack), Photo Size Reducer, Passport
  Photo, Resize and Convert, Image to PDF, PDF to Images, History,
  Search tools, Appearance, in-app updates, honest Premium status and
  Privacy. Back returns to Settings. Nothing else changed.

## What's new in v2.0.9

- Smaller premium tab bar with a 4th tab: Tools, History, Premium,
  Settings. Main interface otherwise unchanged (owner loved v2.0.8).
- Settings screen, grouped premium rows: Appearance (System / Light /
  Dark, applies at once and persists), Updates, Privacy Policy (full
  in-app policy screen), Saved files info, Clear History list, Share
  App, About, and "Developer : Z.A.K" in Orbitron with the app
  blue-violet-pink gradient.
- In-app updates from GitHub Releases (see Updates below): background
  check about every 12 hours plus a throttled app-start check,
  notification when ready, download once and never again, verified
  package + versionCode + signing key before install.
- Home privacy line is two balanced lines, no orphan word.
- Internet permission added for updates only. Tools stay fully offline.

## Updates (GitHub Releases)

The app checks the raw `update.json` on main first
(`https://raw.githubusercontent.com/ZyroPrimeTools/zyro-photo-pdf-tools/main/update.json`,
no API rate limit), with the GitHub Releases latest API as fallback
(Settings -> Updates, plus background checks when enabled there).
`update.json` fields: `versionCode`, `versionName`, `tag`, `apkUrl`,
`apkSize` (size is a hint only; package, version and signing checks
decide).
Release format the updater expects:

- Tag: `vX.Y.Z` (for example `v2.1.0`)
- Release body contains a line: `versionCode: N` (must be higher than
  the installed build)
- One `.apk` asset, signed with the **same key** as the installed app

Flow: check -> if newer, download once to the app cache with progress
-> verify size, package name, versionCode and signing certificate ->
remember versionCode + SHA-256 -> Install button. If that same update
is already downloaded and valid, it is **never downloaded again**; the
Install button appears directly. Older update files are deleted.

### Publish a new version from GitHub

1. Bump `android:versionCode` and `android:versionName` in
   `app/src/main/AndroidManifest.xml`, update `update.json` to the new
   versionCode/versionName/tag/apkUrl, commit and push.
2. Tag and push: `git tag v2.1.0 && git push origin v2.1.0`
3. `.github/workflows/build-release.yml` runs the unit tests, builds
   and signs the APK, and publishes the GitHub Release with the
   `versionCode: N` line written automatically.
4. Phones with background checks on get a notification; everyone else
   can tap Settings -> Check for Updates.

One-time repo secrets (Settings -> Secrets and variables -> Actions).
The keystore itself is never committed:

- `KEYSTORE_BASE64`: `base64 -w0 signing/release.keystore`
- `KEYSTORE_PASSWORD`, `KEY_ALIAS` (local default `zyrophoto`),
  `KEY_PASSWORD`

## What's new in v2.0.8

- Premium monochrome buttons, Apple style. No blue button and no blue
  button text anywhere. Primary buttons and guide label chips: white
  fill with ink text in dark mode, deep ink navy fill (#101736) with
  white text in light mode. Secondary buttons: neutral tint with ink
  border and text in light mode, glass with white border and text in
  dark mode. Disabled buttons are muted neutral in both modes.
  Blue remains only in the ZYRO gradient, the Form Pass hero gradient
  and tool icon colours.

## What's new in v2.0.7

Light/dark button visibility audit: secondary buttons and unselected
chips now use a tinted fill with a visible border and bold text in both
modes (no more white on white in light mode); search and number fields
got visible borders; the active tab pill is tinted; disabled primary
buttons use a solid muted fill with readable text instead of a washed
out alpha fade; guide label chips are filled deep colours with white
text; guide dividers and slider tracks are visible in light mode;
Form Pass item cards show one clean spec line plus one note line.
Everything else unchanged.

## What's new in v2.0.6

Owner-named fixes only: Home header no longer shows the diamond logo or
the Premium pill (Premium tab stays); "ZYRO" gradient now spans the full
word blue to violet to pink. Form Pass rule guide is a structured card:
label chip, one spec line, one note line per item, hairline dividers, and
a small "Official advertisement rule always wins." note. Every em dash
and en dash removed from app text. Everything else unchanged.

## What's new in v2.0.5

Home header (owner-confirmed Style 1 Futuristic): diamond logo on the side
(top-left), "ZYRO" exact center in Orbitron Bold with the app blue ->
violet -> pink gradient, "Photo & PDF" exact center directly below on the
same axis, glass Premium pill top-right, and the glass search bar restored
exact below the name with live in-place tool filtering. Everything else
unchanged.

Font: Orbitron Bold (static wght=800 instance) is embedded at
`app/src/main/assets/fonts/Orbitron-Bold.ttf`. Orbitron is licensed under
the SIL Open Font License 1.1 (OFL); copyright The Orbitron Project
Authors. Source: Google Fonts.

## What's new in v2.0.4

Home header: diamond logo centered above bold "ZYRO", with bold
"Photo & PDF" exactly centered directly below it on the same center axis;
glass Premium pill in the top-right corner. Everything else unchanged.

## What's new in v2.0.2

Back to the v2.0.0 design the owner liked, with only three fixes: the app
name no longer appears twice on Home (big duplicate heading removed), chip
strips now select in place without jumping back to the start, and the Form
Pass hero text is exactly two single lines.

## Form Pass (headline feature)

Pick your form, add your photo (and signature/CNIC where the form needs
them), and Zyro produces a **Form Pack** that targets the **safe middle**
of the allowed KB range: because many forms reject a file that is too
*small* as well as too big: with exact dimensions and JPG format, then
shows a **Checker report** (Size / Dimensions / Format PASS or FAIL, plus a
background reminder) before you upload.

Presets (data-driven in `FormPass.java`; edit numbers there when rules change):

| Form | Items | Rule snapshot |
|---|---|---|
| FPSC | Photo | JPG under 30 KB, 413×531 |
| PPSC | Photo + CNIC front | JPG under 25 KB each, white background |
| NTS | Photo | Passport size, blue/white background, up to 5 MB |
| Online Passport (DGIP) | Photo | 35×45 mm, up to 20 KB, white background |
| IBPS / SBI | Photo + Signature | Photo 20 to 50 KB 200×230; signature 10 to 20 KB 140×60 |
| SSC | Signature | 10 to 20 KB, ~6×2 cm (photo is captured live by SSC) |
| UPSC | Photo + Signature | 20 to 300 KB, square (photo 550 to 1000 px, signature 350 to 500 px) |
| Custom | Photo | Your own min/max KB + dimensions from the advertisement |

Files save together in `Pictures/ZyroTools/FormPack_<Form>_<id>/`
(`photo.jpg`, `signature.jpg`, `cnic.jpg`) and can be shared as one pack.

> **The official advertisement/notification rule always wins** over the
> preset snapshot in this app. Always confirm before submitting.

## All tools (real, offline)

1. **Form Pass**: above.
2. **Photo Size Reducer**: 20/50/100/200 KB or custom, optional exact
   dimensions (413×531, 600×600, 800×800), before/after, Open + Share.
3. **Passport Photo**: drag/pinch/slider crop, 413×531 JPG + 4×6 sheet
   with 8 copies. No background-removal claim.
4. **Resize & Convert**: width/height, keep-aspect, JPG/PNG/WebP, quality.
5. **Image to PDF**: multiple photos, A4/Letter/Fit, margin toggle,
   real PDF to `Documents/ZyroTools` (Downloads fallback).
6. **PDF to Images**: 150/200 dpi JPG pages; clear message for
   password-protected or damaged PDFs.
7. **History**: files created by the app, Open / Share / Delete.
8. **Premium screen**: honest Free vs Premium; no fake purchase flow.

## Install and test on your phone

1. Send `Zyro-Photo-PDF-Tools-v2.0.15.apk` to your phone and tap it.
   If a debug-signed build (v2.0.14 or older) is installed, uninstall
   it first: v2.0.15 uses the release signing key, and Android blocks
   updates across different keys. Future release-key updates install
   in place.
2. Allow **Install unknown apps** if Android asks, then Install → Open.
3. Test: Home search filters tools; open **Form Pass → IBPS**, pick any
   photo + signature, tap **Make My Form Pack** and read the checker
   report; then try each other tool once.
4. Send a screenshot of anything that looks wrong (dark and light mode).

No emulator/device test was run by the builder: phone test is the proof.

## Build from source

Requirements: JDK 11+, Android SDK build-tools + platform (no Gradle).

```bash
./run-tests.sh     # JVM unit tests (logic + Form Pass + checker + updater)
./build-apk.sh     # aapt2 -> javac -> d8 -> zipalign -> apksigner
python3 tools/make-icon.py   # regenerate liquid launcher icons (Pillow)
```

`build-apk.sh` signs with the **release key** `signing/release.keystore`
(RSA 4096, alias `zyrophoto`, CN=Zyro Prime Tools, validity 10000 days)
when it exists, reading passwords from the local
`signing/release-credentials.txt`. Environment variables
`KEYSTORE_PATH` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`
always override (GitHub Actions secrets use the same names). Without a
release keystore it falls back to `signing/debug.keystore` for local
testing only. **Back up `signing/` privately and safely**: losing the
release key means no future update can ever install over this app, and
the keystore and credentials must never be committed to GitHub or
shared. Switching from a debug-signed build to a release-signed build
requires uninstalling the old app first.

## AdMob: honest state + exact owner steps

**No AdMob account exists yet, so no real ads run and nothing earns.**
Creating one needs the owner's own Google account, identity/tax details,
bank details and the address PIN Google posts to him: nobody else can do
it for him. The app is fully AdMob-**ready**:

- `AdsManager.java`: single ads abstraction. Placements: banner only
  **after a result is saved** and a small Home-bottom banner that never
  covers the tab bar; rewarded only as an explicit premium-trial choice.
  Never mid-task, never forced. Currently a safe no-op (no SDK; the
  INTERNET permission is used for GitHub app updates only).
- `MonetizationConfig.java`: Google's official **TEST** ad unit IDs
  (test ads earn nothing, never click your own ads) plus empty `REAL_*`
  constants for the owner's IDs.

Owner steps (~15 min + Google verification):

1. admob.google.com → sign in with **your** Google account → accept terms.
2. Apps → Add app → Android → package `com.zyro.phototools`
   ("No" if not on a store yet; link the listing later).
3. Copy the **App ID** (`ca-app-pub-…~…`).
4. Ad units → add **Banner** and **Rewarded** units → copy both IDs.
5. Paste the three real IDs into `MonetizationConfig.REAL_*`,
   set `USE_TEST_ADS = false`.
6. Integrate the Google Mobile Ads SDK (`play-services-ads`) and add
   the manifest meta-data `com.google.android.gms.ads.APPLICATION_ID`
   = your App ID. (`INTERNET` + `ACCESS_NETWORK_STATE` are already
   declared, for GitHub app updates only.)
   Only `AdsManager.java` changes. Tools remain on-device; only the ad
   SDK uses the internet in the ads build.
7. Host `PRIVACY.md` at a public URL; add it in AdMob + store listing.
8. Complete identity/tax/payment profile; address PIN after ~$10 earned;
   payout monthly after the $100 threshold.

Premium purchase likewise needs the owner's Play Console ($25 one-time,
12 testers × 14 days closed testing for new personal accounts) or Samsung
Galaxy Store seller account (free). Suggested price $2.99/month or
$14.99 lifetime: owner decides. See `STORE-LISTING.md`.

## Privacy

All tools run on-device. Photos, signatures, CNIC images and PDFs never
leave the phone; no account, no analytics, no tracking. Internet is
used only for GitHub update checks/downloads when enabled in Settings.
See `PRIVACY.md`.

## Search keywords

Photo size reducer, reduce photo size in KB, photo compressor, passport size photo maker, FPSC photo size, PPSC photo size, NTS photo, online passport photo 35x45, IBPS photo and signature size, SSC signature size, UPSC photo size, CNIC photo, job form photo, exam form photo, image to PDF converter, PDF to image converter, resize image, convert JPG PNG WebP, offline photo tools, Android utility app, Pakistan job forms.
