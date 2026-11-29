# Polyglot Studio — Problem Statement & Related Literature

> Draft 2026-11-28. Figures marked ⚠ come from abstracts or secondary pages and should be
> checked against the full paper before you cite them.

---

## 1. Problem Statement (polished)

### Background

Most English speakers learning a new language start on their own, using mobile apps. These
apps help people start but rarely help them finish. Independent research on the largest
commercial app reports problems with persistence, motivation, and how well the app works
[1][2]. Learners often abandon the app before they become proficient, a pattern researchers
call "app attrition" [3].

The difficulty is uneven across languages. The U.S. Foreign Service Institute estimates
that an English speaker needs about 600–750 class hours to reach professional working
proficiency in Spanish or French. Japanese takes about 2,200 hours, partly because learners
must master three writing systems [4].

### The problem

Current self-study tools for English-speaking learners of Japanese, Spanish, and French have
four gaps:

1. **Speaking practice is shallow.** Most apps check selected answers and single-word
   pronunciation. Few give useful feedback on open-ended spoken responses [5]. A review of 42
   pronunciation apps found that their feedback was mostly binary or a bare numeric score
   [6].
2. **Speaking anxiety goes unaddressed.** Foreign-language anxiety is a well-documented
   barrier [7]. Learners have few low-pressure places to practise speaking outside a
   classroom, which lowers their willingness to communicate [8].
3. **Writing systems are under-trained.** Apps tend to teach reading over writing. Evidence
   suggests that writing characters by hand helps learners reproduce their form from memory,
   which recognition-only drills do not provide [9][10].
4. **Skills are practised in isolation, with little variety.** Repetitive drill formats wear
   down motivation over time [2][3]. Gamification has a moderate positive effect on language
   outcomes [11], but most apps apply it on top of one exercise type instead of building it
   across separate skills.

### Who is affected

Beginner-to-intermediate English-speaking self-learners of Japanese, Spanish, and French. They
study on mobile devices without regular access to a teacher or a native-speaking partner.

### Consequence

These learners can recognise vocabulary but have trouble producing the language. They cannot
hold a spoken exchange, write a character from memory, or apply grammar in context. Many stop
before they get there.

### Proposed solution (Polyglot Studio)

Polyglot Studio is an Android app that matches each gap to a dedicated, game-based practice
mode, with generative-AI feedback built in:

| Gap | Polyglot Studio response |
|---|---|
| Shallow speaking feedback | **Echo Voice Arena** returns AI pronunciation scores and articulation tips on spoken answers. The **Speech Guide** offers phoneme drills at normal and slow playback speed. |
| Speaking anxiety / no partner | The **Gemini Live Tutor** is a private, judgement-free voice conversation partner. **Story Café** provides role-play in cultural settings. |
| Under-trained writing | **Ink & Stroke Studio** has learners draw characters freehand. AI vision grades the strokes and form. |
| Isolated, repetitive practice | Five games each target a different skill: vocabulary, writing, grammar, pronunciation, and pragmatics. XP, streaks, and per-skill mastery tracking tie them together. |

### One-paragraph version (for abstracts)

> English-speaking self-learners of Japanese, Spanish, and French depend on mobile apps that
> reward recognition more than production. These apps give limited feedback on open-ended
> speech, little training in writing systems, and few low-anxiety chances to converse, and
> many learners quit before reaching functional proficiency. Polyglot Studio addresses these
> gaps with five skill-specific language games and a generative-AI tutor. The AI grades
> handwritten characters and spoken pronunciation and holds real-time voice conversations.
> Cloud-synced XP, streaks, and per-skill mastery tracking support learner persistence.

### Suggested research questions / objectives

- **RQ1.** Does AI feedback on spoken answers improve learners' pronunciation accuracy
  compared with no feedback or score-only feedback?
- **RQ2.** Does practising with an AI conversation partner lower foreign-language speaking
  anxiety (pre/post FLCAS) [7]?
- **RQ3.** Does freehand character practice with AI grading improve form recall of kana
  and kanji?
- **RQ4.** How do learners rate the app's usability and engagement (e.g., SUS, ISO 25010
  quality characteristics)?

---

## 2. Sources

### Learner attrition & limits of existing apps
1. Loewen, S. et al. (2019). *Mobile-assisted language learning: A Duolingo case study.*
   ReCALL 31(3), 293–311. doi:10.1017/S0958344019000065 —
   https://www.cambridge.org/core/journals/recall/article/abs/mobileassisted-language-learning-a-duolingo-case-study/A4D7C8F71782A37D258C19F357DDBCBE
   Findings: learning gains rose with time on the app, but motivation varied and learners
   were frustrated with the materials. Sample: n=9, Turkish only.
2. Sudina, Teimouri & Plonsky (2025). *L2 grit and age as predictors of attrition in
   mobile-assisted language learning.* —
   https://experts.nau.edu/en/publications/l2-grit-and-age-as-predictors-of-attrition-in-mobile-assisted-lan/
   ⚠ Get the full text for the attrition figures.
3. Tuncay (McGill thesis). Coins the term "app attrition." —
   https://escholarship.mcgill.ca/downloads/k643b581s

### Language difficulty for English speakers
4. U.S. Department of State, Foreign Service Institute: *Foreign Language Training*
   (archived). —
   https://webarchive.library.unt.edu/web/20210105072258/https://www.state.gov/foreign-language-training
   ⚠ Sources number Japanese's category differently (III, IV, or V). Cite the hours, not the
   category number.

### Speaking & pronunciation feedback
5. *ELAi* app study (2020). Most language apps give limited feedback on spontaneous speech. —
   https://pmc.ncbi.nlm.nih.gov/articles/PMC7334181
6. Walesiak & Talley (2025). Analysis of 42 pronunciation/speech-coaching apps. —
   https://www.iastatedigitalpress.com/psllt/article/id/18444/
- Li (2024). Meta-analysis of MALL and speaking skill. *Language Learning & Technology.* —
  https://scholarspace.manoa.hawaii.edu/server/api/core/bitstreams/013acf84-1908-45ba-ab38-a2ebcb4309c7/content
- Systematic review: mobile learning for pronunciation (2024). *Education and Information
  Technologies.* — https://link.springer.com/article/10.1007/s10639-024-12453-0

### Speaking anxiety & AI conversation partners
7. Horwitz, Horwitz & Cope (1986). *Foreign Language Classroom Anxiety.* Modern Language
   Journal 70(2). The origin of the FLCAS. (Get this from your library.)
- AI chatbots vs. human facilitation in EFL speaking assessment (2025). —
  https://www.ncbi.nlm.nih.gov/pmc/articles/PMC12832806/
- Frontiers in Psychology (2025). AI and speaking anxiety. —
  https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2025.1745942/full
- AI conversation bots (Mondly), six-week mixed-methods study. *Humanities & Social
  Sciences Communications* (2025). —
  https://ideas.repec.org/a/pal/palcom/v12y2025i1d10.1057_s41599-025-05550-z.html
- El Shazly (2021). *Effects of AI on English speaking anxiety and performance.* Expert
  Systems. —
  https://researchgate.net/profile/Reham-El-Shazly/publication/348624294
8. MacIntyre, Clément, Dörnyei & Noels (1998). *Conceptualizing Willingness to Communicate
   in a L2.* Modern Language Journal. —
   https://sites.psych.ualberta.ca/IClab/wordpress/wp-content/uploads/2016/08/Cl--mentMacIntyreDoernyeiNoels1998.pdf
- Peng (2025). *Willingness to Communicate in a Second Language.* Cambridge Elements. —
  https://www.cambridge.org/core/product/04987B198DC0BC466BFB923BF214185B/core-reader

### Handwriting & script learning
9. Sugaya (2025). Handwriting vs. typing for kanji (preliminary, n=5). Handwriting helped
   form recall more; typing helped reading recall more. —
   https://www.jstage.jst.go.jp/article/jlem/32/1/32_84/_article/-char/en
10. Handwriting vs. typing, N400 ERP evidence (2021). —
    https://www.ncbi.nlm.nih.gov/pmc/articles/PMC8222525/

### Gamification
11. Lee & Baek (2023). Meta-analysis of gamification and English proficiency (g ≈ 0.52).
    *Sustainability* 15(14), 11325. — https://mdpi.com/2071-1050/15/14/11325
- Language games and vocabulary acquisition, meta-analysis (2025). —
  https://library.kab.ac.ug/Record/doaj-art-13f4e236e7f14c51b6c91e7526db8d67/Description

### Generative AI in language learning
- Zou (2025). *GenAI in the language classroom: A systematic review* (49 studies). Covers
  AI's roles as feedback provider and conversation partner, plus its risks (content
  quality, overreliance). —
  https://research.polyu.edu.hk/en/publications/generative-ai-genai-in-the-language-classroom-a-systematic-review/
- Karagoz (2025). Generative AI feedback in L2 writing, a review of 22 studies.
  *The Reading Matrix.* — https://readingmatrix.com/files/34-9gp90gjo.pdf

---

## 3. Notes for using these sources honestly

- Several sources study **English as a foreign language**, not JP/ES/FR. Present them as
  evidence about learning mechanisms, not as direct evidence for your target languages.
- The AI-anxiety studies are small, short, and mostly not randomised. Write "suggests," not
  "proves."
- The kanji handwriting evidence is thin (n=5). Use it to motivate RQ3, not as an
  established result.
- Avoid citing vendor blogs (e.g., Sensor Tower retention numbers) in academic work.
