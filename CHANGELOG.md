# Changelog

All notable changes to Polyglot Studio for Android. Versions follow `versionName` in
`app/build.gradle.kts`. The release workflow (`.github/workflows/release.yml`) publishes the
section for a version as its GitHub Release notes.

## [1.3.1] - 2026-12-04

`versionCode 6` · Updates over v1.3.0 in place; no reinstall needed.

### Fixed
- **Lumi, grammar explanations and Live Voice failed on every phone** with "couldn't verify this
  copy of the app" or "Channel was closed by the server." The reCAPTCHA key only accepted apps
  installed from Google Play, so App Check rejected every APK downloaded from GitHub
  ("403 App attestation failed"). The app now uses a new key that accepts non-Play installs.
- Live Voice errors now name the real cause, like the rest of the AI features, instead of showing
  the raw "Channel was closed by the server."

### Developer
- New reCAPTCHA (Fraud Defense) key `6Ld-yj4u…pjXL` with "Support non-Play Store apps" on,
  registered in Firebase App Check. That setting can only be chosen when a key is created.
  The old key `6LfwXT0u…49LG` is no longer used.

## [1.3.0] - 2026-12-03

`versionCode 5` · Updates over v1.2.1 in place; no reinstall needed.

### Added
- **In-app tester feedback form.** A 4-step form (Overall Vibe, Health Check, Your Thoughts,
  Roadmap & Send) that sends answers straight to the Polyglot Studio tester feedback Google Form,
  with no browser needed. Open it from the "Enjoying the games?" card on the Progress page.
- The form fills in your phone model, Android version, the languages you practiced and the parts
  of the app you tried. You can review and change them before sending.
- Quick-answer chips for bug notes, "liked most" and "improve next".
- The form offers itself once, after you finish your first game. It stops asking once you've seen
  it or sent feedback.

## [1.2.1] - 2026-12-02

`versionCode 4` · First signed release build.

**Uninstall v1.2.0 or earlier first.** Those were debug builds signed with a different key, so
Android can't update over them. Progress is saved to your account and returns when you sign in.

### Fixed
- **"An internal error has occurred. [ Firebase App Check token is invalid ]"** on sign-in and
  account creation for anyone whose phone wasn't registered as a test device. Earlier downloads
  were debug builds, which only pass App Check on hand-registered phones. This is a release build
  verified with reCAPTCHA (Fraud Defense), so it works on any phone.
- AI Tutor, Live Tutor and speech scoring no longer say "couldn't verify this copy of the app" on
  unregistered phones, for the same reason.
- The release build no longer crashes at launch: R8 was removing WorkManager's database class.

### Developer
- New release signing key (`my-upload-key.jks`, not in git). Its SHA-1 and SHA-256 are registered
  in Firebase; the release workflow needs `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD` and
  `KEY_PASSWORD` and no longer publishes a debug APK.
- New Android reCAPTCHA key registered as the App Check provider.
- The release asset is always named `polyglot-studio.apk`, so
  `releases/latest/download/polyglot-studio.apk` (used by the website and printed QR codes) always
  downloads the newest version.

## [1.2.0] - 2026-11-30

`versionCode 3` · Wave 4 ("honest app") plus the curated content expansion.

### Added
- **Continue as …** — the sign-in screen remembers your last Google account (name and email
  only) and signs you back in with one tap. After signing out, the app waits for you instead of
  signing you straight back in.
- **Finish setting up** — a one-time step after your first Google sign-in: pick a username
  (shown instead of your real Google name), confirm your age (13+, checked on the phone and not
  stored), and agree to the Terms. Under-13 sign-ins are refused and their new login is deleted.
- **Save your account first** — username-only accounts get a warning on Sign Out and can be
  linked to Google to keep their progress; signing out anyway needs a second tap.
- **On-device handwriting grading** for Ink & Stroke Studio (ML Kit Digital Ink, Japanese /
  Spanish / French). Downloads a small handwriting model once per language.
- **100-item practice pools** per level for Ink & Stroke, Syntax Sprint Quiz and Echo Voice Arena
  (`assets/curated/`); each round draws a fresh random set (6 / 8 / 6 items).
- **Fresh AI Set** button — ask Gemini for a brand-new round in Ink & Stroke and Voice Arena.
- **853 new Kokoro pronunciation clips** for the new practice content, fully offline.
- **First-run onboarding** — pick a language, goal, daily target and level, then a short tour.
  Every step can be skipped.
- **In-app feedback** — star rating plus an optional message, saved to your account.

### Changed
- **Honest pronunciation scoring** (Speech Guide "Try" and Echo Voice Arena): silent recordings
  score 0% on the phone and are never sent; Gemini now transcribes *without* being told the target
  phrase, and the score is calculated on the phone by comparing what was heard with the target.
  Japanese compares romaji, so kanji vs kana spelling doesn't matter.
  _Device test: silence 0% (was 100%), ありがとう 92%, さようなら 18%._
- **Honest Ink & Stroke grading** — a drawing passes only if the handwriting reader recognises the
  character as one of its top 3 guesses, with feedback such as "it looks more like 「W」".
  Grading no longer calls Gemini, so it can never be "busy".
- **Honest error messages** — AI features now name the real cause ("couldn't verify this copy of
  the app", "reached its AI limit", "needs an internet connection") instead of always "busy".
- Speech Guide's "Tap any sound…" header, the Ink & Stroke card and the sign-in feature chips no
  longer claim Gemini does the grading and voices.

### Fixed
- Readable Google sign-in errors, including an unregistered signing fingerprint that Android
  reported as a silent "[16] Account reauth failed".
- Speech Guide shows each sound's own articulation tip for heard-but-imperfect attempts.

### Developer
- Firestore rules: new `users/{uid}/feedback` collection (create-only, validated).
  **Deploy `firestore.rules` before releasing**, or feedback submissions are rejected.
- New dependency: `com.google.mlkit:digital-ink-recognition:19.0.0`.
- CI runs on `main`, `wave-*` branches and pull requests, and uploads the debug APK; a new release
  workflow builds, tests and publishes a GitHub Release when a `v*` tag is pushed.
- Unit tests: 131 (run with `-PexcludeEmulatorTests=true`; `ProgressRepositoryRuleTest` needs the
  Firebase emulator).

### Known issues
- **Debug builds need a registered App Check debug token per phone.** On a phone that isn't
  registered, AI features show "couldn't verify this copy of the app". Read the token with
  `adb logcat -s DebugAppCheckProvider` and add it in Firebase Console → App Check → Apps →
  Manage debug tokens. Release builds will use Play Integrity (Wave 5).
- Gemini TTS is still used for phrases without a bundled clip and for AI-generated rounds.

## [1.1.0] - 2026-11-26

`versionCode 2` · Waves 1-3.

- Faster and lighter: custom icons replace `material-icons-extended`, WebP art, 28 kbps story
  audio, off-main-thread loading (~30% smaller APK, ~49% lower RAM).
- 27 Kokoro clips for every Speech Guide phoneme and Voice Arena prompt.
- Lumi AI Tutor Markdown rendering and fast-first Gemini model fallback.
- WCAG AA light and dark palettes; multi-weight bundled fonts.
- Fixes: Speech Guide bookmark saving, Live Session mic cleanup, TTS truncation, bounded
  30-second recording.

## [0.1.0] - 2026-11-21

- First public build of Polyglot Studio.
