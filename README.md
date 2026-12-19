# Photo Check: a profile photo analyzer for DatePe

An Android app (Kotlin, Jetpack Compose). You pick a dating-profile photo and it tells you:

1. **Suitability**: use it, usable but could be better, or don't use it.
2. **A rating out of 10**, with one decimal (for example 6.8).
3. **Why**: what works, what holds it back, and any rule that capped the rating.
4. **How to improve it**: concrete fixes, each showing the rating it would lead to.

**Bonus:** pick 2 or 3 photos of the same person and it rates each one and ranks them, most likeable first, with the reason for the order.

It rates the **photo's quality and presentation**, never the person's looks. Faces are *detected* (where a face is), never *recognised* (who it is).

A full example of the report (one photo, and the three-photo bonus) is in [docs/sample-report.md](docs/sample-report.md).

---

## How a check works

1. **Load.** The photo is turned upright and resized (1600 px for measuring, a 1280 px JPEG for the AI).
2. **Measure on the phone.** ML Kit face detection finds each face: its position and size, head angle, and the chance of a smile and of open eyes. The app also measures blown-out and crushed pixels, contrast and sharpness. All of this works offline.
3. **Ask the AI, at the same time.** A vision model (Gemini, through a small server) reports only what the phone can't measure: a busy background, sunglasses, a covered face, filters, signs the photo isn't real or recent, and safety problems. It answers in fixed choices, such as "background: busy". It never gives a score.
4. **Score with our own rules.** Weighted factors, caps and a rating curve turn the measurements and the AI's answers into the rating. Where the phone and the AI disagree, the phone's measurement wins, and every such check is shown in the report under "How we checked the AI".
5. **No AI available?** The app still rates the photo from the phone's checks. The AI-only factors are marked "not checked" and the remaining weights scale up.

---

## Scoring

### The eight factors (points out of 100)

| Factor | Points | Judged by |
|---|---|---|
| Face: clearly visible and big enough | 20 | phone (face size, in frame) and AI (clear, partly hidden or hidden) |
| Lighting | 15 | phone (blown-out and crushed pixels, contrast) blended 50/50 with the AI's good, ok or poor |
| Sharpness | 10 | phone only (focus on the face, resolution) |
| Expression and eye contact | 15 | phone (head turn, eyes open, smile) blended with the AI (warm, neutral or serious; eye contact) |
| Framing | 15 | phone (portrait shape, face position, headroom, tilt) and the AI's shot type |
| Background | 10 | AI only (clean, some clutter or busy) |
| Just you | 10 | the phone's face count checked against the AI's people count; sunglasses or a covered face cost points |
| Authenticity | 5 | AI only (filters, screenshots, text on the photo, old or AI-generated) |

The AI only picks words; the points each word is worth are set in the app. For example, a clean background earns the full 10 points, some clutter 6, a busy one 2.5.

### The rating

The points earned are divided by the points that could be checked, giving a share between 0 and 1. The rating is **10 × share to the power 1.6**, then limited by the caps below, and rounded to one decimal.

The curve matters. With a plain average, each problem is spread thin: a busy, badly lit, landscape photo still scored 7.4. With the curve, a photo has to be good on everything to score high. 95% of the points gives 9.2, 86% gives 7.9, 75% gives 6.3, and 60% gives 4.4.

### Caps

Some problems limit the rating, however good the rest is:

| Problem | At most |
|---|---|
| Two or more people (matches can't tell which one is you) | 5.0 |
| Sunglasses | 6.5 |
| Face covered (mask, hand, phone) | 6.0 |
| Small face (under 3% of the photo) | 6.0 |
| Poor light | 5.5 |
| Screenshot or photo of a screen | 5.0 |
| Very blurry face | 4.5 |
| Face mostly hidden | 4.0 |
| Looks AI-generated (always "Don't use") | 3.0 |
| No face, a safety flag, or the AI's safety filter refused the photo (always "Don't use") | 2.0 |

**Verdict:** 7.0 and up is **Use this photo**, 5.0 to 6.9 is **Usable, but it could do better**, and under 5.0 is **Don't use**. The last two caps always mean Don't use.

### How the phone checks the AI

| Situation | What wins |
|---|---|
| The phone finds more faces than the AI counts people | The AI: face detection also picks up faces on posters and screens, which the AI is told to ignore |
| The phone finds no face, but the AI sees one | The AI fills the gap: the face may be too small or too turned for detection |
| The phone measured a face, but the AI says "no face" | The phone: a face was measured |
| The AI says "looking at the camera" but the head is turned 40° | The phone |
| Lighting and eye contact | Both are compared, and the report says whether they agreed or which side won |

The AI's own free-text strengths and problems are shown only as supporting detail. They never change the score, and any that comment on looks are dropped.

### How to improve it: steps, not separate tips

Step 1 is the fix that raises the rating most. Step 2 is the fix that raises it most on top of step 1, and so on. Each step shows the rating before and after it.

Steps work better than separate tips because caps hide problems. While sunglasses cap a photo at 6.5, a busy background costs nothing on its own, yet it matters as soon as the sunglasses come off. A real example: 6.1 → take off the sunglasses → 6.7 → stand in front of a plain wall → 7.6 → move out of direct sun → 8.2 → shoot or crop to portrait 4:5 → 8.7.

### The three-photo ranking

Highest rating first. Ties go to the photo with more points for face and expression, then to the one with fewer caps. Photos with a "Don't use" problem always come last. Each photo's reason names the factors where it gains or loses the most points against its neighbour, for example "Behind #1 mainly on lighting (−1.1 pts)". Only the photos are compared, never the person.

---

## Fairness

- Nothing reads gender, age, skin tone or attractiveness. There is no face recognition.
- Light is never judged by how bright a face is; that would penalise darker skin. Bad exposure is caught through blown-out and crushed pixels instead.
- Face sharpness is measured relative to the face's own contrast, so darker skin is not read as blurrier.
- Low contrast alone can't sink the lighting score.
- Not smiling costs at most about half a point.
- Group photos and sunglasses are capped because matches can't see who you are, not as a judgement of the person.
- The AI is told the same rules, and judges light by how evenly the face is lit, not by skin.
- The photo is not stored, on the phone or on the server.
- Unit tests cover each of these rules.

---

## The app

- **Home:** tap the picture area to pick a photo (Android's photo picker, so no permissions are needed), or choose "Compare up to 3".
- **Analyzing:** the real steps tick off as they finish (face, light, AI, score), with a Cancel button.
- **Result:** the verdict and rating on the photo, the reasons, the steps to improve it, and every factor with its points and source (phone, AI, or both).
- **Try a step:** tap a step and the rating moves to where that fix would take it; tap again to undo.
- **Photo guides:** face brackets and a framing grid with the best band for the eyes. Press and hold to see the clean photo.
- **Compare:** a ranked list, then swipe between each photo's full report.
- **Share report:** sends the full report as text (the format in [docs/sample-report.md](docs/sample-report.md)).
- **Reduced motion:** with the phone's animations off, the app drops its count-up, scan line and screen transitions.

### Look

- **Font family: [Bricolage Grotesque](https://fonts.google.com/specimen/Bricolage+Grotesque)** (SIL Open Font License), the only typeface in the app. It is one variable font, used in three cuts: a heavy display cut for the big rating number, a firm cut for headings, and an open text cut for everything read in sentences. Numbers use same-width figures so the rating does not jitter while it counts up.
- **Colours:** page #FFF7F9, ink #24142B, a brand gradient from #E0185D to coral #FF6B4A, and green #13784C for good results.

---

## Built with

| Library | What it's for |
|---|---|
| Jetpack Compose and Material 3 | all screens and animation |
| ML Kit face detection (model bundled in the app) | finding faces on the phone, offline; detection only, no recognition |
| Kotlin coroutines | measuring off the main thread, in parallel with the AI call |
| AndroidX ExifInterface | turning camera photos upright on older Android |
| OkHttp | the one call to the analysis server |
| JUnit 4 | unit tests for the image maths and the scoring rules |

## Project layout

| Folder | What's there |
|---|---|
| `model/` | the data shapes the other parts share |
| `analysis/` | loading the photo and measuring it on the phone |
| `network/` | the call to the analysis server |
| `scoring/` | the weights, caps and rules, the steps, the ranking, the text report |
| `ui/` | the screens, the step-by-step check, the theme |
| `app/src/test/` | unit tests |

All weights, thresholds, caps and verdict bands are in one file, `scoring/Weights.kt`. Change a number there and the rating, the steps, the ranking and the shared report all follow.

---

## Running it

1. **Analysis server.** The AI step runs on a small separate server that is not part of this repo. It has one route that takes the JPEG and returns the AI's observations. It stores nothing.
2. **Settings.** In `local.properties` (never committed), set `analyzerBaseUrl` (the server's address), `analyzerKey` (the key the server expects) and `aiTestFallback` (see below).
3. **Phone.** Connect it by USB with USB debugging on. If the server runs on the laptop, forward its port to the phone with `adb reverse`.
4. **Build and install** the release build with Gradle (`assembleRelease`), then install the APK from `app/build/outputs/apk/release/`.
5. **Tests:** run the unit tests with Gradle (`testDebugUnitTest`).

**Test fallback (temporary).** While the AI service is out of credit, `aiTestFallback=true` makes the app use a fixed, middle-of-the-road AI answer whenever the real AI can't be reached. Every report made this way starts its "How we checked the AI" section with "Test sample used instead of the AI", so it can't be mistaken for a real check. It is set to `false` for the demo.
