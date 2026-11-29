# Pillar 1: Story Café Off-Script, Career Pack & Scenario Artwork Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade Story Café across Japanese, Spanish, and French with hybrid Guided (Offline) / Off-Script (AI voice + text) roleplay, 6 new Beginner/Intermediate Career & Hospitality scenarios with offline Kokoro audio, a Story Picker category filter, and 6 custom scenario-matched WebP illustrations.

**Architecture:** Preserve the existing 100% offline 6-node diamond DAG catalog and default Guided UX while layering an opt-in Off-Script mode backed by `FirebaseAiRepository`'s existing `FAST_FALLBACK_MODELS` structured-JSON pipeline and `WavAudioRecorder`. Split the new Off-Script composer UI into a focused composable (`StoryOffScriptComposer.kt`), extend `StoryCatalog` with explicit/category artwork mapping and `StoryFilterGroup`, and narrow `StudioViewModel`'s offline-only story audio guard from `"story_"` to `"story_node_"` so AI-generated lines play via Gemini TTS.

**Tech Stack:** Kotlin · Jetpack Compose · Material 3 · Firebase AI Logic (`firebase-ai`) · Android `AudioRecord`/`AudioTrack` · Kokoro TTS (`tools/.venv-kokoro`) · JUnit4 / Robolectric / Compose UI Test · Gradle (`.\gradlew.bat`)

**Spec:** [2026-11-29-pillar1-story-cafe-design.md](../specs/2026-11-29-pillar1-story-cafe-design.md)

---

## Global Constraints

- Android `minSdk = 24`, `compileSdk = 36`, Kotlin / Jetpack Compose / Material 3 with existing `LocalStudioPalette` tokens and `StudioIcons` / `material-icons-core` (do not add `material-icons-extended`).
- Zero changes to Firestore document schemas or `firestore.rules` (`GameSessionRecord.summary` ≤ 160 chars, `xpEarned` in `0..10000`, `scorePercent` in `0..100`).
- Default opening state of `StoryGameScreen` MUST remain Guided (Offline) with no `story_custom_input` / Off-Script input box visible until the user switches to `Off-Script (AI)`.
- Every bundled story in `assets/stories/{japanese,spanish,french}.json` MUST remain a valid 6-node diamond DAG (`n0`, `n1a`, `n1b`, `n2a`, `n2b`, `n3`), have kana-only `npcReading` for Japanese (no kanji), `naturalness` in `60..100`, and a matching offline Kokoro `.m4a` clip in `assets/audio/stories/<lang>/<storyId>_<nodeId>.m4a`.
- Final catalog counts after Task 2: **106 stories** (`36` JP: `13/12/11`, `35` ES: `12/12/11`, `35` FR: `12/12/11`) and **636 Kokoro clips**.
- Scenario artwork banners live in `app/src/main/res/drawable-nodpi/` as `900×672` WebP files matching the hand-inked flat editorial style of `img_story_{japan,spain,france}.webp`.
- Do not disturb unrelated uncommitted auth changes already in the working tree (`AuthManager.kt`, `AuthDialogs.kt`, `AuthScreen.kt`, `RememberedAccount*`). Stage only Pillar 1 files per commit.

---

## Review Focus

1. **Malformed or partial JSON from Gemini in Off-Script mode** (e.g., unexpected `politenessRegister` string, score outside `0..100`, or non-empty hints on closing turn) → `parseStoryTurnResponse` normalizes `politenessRegister` to `{Formal, Polite, Casual, Too Blunt}`, clamps score to `0..100`, and clears hints on final turns instead of crashing (pinned in **Task 3**).
2. **Inaudible or blank spoken audio in Off-Script mode** (`userTranscript` blank or `"(inaudible)"`) → surfaces an inline retry message, does **not** increment `userTurnCount`, and preserves existing hints without adding empty bubbles (pinned in **Task 5**).
3. **Switching mode (Off-Script → Guided) while an AI request or recording is in flight** → cancels/ignores stale AI responses and cancels mic capture so late replies never leak into Guided turns (pinned in **Task 5**).
4. **Story Picker category filter slice with zero matching stories** (e.g., `Advanced` + a group with no matches, or small `storiesOverride`) → hides empty filter chips while keeping `All` always visible, and selecting a filtered story maps back to its true index in the full level list without out-of-bounds bugs (pinned in **Task 6**).
5. **TTS key routing boundary between bundled offline nodes and AI Off-Script turns** → `"story_node_*"` stays strictly offline (never calls Gemini TTS), whereas `"story_ai_*"` uses Gemini TTS and falls back to device TTS when offline/failing (pinned in **Task 4**).

---

## File Structure

- **Create (Assets):** `app/src/main/res/drawable-nodpi/img_story_{jp_interview,jp_hospitality,es_bpo,es_hotel,fr_bpo,fr_concierge}.webp` — 6 scenario-matched `900×672` editorial banners.
- **Create (Audio):** 36 Kokoro clips in `app/src/main/assets/audio/stories/{japanese,spanish,french}/` (`jp_s_035_*`, `jp_s_036_*`, `es_s_034_*`, `es_s_035_*`, `fr_s_034_*`, `fr_s_035_*`).
- **Modify:** `app/src/main/assets/stories/{japanese,spanish,french}.json` — append 2 Career/Hospitality diamond-DAG stories per language.
- **Modify:** `app/src/main/java/com/example/data/content/StoryCatalog.kt` — add `StoryFilterGroup`, parse optional `"artwork"` key, map `drawableFor(language, category, artworkKey)`.
- **Modify:** `app/src/main/java/com/example/data/ai/FirebaseAiRepository.kt` — add `StoryOffScriptTextRequest`, `StoryOffScriptAudioRequest`, extend `StoryTurnResponse`, add `parseStoryTurnResponse`, `normalizePolitenessRegister`, `isInaudibleTranscript`, upgrade `continueStoryTurn`, add `continueStoryTurnFromAudio`.
- **Modify:** `app/src/main/java/com/example/ui/studio/StudioViewModel.kt` — narrow offline-only story TTS guard via `isOfflineOnlyStorySpeakerKey(key)` and expose `stopSpeaking()`.
- **Create:** `app/src/main/java/com/example/ui/games/StoryOffScriptComposer.kt` — focused Off-Script bottom composer (mic button + live waveform, typed fallback input + send, collapsible Whisper Hint 2-reply strip, inline error banner).
- **Modify:** `app/src/main/java/com/example/ui/games/StoryGameScreen.kt` — add `StoryPlayMode` toggle, Off-Script 3-turn state machine & Politeness/Register feedback banner, Story Picker category filter chips, and injectable Off-Script/stop-speaking callbacks.
- **Modify:** `app/src/main/java/com/example/ui/navigation/AppNavigation.kt:435-445` — wire `StoryGameScreen` to `aiRepository` Off-Script methods and `studioViewModel::stopSpeaking`.
- **Create Tests:** `app/src/test/java/com/example/data/ai/StoryTurnParserTest.kt`, `app/src/test/java/com/example/ui/studio/StoryAudioRoutingTest.kt`.
- **Modify Tests:** `app/src/test/java/com/example/data/content/StoryCatalogTest.kt`, `app/src/test/java/com/example/ui/games/StoryGameScreenTest.kt`.

---

### Task 1: Generate 6 Scenario-Matched WebP Illustrations

**Files:**
- Create: `app/src/main/res/drawable-nodpi/img_story_jp_interview.webp`
- Create: `app/src/main/res/drawable-nodpi/img_story_jp_hospitality.webp`
- Create: `app/src/main/res/drawable-nodpi/img_story_es_bpo.webp`
- Create: `app/src/main/res/drawable-nodpi/img_story_es_hotel.webp`
- Create: `app/src/main/res/drawable-nodpi/img_story_fr_bpo.webp`
- Create: `app/src/main/res/drawable-nodpi/img_story_fr_concierge.webp`

**Interfaces:**
- Consumes: Visual style reference from `app/src/main/res/drawable-nodpi/img_story_{japan,spain,france}.webp` (`900×672`, warm parchment `#FAF7F2`, crisp dark `#1E1B24` hand-inked outlines, flat editorial fills, language accent color per locale).
- Produces: Android drawable resource IDs `R.drawable.img_story_jp_interview`, `R.drawable.img_story_jp_hospitality`, `R.drawable.img_story_es_bpo`, `R.drawable.img_story_es_hotel`, `R.drawable.img_story_fr_bpo`, `R.drawable.img_story_fr_concierge`.

- [ ] **Step 1: Generate the 6 scenario illustrations using `image-generator` (matching the existing editorial style)**

Generate 6 landscape (`4:3`) editorial illustrations matching the exact hand-inked outline and warm-parchment style of `img_story_japan.webp`, `img_story_spain.webp`, and `img_story_france.webp` (no garbled text labels inside scenes):
1. `img_story_jp_interview`: Modern Tokyo office interview room, warm wood table, polite interviewer with resume folder, subtle Tokyo skyline window, vermilion `#E84A3C` accents.
2. `img_story_jp_hospitality`: Warm Japanese ryokan / care lounge reception desk with sliding shoji screen, green tea tray, welcoming attendant, vermilion `#E84A3C` accents.
3. `img_story_es_bpo`: Sunlit modern bilingual customer support workstation with headset, laptop, notepad, terracotta/amber `#E89B1C` accents.
4. `img_story_es_hotel`: Spanish boutique hotel reception desk with brick arch, brass room keys on wall rack, potted olive plant, warm amber `#E89B1C` accents.
5. `img_story_fr_bpo`: Bright modern French client-support desk with headset, laptop, coffee cup, Parisian Haussmann window view, cobalt blue `#2F6FED` accents.
6. `img_story_fr_concierge`: Classic Parisian boutique hotel concierge desk with blue-and-gold trim, brass service bell, vintage key rack, cobalt blue `#2F6FED` accents.

- [ ] **Step 2: Resize/convert all 6 generated images to `900×672` WebP in `app/src/main/res/drawable-nodpi/`**

Use Python Pillow (or `ffmpeg`) to center-crop/resize to `900×672` and save as lossy WebP (quality ~82, targeting ≤ 100 KB each) to `app/src/main/res/drawable-nodpi/img_story_*.webp`. Inspect each saved WebP via `read_file` to verify visual quality and style consistency.

- [ ] **Step 3: Verify dimensions and Android resource compilation**

Run:
```powershell
.\gradlew.bat compileDebugKotlin
```
Expected: `BUILD SUCCESSFUL` and all 6 `.webp` files exist at `900×672`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/res/drawable-nodpi/img_story_jp_interview.webp app/src/main/res/drawable-nodpi/img_story_jp_hospitality.webp app/src/main/res/drawable-nodpi/img_story_es_bpo.webp app/src/main/res/drawable-nodpi/img_story_es_hotel.webp app/src/main/res/drawable-nodpi/img_story_fr_bpo.webp app/src/main/res/drawable-nodpi/img_story_fr_concierge.webp
git commit -m "assets: add 6 scenario-matched career and hospitality story banners"
```

---

### Task 2: Add 6 Career & Hospitality Stories, Kokoro Clips, and Artwork/Filter Mapping in `StoryCatalog`

**Files:**
- Modify: `app/src/main/java/com/example/data/content/StoryCatalog.kt`
- Modify: `app/src/main/assets/stories/japanese.json`
- Modify: `app/src/main/assets/stories/spanish.json`
- Modify: `app/src/main/assets/stories/french.json`
- Create (generated): 36 `.m4a` files in `app/src/main/assets/audio/stories/{japanese,spanish,french}/`
- Test: `app/src/test/java/com/example/data/content/StoryCatalogTest.kt`

**Interfaces:**
- Consumes: The 6 `R.drawable.img_story_*` resources from Task 1.
- Produces:
  - `enum class StoryFilterGroup(val label: String) { ALL("All"), CAREER("Career & BPO"), HOSPITALITY("Hospitality"), EVERYDAY("Everyday") }` in `com.example.data.content`
  - `fun StoryDefinition.filterGroup(): StoryFilterGroup`
  - `internal fun StoryCatalog.drawableFor(language: TargetLanguage, category: String, artworkKey: String? = null): Int`
  - 6 new bundled stories (`jp_s_035`, `jp_s_036`, `es_s_034`, `es_s_035`, `fr_s_034`, `fr_s_035`) with 36 Kokoro `.m4a` clips (totals: 106 stories, 636 clips).

- [ ] **Step 1: Update `StoryCatalogTest.kt` with failing assertions for 106 stories, 636 clips, artwork mapping, and `StoryFilterGroup`**

Update counts in `catalog_has_100_stories_split_by_language_and_level` (rename to `catalog_has_106_stories_split_by_language_and_level`):
- Total `106` (`36` JP: `13/12/11`, `35` ES: `12/12/11`, `35` FR: `12/12/11`)
- `every_loaded_story_is_a_valid_3_turn_6_node_diamond_dag` expects `106`
- `every_story_node_has_bundled_kokoro_clip` expects `636`

Add two new tests in `StoryCatalogTest.kt`:
```kotlin
@Test
fun career_and_hospitality_stories_resolve_scenario_artwork_and_fallback_defaults() {
    val jpCareer = StoryCatalog.stories(TargetLanguage.JAPANESE, DifficultyLevel.BEGINNER).first { it.id == "jp_s_035" }
    val jpHosp = StoryCatalog.stories(TargetLanguage.JAPANESE, DifficultyLevel.INTERMEDIATE).first { it.id == "jp_s_036" }
    val jpRamen = StoryCatalog.stories(TargetLanguage.JAPANESE, DifficultyLevel.BEGINNER).first { it.id == "jp_s_001" }
    val esCareer = StoryCatalog.stories(TargetLanguage.SPANISH, DifficultyLevel.BEGINNER).first { it.id == "es_s_034" }
    val esHotel = StoryCatalog.stories(TargetLanguage.SPANISH, DifficultyLevel.INTERMEDIATE).first { it.id == "es_s_035" }
    val frCareer = StoryCatalog.stories(TargetLanguage.FRENCH, DifficultyLevel.BEGINNER).first { it.id == "fr_s_034" }
    val frConcierge = StoryCatalog.stories(TargetLanguage.FRENCH, DifficultyLevel.INTERMEDIATE).first { it.id == "fr_s_035" }

    assertEquals(R.drawable.img_story_jp_interview, jpCareer.drawableRes)
    assertEquals(R.drawable.img_story_jp_hospitality, jpHosp.drawableRes)
    assertEquals(R.drawable.img_story_japan, jpRamen.drawableRes)
    assertEquals(R.drawable.img_story_es_bpo, esCareer.drawableRes)
    assertEquals(R.drawable.img_story_es_hotel, esHotel.drawableRes)
    assertEquals(R.drawable.img_story_fr_bpo, frCareer.drawableRes)
    assertEquals(R.drawable.img_story_fr_concierge, frConcierge.drawableRes)

    // Legacy Advanced Career/Hotel stories inherit category artwork automatically
    val legacyJpInterview = StoryCatalog.stories(TargetLanguage.JAPANESE, DifficultyLevel.ADVANCED).first { it.id == "jp_s_032" }
    val legacyEsHotel = StoryCatalog.stories(TargetLanguage.SPANISH, DifficultyLevel.BEGINNER).first { it.id == "es_s_007" }
    val legacyFrHotel = StoryCatalog.stories(TargetLanguage.FRENCH, DifficultyLevel.BEGINNER).first { it.id == "fr_s_005" }
    assertEquals(R.drawable.img_story_jp_interview, legacyJpInterview.drawableRes)
    assertEquals(R.drawable.img_story_es_hotel, legacyEsHotel.drawableRes)
    assertEquals(R.drawable.img_story_fr_concierge, legacyFrHotel.drawableRes)
}

@Test
fun filterGroup_classifies_career_hospitality_and_everyday_categories() {
    val jpCareer = StoryCatalog.stories(TargetLanguage.JAPANESE).first { it.id == "jp_s_035" }
    val jpBusiness = StoryCatalog.stories(TargetLanguage.JAPANESE).first { it.id == "jp_s_024" }
    val esHotel = StoryCatalog.stories(TargetLanguage.SPANISH).first { it.id == "es_s_035" }
    val jpLodging = StoryCatalog.stories(TargetLanguage.JAPANESE).first { it.id == "jp_s_007" }
    val frCafe = StoryCatalog.stories(TargetLanguage.FRENCH).first { it.id == "fr_s_001" }

    assertEquals(StoryFilterGroup.CAREER, jpCareer.filterGroup())
    assertEquals(StoryFilterGroup.CAREER, jpBusiness.filterGroup())
    assertEquals(StoryFilterGroup.HOSPITALITY, esHotel.filterGroup())
    assertEquals(StoryFilterGroup.HOSPITALITY, jpLodging.filterGroup())
    assertEquals(StoryFilterGroup.EVERYDAY, frCafe.filterGroup())
}
```

- [ ] **Step 2: Run `StoryCatalogTest` to verify it fails**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.data.content.StoryCatalogTest"
```
Expected: FAIL (compile error for missing `StoryFilterGroup` / wrong story counts).

- [ ] **Step 3: Implement `StoryFilterGroup` and `drawableFor(language, category, artworkKey)` in `StoryCatalog.kt`**

In `StoryCatalog.kt`:
- Add `enum class StoryFilterGroup(val label: String)` (`ALL`, `CAREER`, `HOSPITALITY`, `EVERYDAY`) and `fun StoryDefinition.filterGroup(): StoryFilterGroup` (`Career`/`Business` → `CAREER`; `Hospitality`/`Hotel`/`Lodging` → `HOSPITALITY`; else `EVERYDAY`).
- In `parse(json, language)`, read `val category = o.optString("category", "Culture")` and `val artworkKey = o.optString("artwork").takeIf { it.isNotBlank() }` per story and set `drawableRes = drawableFor(language, category, artworkKey)`.
- Implement `internal fun drawableFor(language: TargetLanguage, category: String, artworkKey: String? = null): Int` checking explicit `artworkKey` first (`jp_interview`, `jp_hospitality`, `es_bpo`, `es_hotel`, `fr_bpo`, `fr_concierge`), then category fallback (`Career`/`Business` → interview/bpo; `Hospitality`/`Hotel`/`Lodging`/`Health` → hospitality/hotel/concierge), then language default (`img_story_japan`, `img_story_spain`, `img_story_france`).

- [ ] **Step 4: Append the 6 Career & Hospitality diamond-DAG stories to `assets/stories/{japanese,spanish,french}.json`**

Append (at the end of each JSON array so index `0` stays unchanged):
- `japanese.json`: `jp_s_035` (`beginner`, `Career`, `"artwork": "jp_interview"`, *"SSW Job Interview Intro"*) and `jp_s_036` (`intermediate`, `Hospitality`, `"artwork": "jp_hospitality"`, *"Care & Guest Support Shift"*). Ensure every Japanese node's `npcReading` uses pure kana (zero kanji) and every choice has `naturalness` in `60..100`.
- `spanish.json`: `es_s_034` (`beginner`, `Career`, `"artwork": "es_bpo"`, *"BPO Customer Support Call"*) and `es_s_035` (`intermediate`, `Hospitality`, `"artwork": "es_hotel"`, *"Hotel Check-In Mix-Up"*).
- `french.json`: `fr_s_034` (`beginner`, `Career`, `"artwork": "fr_bpo"`, *"Bilingual Client Support Call"*) and `fr_s_035` (`intermediate`, `Hospitality`, `"artwork": "fr_concierge"`, *"Hotel Concierge Request"*).

- [ ] **Step 5: Generate the 36 offline Kokoro `.m4a` audio clips**

Run:
```powershell
tools\.venv-kokoro\Scripts\python.exe tools\generate_story_audio_kokoro.py
```
Expected: `Done: 36 created, 600 skipped (already exist), 0 failed.`

- [ ] **Step 6: Run `StoryCatalogTest` to verify all 106 stories, 636 clips, artwork mappings, and filter groups pass**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.data.content.StoryCatalogTest"
```
Expected: PASS (all tests in `StoryCatalogTest`).

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/example/data/content/StoryCatalog.kt app/src/main/assets/stories/ app/src/main/assets/audio/stories/ app/src/test/java/com/example/data/content/StoryCatalogTest.kt
git commit -m "feat(stories): add 6 career and hospitality scenarios with Kokoro audio and artwork mapping"
```

---

### Task 3: Extend `FirebaseAiRepository` Off-Script Story Turn Contract (Text + Audio + Politeness)

**Files:**
- Modify: `app/src/main/java/com/example/data/ai/FirebaseAiRepository.kt:226-234,365-395,548-582`
- Create Test: `app/src/test/java/com/example/data/ai/StoryTurnParserTest.kt`

**Interfaces:**
- Consumes: `TargetLanguage`, `DifficultyLevel`, `StoryChoiceSeed`, existing `runWithModelFallback` & `FAST_FALLBACK_MODELS`.
- Produces (in `com.example.data.ai`):
  - `data class StoryOffScriptTextRequest(val scenarioTitle: String, val scenarioSetting: String, val scenarioCategory: String, val language: TargetLanguage, val difficulty: DifficultyLevel, val historySummary: String, val userReply: String, val isFinalTurn: Boolean)`
  - `data class StoryOffScriptAudioRequest(val wavBytes: ByteArray, val scenarioTitle: String, val scenarioSetting: String, val scenarioCategory: String, val language: TargetLanguage, val difficulty: DifficultyLevel, val historySummary: String, val isFinalTurn: Boolean)`
  - Updated `StoryTurnResponse(val userTranscript: String = "", val npcLine: String, val npcPhonetic: String, val npcEnglish: String, val replyFeedback: String, val naturalnessScore: Int, val politenessRegister: String = "Polite", val registerTip: String = "", val suggestedReplies: List<StoryChoiceSeed>)`
  - `internal fun normalizePolitenessRegister(raw: String): String`
  - `fun isInaudibleTranscript(transcript: String): Boolean`
  - `internal fun parseStoryTurnResponse(raw: String, isFinalTurn: Boolean = false): StoryTurnResponse`
  - `suspend fun continueStoryTurn(request: StoryOffScriptTextRequest): StoryTurnResponse`
  - `suspend fun continueStoryTurnFromAudio(request: StoryOffScriptAudioRequest): StoryTurnResponse`

- [ ] **Step 1: Write failing unit tests in `StoryTurnParserTest.kt` (covers normal parsing + Review Focus #1)**

```kotlin
package com.example.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryTurnParserTest {

    @Test
    fun parses_complete_offscript_response_with_register_and_hints() {
        val raw = """
            {
              "userTranscript": "よろしくお願いいたします。",
              "npcLine": "ありがとうございます。前職では何をされていましたか？",
              "npcPhonetic": "A-ri-ga-tou go-za-i-ma-su. Zen-sho-ku de wa na-ni o sa-re-te i-ma-shi-ta ka?",
              "npcEnglish": "Thank you. What did you do in your previous job?",
              "replyFeedback": "Very polished interview greeting.",
              "naturalnessScore": 94,
              "politenessRegister": "Formal",
              "registerTip": "Keigo greeting fits a Tokyo interview well.",
              "suggestedReplies": [
                {"targetText": "ホテルで働いていました。", "phonetic": "Ho-te-ru de ha-ta-ra-i-te i-ma-shi-ta.", "englishMeaning": "I worked at a hotel."},
                {"targetText": "介護の勉強をしていました。", "phonetic": "Ka-i-go no ben-kyou o shi-te i-ma-shi-ta.", "englishMeaning": "I studied caregiving."}
              ]
            }
        """.trimIndent()

        val res = parseStoryTurnResponse(raw, isFinalTurn = false)
        assertEquals("よろしくお願いいたします。", res.userTranscript)
        assertEquals(94, res.naturalnessScore)
        assertEquals("Formal", res.politenessRegister)
        assertEquals("Keigo greeting fits a Tokyo interview well.", res.registerTip)
        assertEquals(2, res.suggestedReplies.size)
    }

    @Test
    fun normalizes_unknown_register_clamps_score_and_clears_hints_on_final_turn() {
        val raw = """
            {
              "userTranscript": "",
              "npcLine": "Muchas gracias por llamar.",
              "npcPhonetic": "MOO-chas GRAH-syas por yah-MAR.",
              "npcEnglish": "Thank you very much for calling.",
              "replyFeedback": "Clear closing.",
              "naturalnessScore": 140,
              "politenessRegister": "semi-casual friendly",
              "registerTip": "Use usted with billing clients.",
              "suggestedReplies": [
                {"targetText": "De nada", "phonetic": "deh NAH-dah", "englishMeaning": "You're welcome"}
              ]
            }
        """.trimIndent()

        val res = parseStoryTurnResponse(raw, isFinalTurn = true)
        assertEquals(100, res.naturalnessScore)
        assertEquals("Casual", res.politenessRegister)
        assertTrue("Final turn should clear suggested replies", res.suggestedReplies.isEmpty())
    }

    @Test
    fun normalizePolitenessRegister_maps_variants_to_canonical_labels() {
        assertEquals("Formal", normalizePolitenessRegister("formal / keigo"))
        assertEquals("Polite", normalizePolitenessRegister("polite"))
        assertEquals("Casual", normalizePolitenessRegister("informal"))
        assertEquals("Too Blunt", normalizePolitenessRegister("too blunt"))
        assertEquals("Polite", normalizePolitenessRegister("unexpected_value"))
    }

    @Test
    fun isInaudibleTranscript_flags_blank_and_inaudible_placeholders() {
        assertTrue(isInaudibleTranscript(""))
        assertTrue(isInaudibleTranscript("   "))
        assertTrue(isInaudibleTranscript("(inaudible)"))
        assertTrue(isInaudibleTranscript("[silence]"))
        assertFalse(isInaudibleTranscript("Bonjour, je voudrais un café."))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejects_response_missing_npcLine_so_model_fallback_can_retry() {
        parseStoryTurnResponse("""{"naturalnessScore": 80}""")
    }
}
```

- [ ] **Step 2: Run `StoryTurnParserTest` to verify it fails**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.data.ai.StoryTurnParserTest"
```
Expected: FAIL (missing `parseStoryTurnResponse`, `normalizePolitenessRegister`, `isInaudibleTranscript`).

- [ ] **Step 3: Implement request/response models, parser, updated `storyModels` schema, `continueStoryTurn`, and `continueStoryTurnFromAudio` in `FirebaseAiRepository.kt`**

In `FirebaseAiRepository.kt`:
- Add `StoryOffScriptTextRequest`, `StoryOffScriptAudioRequest`, and extend `StoryTurnResponse` with default values for `userTranscript = ""`, `politenessRegister = "Polite"`, `registerTip = ""`.
- Implement `normalizePolitenessRegister(raw)` mapping case-insensitively (`"blunt"`/`"rude"` → `"Too Blunt"`, `"formal"`/`"keigo"` → `"Formal"`, `"casual"`/`"informal"` → `"Casual"`, else `"Polite"`).
- Implement `isInaudibleTranscript(transcript)` returning true when blank or matching `^[\(\[]?(inaudible|silence|unclear|none|no speech)[\)\]]?$` (case-insensitive).
- Implement `parseStoryTurnResponse(raw, isFinalTurn)`: require non-blank `npcLine`, parse optional `userTranscript`, `npcPhonetic`, `npcEnglish`, `replyFeedback`, clamped `naturalnessScore` (`0..100`), `normalizePolitenessRegister`, `registerTip`, and if `isFinalTurn` return `emptyList()` for `suggestedReplies`, else parse up to 2 valid `StoryChoiceSeed`s.
- Update `storyModels` schema to include `"userTranscript"`, `"politenessRegister"` (`description = "One of: Formal, Polite, Casual, Too Blunt"`), and `"registerTip"`.
- Implement `continueStoryTurn(request: StoryOffScriptTextRequest)` and `continueStoryTurnFromAudio(request: StoryOffScriptAudioRequest)` (sending `inlineData(request.wavBytes, "audio/wav")` + roleplay prompt instructing Gemini to transcribe what the learner said into `userTranscript` or `"(inaudible)"` if unclear, stay in character for `scenarioTitle`/`scenarioSetting`/`scenarioCategory`, evaluate pragmatic naturalness & register for `language` — explicitly noting `です/ます`/keigo for Japanese, *usted* for Spanish career/hospitality, *vous* for French career/hospitality — and wrap up naturally with empty `suggestedReplies` when `isFinalTurn == true`).

- [ ] **Step 4: Run `StoryTurnParserTest` and `FirebaseAiFallbackTest` to verify they pass**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.data.ai.StoryTurnParserTest" --tests "com.example.data.ai.FirebaseAiFallbackTest"
```
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/data/ai/FirebaseAiRepository.kt app/src/test/java/com/example/data/ai/StoryTurnParserTest.kt
git commit -m "feat(ai): add multimodal Off-Script story turn audio/text contract and register parser"
```

---

### Task 4: Route `story_ai_*` Through Gemini TTS and Expose `stopSpeaking()` in `StudioViewModel`

**Files:**
- Modify: `app/src/main/java/com/example/ui/studio/StudioViewModel.kt:189-196,284-296`
- Create Test: `app/src/test/java/com/example/ui/studio/StoryAudioRoutingTest.kt`

**Interfaces:**
- Consumes: `StoryCatalog.speakerKey` prefix (`"story_node_"`).
- Produces:
  - `internal fun isOfflineOnlyStorySpeakerKey(key: String): Boolean` in `com.example.ui.studio`
  - `fun StudioViewModel.stopSpeaking()`

- [ ] **Step 1: Write failing unit test in `StoryAudioRoutingTest.kt` (pins Review Focus #5)**

```kotlin
package com.example.ui.studio

import com.example.data.content.StoryCatalog
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryAudioRoutingTest {

    @Test
    fun bundled_guided_story_nodes_stay_offline_only() {
        val nodeKey = StoryCatalog.speakerKey("jp_s_001", "n0")
        assertTrue(isOfflineOnlyStorySpeakerKey(nodeKey))
    }

    @Test
    fun ai_generated_offscript_story_lines_are_not_blocked_from_gemini_tts() {
        assertFalse(isOfflineOnlyStorySpeakerKey("story_ai_jp_s_035_2"))
        assertFalse(isOfflineOnlyStorySpeakerKey("voice_norm_1"))
    }
}
```

- [ ] **Step 2: Run `StoryAudioRoutingTest` to verify it fails**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.ui.studio.StoryAudioRoutingTest"
```
Expected: FAIL (`isOfflineOnlyStorySpeakerKey` not defined).

- [ ] **Step 3: Implement `isOfflineOnlyStorySpeakerKey(key)` and `StudioViewModel.stopSpeaking()` in `StudioViewModel.kt`**

- Add `internal fun isOfflineOnlyStorySpeakerKey(key: String): Boolean = key.startsWith("story_node_")`.
- Replace `if (key.startsWith("story_"))` at line 190 of `StudioViewModel.kt` with `if (isOfflineOnlyStorySpeakerKey(key))`.
- Add public `fun stopSpeaking()` on `StudioViewModel` that cancels `ttsJob`, calls `stopAllAudio()`, and sets `_speakingKey.value = null`.

- [ ] **Step 4: Run `StoryAudioRoutingTest` to verify it passes**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.ui.studio.StoryAudioRoutingTest"
```
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/studio/StudioViewModel.kt app/src/test/java/com/example/ui/studio/StoryAudioRoutingTest.kt
git commit -m "fix(audio): allow AI story turns to use Gemini TTS and expose stopSpeaking"
```

---

### Task 5: Build Guided / Off-Script Mode, Voice/Text Composer, Whisper Hints & Politeness Feedback in `StoryGameScreen`

**Files:**
- Create: `app/src/main/java/com/example/ui/games/StoryOffScriptComposer.kt`
- Modify: `app/src/main/java/com/example/ui/games/StoryGameScreen.kt`
- Test: `app/src/test/java/com/example/ui/games/StoryGameScreenTest.kt`

**Interfaces:**
- Consumes: `StoryOffScriptTextRequest`, `StoryOffScriptAudioRequest`, `StoryTurnResponse`, `isInaudibleTranscript` (Task 3); `WavAudioRecorder` (`AudioEngine.kt`).
- Produces:
  - `enum class StoryPlayMode { GUIDED, OFF_SCRIPT }` in `com.example.ui.games`
  - `StoryOffScriptComposer(...)` composable with tags `story_offscript_mic`, `story_offscript_input`, `story_offscript_send`, `story_whisper_hint`, `story_whisper_option_<idx>`, `story_offscript_error`
  - Extended `StoryGameScreen` signature (backward-compatible default params):
    - `onContinueOffScriptText: (suspend (StoryOffScriptTextRequest) -> StoryTurnResponse)? = null`
    - `onContinueOffScriptAudio: (suspend (StoryOffScriptAudioRequest) -> StoryTurnResponse)? = null`
    - `onStopSpeaking: () -> Unit = {}`
    - `storiesOverride: List<StoryDefinition>? = null`

- [ ] **Step 1: Update existing story count expectations and write failing Off-Script tests in `StoryGameScreenTest.kt` (pins Review Focus #2 & #3)**

First update the 3 hardcoded JP count assertions in existing tests (`12` → `13` for JP Beginner in lines 52, 77, 139, 154; `11` → `12` for JP Intermediate in line 185).

Then add 4 new Compose tests to `StoryGameScreenTest.kt`:
1. `offscript_text_3_turn_flow_shows_register_badge_whisper_hints_and_saves_higher_xp`:
   - Starts in Guided (`story_offscript_input` does not exist).
   - Taps `story_mode_offscript` → header shows `AI Roleplay`, `Turn 0/3`, `story_offscript_input` exists.
   - Taps `story_whisper_hint` → reveals `story_whisper_option_0`; tapping it fills `story_offscript_input`.
   - Submits 3 turns via fake `onContinueOffScriptText` (returning `politenessRegister = "Formal"`, `registerTip = "Polite business form."`, `naturalnessScore = 92`) → asserts `"Naturalness 92%"` and `"Formal"` and `"Polite business form."` appear, `Turn 3/3` unlocks `story_complete_button`, clicking saves `GameType.STORY` with `xp = 85` (`55 + 3 * 10`) and summary containing `"Off-Script"`.
2. `offscript_ai_npc_line_uses_story_ai_speaker_key`:
   - Plays 1 Off-Script turn, taps `story_speak_2` (the AI host turn), asserts `onSpeak` receives key starting with `"story_ai_"`.
3. `offscript_inaudible_or_failed_turn_shows_error_without_consuming_turn`:
   - Fake `onContinueOffScriptText` throws `IllegalStateException("Network busy")` on first call → asserts `story_offscript_error` displays error and badge stays `Turn 0/3`; second call succeeds → advances to `Turn 1/3`.
   - Also verifies `validateAudioTurnResponse(StoryTurnResponse(userTranscript = "(inaudible)", ...))` returns the non-null retry error string so audio turns with inaudible transcripts never consume a turn.
4. `switching_back_to_guided_while_offscript_request_in_flight_ignores_stale_reply`:
   - Fake `onContinueOffScriptText` suspends on a `CompletableDeferred`; user taps `story_mode_guided` while in flight, then completes deferred → asserts Guided mode stays at `Turn 0/3` and the stale AI reply text does NOT appear.

- [ ] **Step 2: Run `StoryGameScreenTest` to verify new tests fail**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.ui.games.StoryGameScreenTest"
```
Expected: FAIL (missing `story_mode_offscript` / parameters).

- [ ] **Step 3: Create `StoryOffScriptComposer.kt` with voice mic, waveform, text fallback, and Whisper Hint strip**

In `StoryOffScriptComposer.kt`:
- Render compact inline error banner (`testTag("story_offscript_error")`) when `errorMessage != null`.
- Render collapsible `"Whisper Hint"` pill (`testTag("story_whisper_hint")`, collapsed by default) when `hints.isNotEmpty()`; expanding shows up to 2 tappable hint cards (`testTag("story_whisper_option_$idx")`) showing `targetText`, `phonetic`, and `englishMeaning` — tapping pre-fills `draftText` and collapses hints.
- Render live 16-bar amplitude strip while `isRecording == true`.
- Render compact composer row:
  - Primary mic button (`testTag("story_offscript_mic")`, `minimumInteractiveComponentSize()`) toggling Record / Stop & Send (`StudioIcons.Mic` / `StudioIcons.Stop`).
  - Single-line `OutlinedTextField` (`testTag("story_offscript_input")`, placeholder `"Speak or type your reply…"`) + Send `IconButton` (`testTag("story_offscript_send")`, `Icons.AutoMirrored.Rounded.Send`, enabled when `draftText.isNotBlank() && !isSubmitting && !isRecording`).
  - Disable inputs while `isSubmitting == true` and show a compact `"Host is replying…"` spinner row.

- [ ] **Step 4: Implement Guided/Off-Script state machine and Politeness/Register feedback banner in `StoryGameScreen.kt`**

In `StoryGameScreen.kt`:
- Add `StoryPlayMode` (`GUIDED`, `OFF_SCRIPT`) defaulting to `GUIDED`.
- Add `politenessRegister: String? = null`, `registerTip: String? = null`, `isSpoken: Boolean = false`, `isAiGenerated: Boolean = false` fields to `StoryTurnItem`.
- Add compact 2-chip mode bar below the story switcher (`testTag("story_mode_guided")` and `testTag("story_mode_offscript")`). Switching mode cancels any in-flight `aiTurnJob`, calls `recorder.cancel()`, increments an `offScriptGeneration` counter (or resets via `roundKey` + `playMode`), resets turns back to `openingNode` (`n0`), and seeds initial `offScriptHints` from `openingNode.choices`.
- Wire `WavAudioRecorder` with `DisposableEffect(Unit) { onDispose { recorder.cancel() } }` and runtime `Manifest.permission.RECORD_AUDIO` launcher (mirroring `VoiceQuizGameScreen.kt`). Starting recording calls `onStopSpeaking()` first so host TTS stops cleanly.
- On text send or audio stop:
  - Validate non-empty text or `wavBytes.size > 44` (else show inline error).
  - If callback is `null`, show `"AI roleplay is unavailable right now. Switch to Guided (Offline) to keep practicing."`
  - Capture `val requestEpoch = sessionEpoch` and invoke callback inside tracked `aiTurnJob`; ignore result if `sessionEpoch != requestEpoch` (prevents stale leaks on mode/story switch).
  - Extract `internal fun validateAudioTurnResponse(response: StoryTurnResponse): String?` returning `"Couldn't catch that clearly — speak closer to the mic or type your reply."` when `isInaudibleTranscript(response.userTranscript)` is true, else `null`. On audio turns, if non-null, show that error and return without incrementing `userTurnCount`.
  - Otherwise append learner bubble (`isSpoken = true` + `"Spoken"` badge for audio turns), increment `userTurnCount`, append `response.naturalnessScore`, and append AI host bubble (`isAiGenerated = true`, speaker key `"story_ai_${story.id}_$index"`, `politenessRegister = response.politenessRegister`, `registerTip = response.registerTip`). Update `offScriptHints = response.suggestedReplies`.
- Update the NPC feedback banner to render `"Naturalness ${turn.score}%"`, plus a color-coded `StudioBadge` for `turn.politenessRegister` when present, `turn.feedbackNote`, and `turn.registerTip` if non-blank.
- When `playMode == OFF_SCRIPT && userTurnCount >= 3`, replace `StoryOffScriptComposer` with the `"Complete Story (+XP)"` button computing `xp = 55 + (userTurnCount * 10)` and summary `"${language.displayName} Story Café (Off-Script): ${story.title} ($userTurnCount turns, $avg%)"`.

- [ ] **Step 5: Run `StoryGameScreenTest` to verify all Guided + Off-Script tests pass**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.ui.games.StoryGameScreenTest"
```
Expected: PASS (all existing Guided tests + all 4 new Off-Script tests).

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/example/ui/games/StoryOffScriptComposer.kt app/src/main/java/com/example/ui/games/StoryGameScreen.kt app/src/test/java/com/example/ui/games/StoryGameScreenTest.kt
git commit -m "feat(story-cafe): add Off-Script voice and text AI roleplay with politeness feedback"
```

---

### Task 6: Add Story Picker Category Filter, Wire `AppNavigation`, and Run Full Regression Check

**Files:**
- Modify: `app/src/main/java/com/example/ui/games/StoryGameScreen.kt` (Story Picker dialog filter chips)
- Modify: `app/src/main/java/com/example/ui/navigation/AppNavigation.kt:435-445`
- Test: `app/src/test/java/com/example/ui/games/StoryGameScreenTest.kt`

**Interfaces:**
- Consumes: `StoryFilterGroup` & `StoryDefinition.filterGroup()` (Task 2); `FirebaseAiRepository.continueStoryTurn` / `continueStoryTurnFromAudio` (Task 3); `StudioViewModel.stopSpeaking()` (Task 4); `StoryGameScreen` callbacks (Task 5).
- Produces: Complete end-to-end Pillar 1 integration inside `PolyglotAppRoot`.

- [ ] **Step 1: Add failing Story Picker category filter tests in `StoryGameScreenTest.kt` (pins Review Focus #4)**

Add 2 tests to `StoryGameScreenTest.kt`:
1. `story_picker_category_filter_shows_career_stories_and_selects_correct_story`:
   - Opens `story_picker_button` on Japanese Beginner.
   - Asserts `story_filter_all`, `story_filter_career`, `story_filter_everyday` exist.
   - Clicks `story_filter_career` → asserts `"SSW Job Interview Intro"` is displayed and `"Midnight Ramen Counter"` is not; clicks the filtered item → closes picker and loads `"SSW Job Interview Intro"` (`Story 13/13`).
2. `story_picker_hides_empty_category_filter_chips_gracefully`:
   - Opens `story_picker_button` on Japanese Beginner (which has `Career`, `Hospitality` via `Lodging`, and `Everyday` — OR uses `storiesOverride` with only 1 `Dining` story) → asserts `story_filter_all` and `story_filter_everyday` exist while `story_filter_career` and `story_filter_hospitality` do not exist.

- [ ] **Step 2: Run `StoryGameScreenTest` to verify the new filter tests fail**

Run:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.example.ui.games.StoryGameScreenTest"
```
Expected: FAIL (`story_filter_career` not found).

- [ ] **Step 3: Implement Story Picker category filter chips in `StoryGameScreen.kt` and wire `AppNavigation.kt`**

- In `StoryGameScreen.kt`'s `showStoryPicker` `AlertDialog`:
  - Hold dialog-local `var selectedFilter by remember(showStoryPicker, language, difficulty) { mutableStateOf(StoryFilterGroup.ALL) }`.
  - Compute available groups: `StoryFilterGroup.ALL` plus any non-ALL group with at least 1 matching story in `stories`.
  - Render a horizontal scrollable row of tactile filter chips (`testTag("story_filter_${group.name.lowercase()}")`) showing `${group.label} (${count})`.
  - Keep `(originalIdx, story)` pairs so clicking any filtered item sets `storyIndex = originalIdx` and closes the dialog, while `testTag("story_picker_item_$visibleIdx")` remains intact when `ALL` is selected.
- In `AppNavigation.kt:435-445`:
  - Pass `onContinueOffScriptText = aiRepository::continueStoryTurn`, `onContinueOffScriptAudio = aiRepository::continueStoryTurnFromAudio`, and `onStopSpeaking = studioViewModel::stopSpeaking` into `StoryGameScreen`.

- [ ] **Step 4: Run full unit test suite and assemble debug APK**

Run:
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```
Expected: `BUILD SUCCESSFUL` with zero failing unit tests across the entire repository.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/games/StoryGameScreen.kt app/src/main/java/com/example/ui/navigation/AppNavigation.kt app/src/test/java/com/example/ui/games/StoryGameScreenTest.kt
git commit -m "feat(story-cafe): add category filter in story picker and wire Off-Script navigation"
```
