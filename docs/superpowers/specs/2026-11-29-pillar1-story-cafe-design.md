# Pillar 1 Design: Story Café Off-Script, Career & Hospitality Pack, and Scenario Artwork

**Date:** 2026-11-29  
**Project:** Polyglot Studio (Android — Kotlin / Jetpack Compose / Firebase AI Logic)  
**Target Milestone:** Pre-Application Prototype Upgrade for **DICT Startup Grant Fund (Track B: Prototype → MVP)**

---

## 1. Intent & Why

Polyglot Studio is preparing for DTI/SEC registration and a **DICT Startup Grant Fund (Track B)** submission. To win Track B, the prototype must prove clear differentiation against Duolingo in a 3-minute live demo while addressing a high-urgency Philippine market wedge:

1. **Primary Paying Wedge:** Career-driven Filipino bilingual job-seekers (Japan SSW / JLPT N5–N4 / JFT-Basic; Spanish & French bilingual BPO agents).
2. **Pilot Distribution Wedge:** Philippine universities & TESDA programs (BSHM, Tourism, Maritime, Foreign Language electives).
3. **B2B Companion Expansion:** Local language review centers & private tutors.
4. **Broad Play Store Base:** General self-learners, anime/culture fans, and travelers.

Today, Story Café ([StoryGameScreen.kt](../../../app/src/main/java/com/example/ui/games/StoryGameScreen.kt)) runs 100 offline 3-turn branching stories (`34` Japanese, `33` Spanish, `33` French), all sharing only 3 banner images (ramen stall, Madrid plaza, Parisian café), with Career/Hospitality stories buried mostly in `Advanced` and `continueStoryTurn` in [FirebaseAiRepository.kt](../../../app/src/main/java/com/example/data/ai/FirebaseAiRepository.kt) unused.

**Pillar 1** turns Story Café into the flagship live-demo differentiator across **Japanese, Spanish, and French**:
- Learners keep instant **Guided (Offline)** branching for low-data commutes, and can switch any story into **Off-Script (AI)** mode to **speak or type freely**, get dynamic in-character replies with native TTS audio, and receive **Naturalness + Politeness/Register** coaching.
- Six new **Beginner & Intermediate Career/Hospitality** scenarios (2 per language) bring urgent workplace roleplay to entry-level learners right away, surfaced by a category filter in the Story Picker.
- Six new **custom scenario illustrations** in the exact hand-inked warm-parchment style replace generic ramen/plaza/café banners on Career and Hospitality stories.

---

## 2. Approaches Considered & Selected

Three approaches were evaluated for the pre-application window:

1. **Approach 1 — Speaking & Career-Readiness Flagship (Selected; executing Pillar 1 first):** Deepen Story Café (Pillar 1), then Echo Voice Arena (Pillar 2), then Phrasebook Loop & Readiness/Quota (Pillar 3). Reuses existing `continueStoryTurn`, `WavAudioRecorder`, and Kokoro tooling for maximum live-demo contrast against Duolingo while reserving Play Billing, CameraX calligraphy, and B2B cohort portals for funded Track B milestones.
2. **Approach 2 — All-5-Games Upgrade Pre-Application:** Rejected for pre-application due to 2×–3× engineering scope right before DTI/SEC registration and grant writing.
3. **Approach 3 — Pilot-First B2B Cohort Portal Pre-Application:** Deferred to funded Track B milestones so the pre-application demo leads with consumer-visible AI differentiation.

The user directed us to complete **Pillar 1** (Japanese, Spanish, French + scenario-based artwork) first as its own deliverable before moving to Pillars 2 and 3.

---

## 3. Goals, Non-Goals & Anti-Goals

### Goals
- Support **Guided (Offline)** and **Off-Script (AI)** modes on every story in Story Café across Japanese, Spanish, and French.
- Enable **voice-first Off-Script replies** (raw `audio/wav` sent to Gemini for combined transcription + in-character reply + naturalness + politeness/register grading) plus **typed text fallback** and an on-demand **"Whisper Hint"** (2 suggested replies).
- Add **6 new Career & Hospitality stories** (1 Beginner + 1 Intermediate per language) conforming to the existing 6-node diamond DAG schema, with bundled offline Kokoro `.m4a` clips generated via `tools/generate_story_audio_kokoro.py`.
- Add a **Story Picker category filter** (`All`, `Career & BPO`, `Hospitality`, `Everyday`).
- Generate **6 scenario-matched WebP illustrations** in the existing hand-inked illustration style and map them by story/category in `StoryCatalog.kt`.

### Non-Goals
- Echo Voice Arena A/B playback & syllable diagnostics (Pillar 2).
- Phrasebook-fed Cards/Quiz, Career Readiness Scorecard, daily AI quota UI, or Play Billing (Pillar 3 / Track B milestones).
- Gemini Live WebSocket streaming inside Story Café (turn-based multimodal `generateContent` keeps cost predictable, works with intermittent connectivity, and produces structured register/naturalness scores).
- Generating 100 individual illustrations for legacy everyday stories.
- Any Firestore schema or `firestore.rules` changes.

### Anti-Goals (Failure Conditions)
- **Breaking Offline Guided Mode or existing tests:** Guided (Offline) must remain the default opening state on `StoryGameScreen` with zero custom text input visible until the user switches to Off-Script (preserving `StoryGameScreenTest`).
- **Silent AI replies:** `StudioViewModel.speakText` currently forces all `"story_*"` keys to offline-only device TTS; AI-generated turns must play through Gemini TTS (falling back to device TTS only if offline/unavailable).
- **Stuck mic or unrecoverable AI errors:** Denied mic permissions, empty recordings, or Gemini timeouts must surface inline errors and allow immediate retry, typed fallback, or switching back to Guided.
- **Firestore write rejections:** Completion summaries must remain ≤ 160 chars using existing `GameSessionRecord` fields only.

---

## 4. Detailed Design

### 4.1 Career & Hospitality Scenarios (6 New Bundled Stories)

Append 2 new stories per language (1 `beginner`, 1 `intermediate`) to `app/src/main/assets/stories/{japanese,spanish,french}.json`. Every story follows the exact 6-node diamond DAG (`n0` → `n1a`/`n1b` → `n2a`/`n2b` → `n3`, 2 choices per non-terminal node, `naturalness` in `60..100`, kana-only `npcReading` for Japanese):

| ID | Language | Level | Category | Title | Setting / Focus | Artwork Key |
|---|---|---|---|---|---|---|
| `jp_s_035` | Japanese | `beginner` | `Career` | SSW Job Interview Intro | Introducing yourself, experience, and polite motivation (`です/ます`) at a Tokyo employer interview | `jp_interview` |
| `jp_s_036` | Japanese | `intermediate` | `Hospitality` | Care & Guest Support Shift | Assisting a Japanese resident or ryokan guest politely with meals, room comfort, and schedule | `jp_hospitality` |
| `es_s_034` | Spanish | `beginner` | `Career` | BPO Customer Support Call | Answering a Spanish client call with *usted*, verifying account info, and confirming the issue | `es_bpo` |
| `es_s_035` | Spanish | `intermediate` | `Hospitality` | Hotel Check-In Mix-Up | Resolving a room reservation error warmly and professionally at a Madrid front desk | `es_hotel` |
| `fr_s_034` | French | `beginner` | `Career` | Bilingual Client Support Call | Greeting a French caller with *vous*, confirming order/account details, and giving next steps | `fr_bpo` |
| `fr_s_035` | French | `intermediate` | `Hospitality` | Hotel Concierge Request | Assisting a Parisian boutique hotel guest with airport transfers, dining, and special requests | `fr_concierge` |

**Offline Audio Clips:** Run `tools/.venv-kokoro/Scripts/python.exe tools/generate_story_audio_kokoro.py` to generate the 36 new `.m4a` clips (`6 stories × 6 nodes`, bringing total clips from `600` to `636` and total stories from `100` to `106`). Existing 600 clips are untouched.

### 4.2 Scenario-Matched Artwork (6 New WebP Banners)

Generate 6 landscape illustrations (`900×672` / 4:3, matching existing `img_story_{japan,spain,france}.webp`) in the **same bold-ink flat editorial illustration style** (warm parchment palette, clean dark `#1E1B24` outlines, language accent colors: Japanese vermilion `#E84A3C`, Spanish amber `#E89B1C`, French cobalt `#2F6FED`), saved as WebP in `app/src/main/res/drawable-nodpi/`:

1. `img_story_jp_interview.webp` — Clean modern Japanese interview room with wooden table, interviewer, resume folder, and Tokyo skyline window (vermilion accents).
2. `img_story_jp_hospitality.webp` — Warm Japanese ryokan / care reception lounge with shoji screen, tea tray, and welcoming host desk (vermilion accents).
3. `img_story_es_bpo.webp` — Sunlit bilingual support workstation with headset, laptop, coffee mug, and warm Madrid terracotta/amber tones.
4. `img_story_es_hotel.webp` — Spanish boutique hotel reception desk with arched doorway, brass room keys, and potted olive plant (amber accents).
5. `img_story_fr_bpo.webp` — Bright modern French client-support desk with headset, laptop, and Parisian Haussmann window view (cobalt-blue accents).
6. `img_story_fr_concierge.webp` — Classic Parisian boutique hotel concierge desk with cobalt-and-gold trim, brass service bell, and key rack.

**Mapping Rule in `StoryCatalog.kt`:**
- Parse optional `"artwork"` string from each story JSON object.
- Resolve `drawableFor(language, category, artworkKey)`:
  1. Explicit `artworkKey` match (`jp_interview`, `jp_hospitality`, `es_bpo`, `es_hotel`, `fr_bpo`, `fr_concierge`).
  2. Category fallback for existing stories (so legacy stories get upgraded automatically):
     - `Career` or `Business` → `img_story_jp_interview` / `img_story_es_bpo` / `img_story_fr_bpo`
     - `Hospitality`, `Hotel`, `Lodging`, or `Health` → `img_story_jp_hospitality` / `img_story_es_hotel` / `img_story_fr_concierge`
  3. Language default fallback → existing `img_story_japan`, `img_story_spain`, `img_story_france`.

### 4.3 Story Picker Category Filter

Add `StoryFilterGroup` enum (`ALL`, `CAREER`, `HOSPITALITY`, `EVERYDAY`) inside Story Café's Story Picker dialog:
- `CAREER`: categories `Career`, `Business`
- `HOSPITALITY`: categories `Hospitality`, `Hotel`, `Lodging`
- `EVERYDAY`: all other categories
- `ALL` (default): shows all stories for the active `(language, difficulty)`, preserving exact ordering and existing `story_picker_item_<idx>` behavior.
- Filter chips (`testTag("story_filter_all")`, `story_filter_career`, `story_filter_hospitality`, `story_filter_everyday`) show counts or hide empty chips gracefully if a `(language, difficulty)` slice has 0 matches in a group (with `All` always shown).
- **Our call:** Default filter is `ALL` on open, and new Career/Hospitality stories are appended to each language JSON so existing `stories.first()` assertions in `StoryGameScreenTest` (`jp_s_001` = *Midnight Ramen Counter*) remain 100% intact.

### 4.4 Hybrid Guided (Offline) vs. Off-Script (AI) Mode

#### Mode Selection & Lifecycle
- **Default mode:** `StoryPlayMode.GUIDED` (existing offline branching experience, unchanged).
- **Mode Switcher:** A compact 2-segment toggle bar directly below the story switcher bar:
  - `Guided (Offline)` (`testTag("story_mode_guided")`)
  - `Off-Script (AI)` (`testTag("story_mode_offscript")`)
- Top bar `skillLabel` reflects the active mode: `"${difficulty.label} • Offline"` vs. `"${difficulty.label} • AI Roleplay"`.
- Switching modes resets the active dialogue back to `openingNode` (`n0`, `Turn 0/3`) cleanly (clearing in-flight recording/AI calls) so Guided and Off-Script turn counts and scores never mix.
- Switching language, difficulty, or story resets to `Turn 0/3` in the active mode.

#### Off-Script Turn Flow (3-Turn Round)
- **Round length (Our call):** Fixed **3 learner turns** (`Turn 0/3` → `Turn 3/3`), matching Guided mode's completion rhythm and bounding API cost to at most 3 Gemini calls per story round. On Turn 3, Gemini delivers a natural closing line (`isClosingTurn = true` prompt instruction), and the bottom bar switches to `"Complete Story (+XP)"`.
- **Learner Input Options (Bottom Composer in Off-Script mode):**
  1. **Speak Reply (Primary):** Tap-to-record / tap-to-stop button (`testTag("story_offscript_mic")`) using `WavAudioRecorder` with live amplitude waveform strip, runtime `RECORD_AUDIO` permission request, auto-stop cap, and `DisposableEffect` cleanup (matching `VoiceQuizGameScreen.kt`). Stopping sends `wavBytes` directly to Gemini (`continueStoryTurnFromAudio`).
  2. **Type Reply (Fallback):** Single-line `OutlinedTextField` (`testTag("story_offscript_input")`) + Send button (`testTag("story_offscript_send")`) for quiet environments, accessibility, or denied mic permission. Submitting sends text to Gemini (`continueStoryTurn`).
  3. **Whisper Hint (Anti-Anxiety Lifeline):** Collapsible pill button (`testTag("story_whisper_hint")`) collapsed by default. Tapping expands 2 suggested replies (`StoryChoiceSeed`: target text + phonetic + English). Tapping a hint pre-fills the text box (so the learner can edit or read it aloud, rather than silently bypassing practice) or lets them send immediately. On Turn 0, hints come from `openingNode.choices`; on Turns 1–2, hints come from the previous `StoryTurnResponse.suggestedReplies`.
- **User Turn Bubble:**
  - For typed replies: renders the typed text.
  - For spoken replies: renders `response.userTranscript` (what Gemini heard) with a subtle `"Spoken"` badge so the learner sees how clearly they came across.
- **Feedback Banner above AI Host Bubble:**
  - Displays `"Naturalness ${score}% • ${politenessRegister}"` badge (color-coded: success for `Polite`/`Formal` or score ≥ 80; warning/accent for `Casual` when workplace polite is expected; danger/accent for `Too Blunt`) plus `replyFeedback` and `registerTip`.
- **TTS for AI Host Lines (Critical Audio Fix):**
  - Update `StudioViewModel.speakText` ([StudioViewModel.kt](../../../app/src/main/java/com/example/ui/studio/StudioViewModel.kt#L190)) so only bundled offline nodes (`key.startsWith("story_node_")`) bypass Gemini TTS.
  - AI-generated host bubbles use speaker key `"story_ai_${story.id}_$index"`, routing through Gemini TTS (`synthesizeSpeechPcm` → `PcmAudioPlayer`) with automatic fallback to offline `DeviceSpeech`.
  - **Our call:** Host audio plays on tap (not auto-play) to match Guided mode and avoid audio/mic conflicts in live pitch demos.
- **Error Handling:**
  - Starting mic capture stops any active TTS playback first so the mic never records host audio.
  - Inline error banner inside the Off-Script composer if recording is empty (`wavBytes.size <= 44`), Gemini returns a blank/`(inaudible)` transcript (does not consume a turn), mic permission is denied, or Gemini fails/times out—never locking the user out of typing, retrying, or switching back to `Guided (Offline)`.

### 4.5 AI Contract & Structured Schema (`FirebaseAiRepository.kt`)

Extend `StoryTurnResponse`:
```kotlin
data class StoryTurnResponse(
    val userTranscript: String = "",
    val npcLine: String,
    val npcPhonetic: String,
    val npcEnglish: String,
    val replyFeedback: String,
    val naturalnessScore: Int,
    val politenessRegister: String = "Polite", // "Formal" | "Polite" | "Casual" | "Too Blunt"
    val registerTip: String = "",
    val suggestedReplies: List<StoryChoiceSeed>
)
```

Update `storyModels` JSON schema to include `userTranscript`, `politenessRegister`, and `registerTip` alongside existing fields, using the existing `FAST_FALLBACK_MODELS` (`gemini-3.5-flash-lite` → `gemini-3.8-flash`) with `MODEL_FALLBACK_TIMEOUT_MS`.

Provide two repository methods sharing one parser (`parseStoryTurnResponse`):
1. `continueStoryTurn(scenarioTitle, scenarioSetting, scenarioCategory, language, difficulty, historySummary, userReply, isFinalTurn)` — text turn.
2. `continueStoryTurnFromAudio(wavBytes, scenarioTitle, scenarioSetting, scenarioCategory, language, difficulty, historySummary, isFinalTurn)` — multimodal `inlineData(wavBytes, "audio/wav")` + text prompt instructing Gemini to transcribe the learner's utterance into `userTranscript`, judge pragmatic naturalness & politeness register for the specific scenario (e.g., `です/ます`/keigo in JP, *usted* in ES career/hospitality, *vous* in FR career/hospitality), respond in character, and close cleanly if `isFinalTurn == true` (returning empty `suggestedReplies` on the closing turn).

### 4.6 Dependency Injection & Testability

Keep `StoryGameScreen` unit-testable without live Firebase/Gemini calls:
- Add optional parameters to `StoryGameScreen` (defaulting to `null`, wired in `AppNavigation.kt` to `aiRepository`):
  - `onContinueOffScriptText: (suspend (StoryOffScriptTextRequest) -> StoryTurnResponse)? = null`
  - `onContinueOffScriptAudio: (suspend (StoryOffScriptAudioRequest) -> StoryTurnResponse)? = null`
- When both callbacks are `null` (e.g. legacy tests or pure offline preview), the Off-Script toggle still renders cleanly or shows an inline `"AI roleplay unavailable in offline preview"` state without crashing, while new Robolectric tests pass fake lambdas to verify the complete 3-turn Off-Script text flow, Whisper Hint flow, Politeness/Register badge display, error recovery, and mode-switching reset.

### 4.7 Session Completion & Cloud Sync

No Firestore schema or `firestore.rules` changes. On completing a 3-turn Off-Script round:
- Score = average of the 3 `naturalnessScore`s (clamped `50..100`).
- XP = `55 + (userTurnCount * 10)` (slightly higher reward than Guided's `45 + turns * 8` to incentivize active production, well within Firestore's `0..10000` cap).
- Summary = `"${language.displayName} Story Café (Off-Script): ${story.title} ($userTurnCount turns, $avg%)"` (truncated to ≤ 160 chars by `ProgressRepository`).

---

## 5. Calls Left to the Builder

- Exact Compose styling/spacing of the Guided/Off-Script segmented control, Whisper Hint card, and Politeness badge colors using existing `LocalStudioPalette` tokens and WCAG contrast ratios.
- Exact wording of the 6 new diamond-DAG story scripts (must be culturally accurate, level-appropriate, kana-only `npcReading` for Japanese, and verified with `StoryCatalogTest`).
- Image generation prompts and WebP compression settings targeting clean visual consistency with `img_story_{japan,spain,france}.webp` and ≤ ~80 KB per banner.
- Unit tests covering `parseStoryTurnResponse`, `StoryCatalog` artwork & 106-story / 636-clip invariants (updating hardcoded `100`/`600` and `12`/`11` count assertions in `StoryCatalogTest` and `StoryGameScreenTest` to `106`/`636` and `13`/`12`), `StudioViewModel.speakText` key routing (`story_node_` vs `story_ai_`), and `StoryGameScreen` Off-Script + category filter flows.
