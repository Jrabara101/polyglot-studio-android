# Polyglot Studio — Premium Package Plan

> Draft 2026-11-29. Mirrors the Claude Doc: https://claude.ai/artifact/YEz4pKRiCrsqY57ETBQWDA

## Principle

Premium charges for the features that cost money to run: AI calls. Every Gemini Live Tutor
minute, every vision grade in Ink & Stroke Studio and every pronunciation score in Echo Voice
Arena is a paid API call. Free users get a daily AI allowance, and Premium removes the limit.

The five games stay free. Our problem statement names "app attrition" as the core problem,
and a paywall in week one would make it worse.

## Free vs Premium

| Feature | Free | Premium |
| --- | --- | --- |
| Gemini Live Tutor | 5 min/day | Unlimited + tutor personas |
| AI grading (handwriting, speech) | 20 graded attempts/day | Unlimited |
| AI feedback depth | Score only | Score + explanation and fix drills |
| Five skill games | All, unlimited practice | All, unlimited practice |
| Story Café scenarios | Beginner set | Beginner + advanced (interviews, travel, medical) |
| Weak-spot review | — | Daily set from mastery data |
| Streak Freeze / Repair | — | Included |
| Languages | Pick 1 | All 3 |
| Offline lesson packs | — | Included |
| Progress reports | Basic XP and streak | Accuracy trends, shareable report |
| Cosmetics (ink, brushes, themes) | Default set | Full set |

All limits are starting values to tune after launch.

## Premium features by priority

**Tier 1 — the reasons people pay**

1. **Unlimited Gemini Live Tutor.** This is our strongest feature because it solves the "no
   speaking partner" gap. Premium adds personas: a strict teacher, a friendly café owner, a
   business setting.
2. **Detailed AI feedback.** Free users get the score. Premium users get the explanation and a
   fix drill, for example "your 'r' in *perro* needs a trill." Our research says bare scores
   aren't useful feedback, so the full feedback has real value.
3. **Unlimited AI grading** for handwriting and speech.

**Tier 2 — keeps people subscribed**

4. **Streak Freeze / Streak Repair.** It's cheap to build, and people pay to protect a streak.
5. **Weak-spot review.** A daily set built from per-skill mastery data, covering the
   characters, sounds and grammar each learner keeps missing.
6. **Advanced Story Café scenarios:** job interviews, ordering at a ryokan, doctor visits.
7. **Offline packs** of downloadable lessons for commuters.

**Tier 3 — extras**

8. **All three languages at once.**
9. **Progress reports** with a pronunciation accuracy trend and the characters mastered.
   They're easy to share, which also works as marketing.
10. **Cosmetics:** calligraphy ink colors, brush styles, profile themes. People buy these on
    impulse, so they can also sell as one-off purchases.

## Pricing and billing

| Plan | PHP | USD | Note |
| --- | --- | --- | --- |
| Monthly | ₱199 | $4.99 | Entry option |
| Yearly | ₱1,499 | $39.99 | Shown as "save 37%"; expected main revenue |
| Free trial | — | — | 7 days, offered right after the first Live Tutor session |

Prices are approximate starting points and should be checked against competitors and survey
results.

- **Billing:** Google Play Billing (required for digital subscriptions on Android), with
  RevenueCat on top to make trials, entitlements and analytics easier.
- **Entitlement check:** a single `PremiumGate` in front of `FirebaseAiRepository`. It
  enforces the daily AI allowance and the Premium-only features, so the paywall logic lives in
  one place.

## Validation and next steps

Test willingness to pay before building the paywall. Add these to `docs/survey-questions.md`;
the results also strengthen the research write-up.

- Which of these features would you pay for? (multi-select from the Free vs Premium table)
- What's a fair monthly price? (₱99 / ₱199 / ₱299 / I wouldn't pay)
- Would you prefer monthly, yearly, or a one-time purchase?

Next steps:

- [ ] Add the pricing questions to the survey
- [ ] Write the Premium spec and the `PremiumGate` entitlement design
- [ ] Set up Play Billing / RevenueCat products for monthly and yearly
- [ ] Build the paywall screen and trial trigger after the first Live Tutor session
