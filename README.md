# Photo Check: a profile photo analyzer for DatePe

An Android app (Kotlin, Jetpack Compose). You pick a dating-profile photo and it tells you:

1. **Suitability**: use it, usable but could be better, or don't use it.
2. **A rating out of 10**, with one decimal (for example 6.8).
3. **Why**: what works, what holds it back, and any rule that capped the rating.
4. **How to improve it**: concrete fixes, each showing the rating it would lead to.

Bonus: pick 2 or 3 photos of the same person and it rates each one and ranks them.

It rates the **photo's quality and presentation**, never the person's looks. Faces are *detected* (where a face is), never *recognised* (who it is).

---

A full example of the report the app produces (one photo, and the three-photo bonus) is in [`docs/sample-report.md`](docs/sample-report.md).

## How a check works

```
 pick photo ──► load (upright, resized) ──┬──► measure on the phone ─────────┐
                                          │    ML Kit face detection,        │
                                          │    light, clipping, sharpness    │
                                          │                                  ▼
                                          └──► ask the AI (backend, Gemini) ─► Scorer: our weighted rules ─► PhotoReport ─► screens
                                               background, sunglasses,          (the AI never gives the score;
                                               filters, safety                   the phone checks the AI)
```

- **The phone measures what can be measured:** face position and size, head angle (eye contact), smile and eyes-open probabilities, blown-out or crushed pixels, contrast and sharpness.
- **The AI reports only what the phone can't measure:** a busy background, sunglasses, a covered face, filters, signs the photo isn't real, and safety problems. It answers in fixed choices (for example `background: "busy"`), never with a score.
- **Our rules decide the rating.** Where the phone and the AI disagree, the phone's measurement wins, and every such check appears in the report under "How we checked the AI".
- **No AI available?** The app still rates the photo from the phone's checks. The AI-only factors are marked "not checked" and the remaining weights scale up.

---

## Project layout

```
app/src/main/java/com/datepe/photoanalyzer/
├── MainActivity.kt          entry point: edge-to-edge, shows AppRoot
├── model/Model.kt           the shared data shapes (start here)
├── analysis/                on-device measurement
│   ├── DeviceAnalyzer.kt      load the photo, run ML Kit, measure light and focus
│   └── ImageMath.kt           pure pixel maths (unit-tested on the JVM)
├── network/
│   ├── AiClient.kt            calls the backend, parses the AI's observations
│   └── TestFallback.kt        TESTING ONLY: a stand-in AI answer when the AI is unavailable
├── scoring/
│   ├── Weights.kt             every weight and threshold in one file
│   ├── Scorer.kt              measurements + AI → PhotoReport, and the 3-photo ranking
│   └── ReportText.kt          the plain-text report behind the "Share report" button
└── ui/
    ├── AnalyzerViewModel.kt   runs a check step by step, holds the screen state
    ├── UiState.kt             Home / Analyzing / Single / Compare / Failed
    └── …                      the screens (see "Screens" below)
app/src/test/java/…            unit tests (analysis maths, scoring rules)
```

`model/Model.kt` is the contract the parts share:
`Measurements` (from the phone) + `AiResult` (from the AI) → `PhotoReport` / `Comparison` (to the screens).

---

## Libraries: what each one does and where

| Library | What it's for | Where it's used |
|---|---|---|
| **Jetpack Compose** (BOM 2024.10.01) + Material 3 | All screens and animation | `ui/**` |
| **activity-compose** | `setContent`, edge-to-edge, the photo picker (`PickVisualMedia`) | `MainActivity.kt`, home screen |
| **lifecycle-viewmodel** | `AnalyzerViewModel` survives rotation; `viewModelScope` | `ui/AnalyzerViewModel.kt` |
| **kotlinx-coroutines** | Run decoding and pixel maths off the main thread; run the AI call and the phone's measuring in parallel | `analysis/`, `network/`, ViewModel |
| **ML Kit face detection** (`com.google.mlkit:face-detection`, model bundled in the app) | Finds faces on the phone: box, head angles, smile and eyes-open probabilities. Works offline. Detection only, no recognition. | `analysis/DeviceAnalyzer.kt` |
| **androidx.exifinterface** | Reads the camera's rotation tag on Android 8 so photos come out upright | `analysis/DeviceAnalyzer.kt` |
| **OkHttp** | One HTTP call: send the JPEG to the backend | `network/AiClient.kt` |
| **org.json** (built into Android) | Parse the backend's answer; no extra dependency | `network/AiClient.kt` |
| **JUnit 4** | JVM unit tests for the maths and the scoring rules | `app/src/test/**` |

The versions are in `gradle/libs.versions.toml`. They match the other native apps on this machine, so the build reuses libraries already downloaded.

---

## The parts, with code

### 1. Loading the photo: `analysis/DeviceAnalyzer.load()`

The photo is decoded upright (camera photos carry a rotation tag), with its longest side at most 1600 px for measuring and showing. A smaller JPEG (1280 px, quality 85) is made for the upload.

```kotlin
// Android 9+: ImageDecoder applies the rotation itself and decodes straight to the target size.
val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
    // … target size so the longest side is ≤ 1600 px …
    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // pixels must be readable
}
```

On Android 8 the same thing is done with `BitmapFactory` plus `ExifInterface` (see `rotateUpright()`).

### 2. Measuring on the phone: `analysis/DeviceAnalyzer.measure()`

```kotlin
suspend fun measure(photo: LoadedPhoto): Measurements {
    val grey = withContext(Dispatchers.Default) { greyCopy(photo.bitmap) }  // fixed 800 px grey copy
    val faces = detectFaces(photo.bitmap)                                     // ML Kit
    return withContext(Dispatchers.Default) {
        Measurements(
            sharpness = ImageMath.sharpness(grey),
            clippedHighlights = ImageMath.clippedHighlights(grey),
            // …
            faces = faces.map { faceSignals(it, photo.bitmap, grey) }
                .filter { it.box.area >= MIN_FACE_AREA }   // ignore faces under 0.2% of the photo
                .sortedByDescending { it.box.area },        // main face first
        )
    }
}
```

ML Kit is set up once:

```kotlin
FaceDetectorOptions.Builder()
    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
    .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL) // smiling, eyes open
    .setMinFaceSize(0.05f)
    .build()
```

ML Kit returns a Play-services `Task`. A small `Task.await()` helper at the bottom of the file turns it into a coroutine call.

**Sharpness** is the variance of the Laplacian: how much each pixel differs from its four neighbours. Sharp edges give big differences; blur flattens them. It's always measured on a copy exactly 800 px long, so photos are comparable:

```kotlin
// ImageMath.sharpness
val laplacian = luma[i - w] + luma[i + w] + luma[i - 1] + luma[i + 1] - 4 * luma[i]
// … variance of all those values …
```

Measured on a synthetic checkerboard: sharp 4661, slight blur (3 px) 462, 5 px 154, 9 px 39, heavy blur 7, a flat image 0.

**Fairness in the measuring:**
- There is no "how bright is the face" number anywhere: `meanLuma` only takes the whole photo. Measuring face brightness would penalise darker skin.
- Bad exposure is caught through **clipping** instead: blown-out pixels (luma ≥ 250) and crushed pixels (luma ≤ 5).
- Raw sharpness and contrast also shrink on lower-contrast faces. So the scoring compares face sharpness *relative to the face's own contrast*: the same focus gives the same score whatever the skin tone.

### 3. Asking the AI: `network/AiClient.observe()`

One call: `POST {ANALYZER_BASE_URL}/v1/photo/analyze` with the JPEG as the body and the app's key in a header.

```kotlin
val request = Request.Builder()
    .url("$baseUrl/v1/photo/analyze")
    .header("X-Analyzer-Key", key)
    .post(jpeg.toRequestBody("image/jpeg".toMediaType()))
    .build()
```

It never throws. Every outcome becomes an `AiResult`:

| Backend answer | `AiResult` | What the app does |
|---|---|---|
| 200 `{ observations, model }` | `Seen` | Uses the observations in the scoring |
| 200 `{ blocked: true }` | `Blocked` | Gemini's safety filter refused the photo → "Don't use this photo" |
| 401 / 429 / 503 / no connection | `Unavailable(reason)` | Scores from the phone's checks only, and says so |

An unknown value in the answer falls back to the most cautious choice (for example, an unknown `background` counts as `some_clutter`).

**The backend side** is one route in a separate Node/Express server, which sends the photo to Gemini with a fixed list of questions and a strict JSON answer format. The fairness rules are in its instructions: never judge attractiveness, age, gender, skin tone or identity; judge light by how evenly the face is lit, not by skin. It stores nothing and logs nothing about the photo.

### 4. Running a check: `ui/AnalyzerViewModel`

```kotlin
private suspend fun check(photo: LoadedPhoto, …): PhotoReport = coroutineScope {
    val aiAnswer = async { ai.observe(photo.uploadJpeg) }   // the AI starts looking right away…
    show(Step.FACE)
    val measurements = analyzer.measure(photo)              // …while the phone measures
    show(Step.AI)
    val seen = aiAnswer.await()
    show(Step.SCORE)
    Scorer.score(measurements, seen)
}
```

The steps shown on the analyzing screen are these real steps. Cancelling (back, or the Cancel button) cancels the coroutine, which also cancels the AI request.

### 5. Scoring: `scoring/`

**Every number is in `scoring/Weights.kt`.** Change one there and the rating, the tips, the ranking and the shared report all follow.

| File | What it does |
|---|---|
| `Weights.kt` | The weights, what each AI answer is worth (`AiScores`), the phone's thresholds (`Thresholds`), the caps (`Caps`), the verdict bands and the rating curve (`Reporting`) |
| `Evidence.kt` | Puts the phone's measurements and the AI's observations side by side; settles how many people are in the photo |
| `Factors.kt` | One function per factor: a score from 0 to 1, a sentence on why, and the fix for what's wrong |
| `Rules.kt` | Caps, blockers and the rating formula |
| `Advice.kt` | The fixes as steps |
| `Explain.kt` | Strengths, weaknesses and the headline |
| `Ranking.kt` | The 3-photo comparison |
| `Scorer.kt` | Runs the steps above in order |
| `ReportText.kt` | The plain-text report |

**The eight factors** (points out of 100):

| Factor | Points | Judged by |
|---|---|---|
| Face: clearly visible and big enough | 20 | phone (face size, in frame) × AI (clear / partly hidden / hidden) |
| Lighting | 15 | phone (blown-out and crushed pixels, contrast) blended 50/50 with the AI's good / ok / poor |
| Sharpness | 10 | phone only (focus on the face, resolution) |
| Expression and eye contact | 15 | phone (head turn, eyes open, smile) blended with the AI (warm / neutral / serious, eye contact) |
| Framing | 15 | phone (portrait shape, face position, headroom, tilt) × AI shot type |
| Background | 10 | AI only (clean / some clutter / busy) |
| Just you | 10 | phone face count checked against the AI's people count; sunglasses or a covered face cost points |
| Authenticity | 5 | AI only (filters, screenshots, text on the photo, old or AI-generated) |

**The AI only picks words; the numbers are ours:**

```kotlin
object AiScores {
    fun background(v: Background): Float = when (v) {
        Background.CLEAN -> 1f
        Background.SOME_CLUTTER -> 0.6f
        Background.BUSY -> 0.25f
    }
    // …
}
```

**The rating:**

```
share  = Σ(weight × score) / Σ(weight of the factors that could be checked)
rating = 10 × share ^ RATING_CURVE          (RATING_CURVE = 1.6)
then limited by caps and blockers, rounded to one decimal
```

Why the curve: a plain average spreads each problem thin. Without it, a busy, badly lit, landscape photo still scored 7.4. With it, a photo has to be good on everything to score high: 95% of the points gives 9.2, 86% gives 7.9, 75% gives 6.3, 60% gives 4.4.

**Caps and blockers.** Some problems limit the rating whatever else is good:

| Problem | At most |
|---|---|
| Two or more people (matches can't tell which is you) | 5.0 |
| Sunglasses | 6.5 |
| Face covered (mask, hand, phone) | 6.0 |
| Small face (under 3% of the photo) | 6.0 |
| Poor light | 5.5 |
| Screenshot or photo of a screen | 5.0 |
| Very blurry face | 4.5 |
| Face mostly hidden | 4.0 |
| Looks AI-generated (blocker: "Don't use") | 3.0 |
| No face, a safety flag, or the AI's safety filter refused it (blocker: "Don't use") | 2.0 |

Verdict: any blocker means **Don't use**. Otherwise 7.0 and up is **Use this photo**, 5.0 to 6.9 is **Usable, but it could do better**, and under 5.0 is **Don't use**.

**How the phone checks the AI** (`Evidence.kt`), each recorded under "How we checked the AI":

| Situation | What wins |
|---|---|
| The phone finds more faces than the AI counts people | The AI: ML Kit also picks up faces on posters and screens, which the AI was told to ignore |
| The phone finds no face, the AI sees one | The AI fills the gap: the face may be too small or turned for detection |
| The phone measured a face, the AI says "no face" | The phone: a face was measured |
| The AI says "looking at the camera" but the head is turned 40° | The phone |
| Lighting and eye contact | Both are compared and the outcome is recorded: agreed, or which side won |

The AI's own free-text strengths and problems are shown as supporting detail. They never change the score, and any that comment on looks are dropped.

**Tips are steps** (`Advice.kt`). Step 1 is the fix that raises the rating most. Step 2 is the fix that raises it most *on top of* step 1, and so on. A fix raises that factor to 0.9 and lifts the caps it causes. Steps, not separate tips, because caps hide problems: while sunglasses cap a photo at 6.5, a busy background costs nothing on its own, yet it matters as soon as the sunglasses come off. A real example from the tests:

```
Usable, but it could do better: 6.1/10
1. Take off the sunglasses: 6.1 → 6.7 (+0.6)
2. Stand in front of a plain wall or open space: 6.7 → 7.6 (+0.9)
3. Move out of direct sun: 7.6 → 8.2 (+0.6)
4. Shoot or crop to portrait 4:5: 8.2 → 8.7 (+0.5)
```

**The 3-photo ranking** (`Ranking.kt`): highest rating first. Ties go to the photo with more points for face and expression, then fewer caps, and blocked photos always come last. Each photo's reason names the factors where it gains or loses the most points against its neighbour, for example "Behind #1 mainly on lighting (−1.1 pts)". Only the photos are compared, never the person.

**Fairness in the scoring:**
- Nothing reads gender, age, skin tone or attractiveness.
- Light is never judged by how bright a face is.
- Face focus is measured relative to the face's own contrast, so darker skin isn't read as blurrier.
- Low contrast alone can't sink the lighting score.
- Not smiling costs at most about half a point.
- Group photos and sunglasses are capped because matches can't see who you are, not as a judgement of the person.
- Tests cover each of these (`ScorerTest.kt`).

### 6. Screens: `ui/`

`AppRoot.kt` reads `viewModel.state` and shows one screen per `UiState`, inside one `SharedTransitionLayout` + `AnimatedContent`, so screens change smoothly and the photo carries across:

```kotlin
when (shown) {
    is UiState.Home      -> HomeScreen(…)          // ui/home
    is UiState.Analyzing -> AnalyzingScreen(…)     // ui/analyzing
    is UiState.Single    -> ResultScreen(…)        // ui/result
    is UiState.Compare   -> CompareScreen(…)       // ui/compare
    is UiState.Failed    -> FailedScreen(shown.message, onTryAgain = viewModel::reset)
}
```

| Folder | What's there |
|---|---|
| `home/` | Tap anywhere on the big picture area to pick a photo (Android's photo picker, no permissions needed), or "Compare up to 3". Two honest notes: it rates the photo, not your looks; the photo isn't stored. |
| `analyzing/` | Corner brackets settle on the photo and a scan line sweeps down it. The real steps tick off as they finish; "Photo 2 of 3" when comparing; a Cancel button. |
| `result/` | The full report: `ReportBody` is reused by the single result and by each photo in a comparison. |
| `compare/` | `RankingScreen` (the ranked list) and `CompareDetail` (swipe between the photos' full reports). |
| `components/` | `PhotoCard`, `PhotoOverlay` (face brackets, framing guide), `CropMapping`, press-scale, reduced-motion check, buttons, headings. |
| `theme/` | Colours, type (Bricolage Grotesque, one variable font), shapes. |
| `preview/FakeData.kt` | Sample reports and `@Preview`s for every screen. |

**The annotated photo** (`result/AnnotatedPhoto.kt`, `components/PhotoOverlay.kt`) shows the photo as a profile card (4:5) with guides you can switch on:
- **Face:** corner brackets on each detected face, with the main one emphasised.
- **Framing:** a rule-of-thirds grid and the band where eyes sit best (25–45% from the top).

The card crops the photo to fill it, so the face boxes, measured as fractions of the photo, have to be mapped through that crop (`components/CropMapping.kt`):

```kotlin
val scale = max(cardW / imgW, cardH / imgH)      // crop to fill
val drawnW = imgW * scale;  val drawnH = imgH * scale
val offsetX = (cardW - drawnW) / 2                // centred: zero or negative
// a face box edge at fraction f lands at:  offsetX + f * drawnW   (same for y)
```

**Interactions:**
- **Try a step:** tap a tip and the big rating animates to where that step takes it. "If you fix this: +0.6" (or "With steps 1–3: +2.1") replaces the verdict, the factor it improves lights up, and face or framing steps switch that guide on. Tap again to undo. `ReportViewState` holds this.
- **Photo gestures:** press and hold to see the photo clean, double tap to toggle all guides, and Face / Framing chips.
- **Factor rows** open on tap: the finding, the points ("14 of 20"), and where the score came from (Phone / AI / Phone + AI).
- **A sticky rating bar** slides in once the photo scrolls away, so a step tried further down still shows its effect.
- **Compare:** swipe between the photos' reports; the photo flies from the ranking into its report and back.
- **Feedback:** buttons, cards and tips press in slightly; a small vibration when a photo is picked and when the result lands; the rating counts up.
- **Reduced motion:** with the phone's animations off, there's no count-up, no scan loop and no screen transitions.

### 7. Look: font and colours: `ui/theme/`

**Font family: [Bricolage Grotesque](https://fonts.google.com/specimen/Bricolage+Grotesque)** (SIL Open Font License), the only typeface in the app. It is one variable font file, `app/src/main/res/font/bricolage_grotesque.ttf`, and `ui/theme/Type.kt` cuts it into three families by setting its weight and optical-size axes:

| Family in code | Axes | Used for |
|---|---|---|
| `DisplayFamily` | weight 700–800, optical size 96 | the big rating numeral |
| `HeadingFamily` | weight 600–700, optical size 28 | screen titles and section headings |
| `TextFamily` | weight 400–700, optical size 14 | everything read in sentences: reasons, tips, buttons |

```kotlin
private fun bricolage(weight: Int, opticalSize: Float) = Font(
    resId = R.font.bricolage_grotesque,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.width(100f),
        FontVariation.Setting("opsz", opticalSize),
    ),
)
val DisplayFamily = FontFamily(bricolage(700, 96f), bricolage(800, 96f))
```

Numbers use tabular figures (`tnum`), so the rating does not jitter while it counts up.

**Colours** (`ui/theme/Color.kt`): page `#FFF7F9`, ink `#24142B`, and the brand gradient from `#E0185D` to coral `#FF6B4A`. Green `#13784C` marks good results.

---

## Running it

**1. The analysis server** (on the laptop). The AI step runs on a small separate server that is not part of this repo. It has one route, `POST /v1/photo/analyze`: the body is the JPEG, the `X-Analyzer-Key` header carries the app's key, and the answer is the AI's observations as JSON (see *The backend side* above). It stores nothing. Run it on port 10000.

**2. Connect the phone** by USB with USB debugging on, then:

```bash
adb reverse tcp:10000 tcp:10000     # the phone's 127.0.0.1:10000 now reaches the laptop
```

**3. App settings** live in `local.properties`, which is never committed:

```properties
analyzerBaseUrl=http://127.0.0.1:10000
analyzerKey=<the key the analysis server expects>
aiTestFallback=true      # TESTING ONLY, see below
```

These become `BuildConfig.ANALYZER_BASE_URL`, `BuildConfig.ANALYZER_KEY` and `BuildConfig.AI_TEST_FALLBACK` (see `app/build.gradle.kts`).

**4. Build and install:**

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

**Tests:**

```bash
./gradlew :app:testDebugUnitTest
```

### Test fallback (temporary)

While the AI service is out of credit, `aiTestFallback=true` makes the app use a fixed, middle-of-the-road AI answer whenever the real AI is unavailable (`network/TestFallback.kt`).
- It copies the face count from the phone's own detection.
- Every report made with it starts its "How we checked the AI" section with **"Test sample used instead of the AI"**, so it can't be mistaken for a real check.

Set it to `false` and rebuild before recording the demo.

---

## Where to change things

| To change… | Edit |
|---|---|
| How much a factor counts (for example lighting 15 → 20 points) | `scoring/Weights.kt` |
| A threshold (what counts as blurry, how small a face is too small) | `scoring/Weights.kt` |
| A cap (for example sunglasses → at most 6.5) | `scoring/Weights.kt` |
| The verdict bands (7.0+ = "Use this photo") | `scoring/Weights.kt` |
| What the AI is asked | the analysis server's prompt (kept with the server, not in this repo) |
| The steps on the analyzing screen | `ui/UiState.kt` (`Step`) |
| Colours and type (Bricolage Grotesque) | `ui/theme/Color.kt`, `ui/theme/Type.kt` |
