# Wave 5 — Release-ready

_Plan written 2026-11-29. Branch at time of writing: `wave-4`._

## Goal

Make the **release build** work for real users — not just the debug build on our test OPPO —
and meet Google Play's rules.

**Done when:** a release build installed fresh on a phone that has never had the app can sign in
with Google, finish setup, use the Tutor, Speech and Ink & Stroke, play Story Café offline, and
**delete its account** — with no debug tokens anywhere.

## Where we start (end of Wave 4)

| Commit | Step | What |
|---|---|---|
| `acc7d8d` | 4.0 | Continue-as sign-in, sign-out protection, "Finish setting up" (username + 13+ check) |
| `bb9229a` | 4.1 + 4.2 | Honest AI error messages; honest speech scoring (silence 0%, ありがとう 92%, さようなら 18%) |
| `4d71ddf` | 4.3 | Honest on-device Ink & Stroke grading (ML Kit Digital Ink) |
| `9084ed8` | 4.4a | Outdated "Gemini Vision" / "Gemini TTS" / "Calligraphy Vision" labels fixed |

Still open from Wave 4, handed to the content session: Kokoro clips for phrases with no bundled
audio (the new 100-item pools), the Japanese quiz hint text read aloud ("(wa)", "(I am a
student.)"), and the "Gemini is analyzing your pronunciation…" label in Voice Arena.

## Two blockers to know first

1. **The release signing key is not on this PC.** `app/build.gradle.kts` expects
   `my-upload-key.jks` (or a `KEYSTORE_PATH` environment variable); it is missing. Without it
   there is no release build and no release fingerprint.
2. **Play Integrity only trusts apps installed from Google Play** (including Play's private
   internal testing track). A release APK shared directly fails the check. Wave 5 therefore needs
   a **Play Console app with an internal testing track**. A new developer account costs a one-time
   US$25 and identity verification can take several days.

## Steps

| # | Step | Who | Needs first | Size |
|---|---|---|---|---|
| **5.0** | Locate the release keystore; create the Play Console app + internal testing track | **Owner** | — | Short, but Play account checks can take days |
| **5.1** | **Play Integrity App Check** for release builds, replacing reCAPTCHA (`core/AppCheckInit.kt` + one dependency). Debug builds keep debug tokens. | Claude | Nothing to write; 5.0 + 5.2 to test | Small |
| **5.2** | Register **release fingerprints** (SHA-1 and SHA-256) in Firebase for the upload key **and** Play's app-signing key; enable the Play Integrity API | Claude prints them, **owner** pastes them in Firebase | 5.0 | Small |
| **5.3** | **"Delete my account"** in the app (Firestore progress, login, local data; re-confirm with Google) **plus a web deletion link** — required by Play for apps that create accounts | Claude | Content session's `AppNavigation` / Progress work committed | Medium |
| **5.4** | **Privacy Policy and Terms update** (`ui/auth/LegalContent.kt`, last updated 2026-11-21): Google sign-in data, username, birthday checked but not stored, voice sent to Gemini only for transcription, drawings graded on the phone, account deletion. Plus **draft answers for Play's Data Safety form**. | Claude drafts, **owner** reviews and submits | Nothing | Small–medium |
| **5.5** | **Full test suite green**, including `ProgressRepositoryRuleTest` (needs the Firebase emulator) — locally and in `.github/workflows/ci.yml`. Remove the `failFast` setting that hid real test counts. | Claude | Nothing | Small |
| **5.6** | **Release build check on real phones**: R8-shrunk release from internal testing on the OPPO plus one other phone; checklist run with ARTEMIS and ADB | Claude + owner installs from Play | 5.1–5.5 | Medium |
| **5.7** | Version **1.2.0** (versionCode 3), release notes, git tag | Claude | 5.6 passes | Small |

## Order and timeline

```
Now (no conflicts)            After content session commits       After Play setup (5.0)
──────────────────            ─────────────────────────────       ──────────────────────
5.1 Play Integrity code  ──┐                                      5.2 register fingerprints
5.4 Privacy + Data Safety  ├──►  5.3 Delete my account  ───────►  5.6 release test on phones
5.5 tests green          ──┘                                      5.7 version 1.2.0 + tag
```

- **Session 1 (now):** 5.1, 5.4, 5.5 — none touch the content session's files.
- **Session 2:** 5.3, once the content session's work is committed.
- **Session 3:** 5.2, 5.6, 5.7, once the keystore and Play internal testing exist.

**Critical path:** keystore → Play Console app → Play app-signing fingerprint → Firebase
registration → Play Integrity works → release test. Start 5.0 early; it has the longest wait.

## Release checklist (5.6)

- [ ] Fresh install from the internal testing track (no previous app data)
- [ ] Continue with Google → Finish setting up (username, birthday, Terms)
- [ ] Under-13 birthday is refused (spare Google account only — it deletes the login)
- [ ] Sign out → "Continue as …" → back in, progress intact
- [ ] AI Tutor reply; Live Voice Tutor connects
- [ ] Speech "Try": silence = 0%, correct word high, wrong word low
- [ ] Ink & Stroke: handwriting model downloads; correct character passes, wrong one fails
- [ ] Story Café works in airplane mode
- [ ] Error messages name the real cause (airplane mode → "needs an internet connection")
- [ ] Delete my account removes Firestore data and the login
- [ ] No App Check 403 errors in logcat

## Open decisions

1. Where is the release keystore (`my-upload-key.jks`) — AI Studio, another PC, or a CI secret?
2. Is there already a Google Play developer account, or does 5.0 include creating one?
3. Should the content session commit to its own branch rather than `wave-4`? (Both sessions
   share one working folder, which is currently on `wave-4`.)
