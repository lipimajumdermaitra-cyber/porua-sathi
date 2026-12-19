# পড়ুয়া সাথী (Porua Sathi)

A **Bengali-first, backend-free native Android study helper** for **West Bengal Board (WBBSE) Class 9** students. Answers questions, summarizes chapters, generates quizzes, manages SM-2 flashcards, and builds study schedules — grounded strictly in the official WBBSE Class 9 textbooks that the student downloads from `banglashiksha.gov.in`.

> **No backend server • No Firebase • No bundled textbooks • No hardcoded API keys**

---

## Features

- **On-device Textbook Knowledge Base (Phase 1)**
  - Pick any WBBSE Class 9 PDF from device storage via Android Storage Access Framework (SAF).
  - Detects selectable text per page using **PdfBox-Android**; falls back to **Bengali OCR** (**PdfRenderer + Tesseract4Android**) on scanned pages.
  - Cleans & chunks text (~300–500 tokens with overlap) and stores metadata (`subject`, `bookName`, `chapter`, `pageNumber`) in **Room**.
  - Embeds chunks in throttled batches with exponential backoff (`429`/`503`) via Gemini's embedding API (`gemini-embedding-001`, 768 dims).
  - **Resumable WorkManager ingestion** with foreground notification — never re-embeds finished work after a crash or restart.
- **Core Study Features (Phase 2)**
  - **7 WBBSE Subjects**: Bengali, English, Mathematics, Physical Science, Life Science (starter vertical slice), History, Geography.
  - **Doubt Solver**: Grounded Q&A in Bengali or English with step-by-step math/science working and inline citations.
  - **Chapter Summary**: Bullet-point short notes + key terms with citations.
  - **Quiz Generator**: MCQs + short-answer questions with explanations, score tracking, and weak-topic list.
  - **Flashcards (SM-2)**: Spaced repetition review queue (works offline).
  - **Study Planner**: Exam-date schedule generator, progress tracker, and optional daily notification reminders (works offline).
  - **Offline-friendly**: Books, flashcards, planner, and past quizzes work offline; AI features show a friendly "internet needed" banner.
- **Language & Typography**
  - Bengali UI by default, instant English toggle in Settings.
  - Bundled **Noto Sans Bengali** (`Regular`, `Medium`, `Bold`) with generous line heights for crisp conjunct (`যুক্তাক্ষর`) rendering.

---

## How to Get a Free Gemini API Key

1. Open [aistudio.google.com/apikey](https://aistudio.google.com/apikey) in your browser.
2. Sign in with your Google account.
3. Tap **Create API key** and copy it.
4. Paste it into the **Porua Sathi** onboarding screen (or later under **Settings → Gemini API Key**).

Your key is encrypted on-device with **Android Keystore (`EncryptedSharedPreferences`)**, sent only in the `x-goog-api-key` HTTP header directly to Google's Gemini API, and **never logged or hardcoded**.

Default configurable models (editable in **Settings**):
- **Text model:** `gemini-3.5-flash-lite`
- **Embedding model:** `gemini-embedding-001` (`outputDimensionality = 768`)

---

## How to Add Textbooks & Bengali OCR Data

1. Download official WBBSE Class 9 PDFs yourself from [banglashiksha.gov.in](https://banglashiksha.gov.in). (Do **not** commit PDFs to git — `/books` and `*.pdf` are ignored.)
2. Open the **Books (বই)** tab → tap **+** → pick the PDF → enter the book name, subject (e.g., **Life Science / জীবন বিজ্ঞান**), and optional default chapter.
3. **For scanned PDFs (Bengali OCR):**
   - Porua Sathi keeps the APK small by **not** bundling `ben.traineddata`.
   - On first scanned page, it downloads `ben.traineddata` from [`tesseract-ocr/tessdata_fast`](https://github.com/tesseract-ocr/tessdata_fast) automatically — or you can download it manually and import it via **Settings → Bengali OCR Data → Import OCR file**.

---

## How to Get the APK (GitHub Actions — No Local Android Studio Needed)

### Debug APK
1. Go to the **Actions** tab of this GitHub repository.
2. Open the latest **Android CI** workflow run.
3. Under **Artifacts**, download **`porua-sathi-debug-apk`**.
4. Unzip the downloaded file to get `app-debug.apk`.
5. On your Android phone, open the APK and enable **"Install unknown apps"** when prompted.

### Signed Release APK (on `v*` tags)
1. Generate a release keystore on any computer with JDK:
   ```bash
   keytool -genkeypair -v -keystore release.jks \
     -alias poruasathi -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Base64-encode the keystore:
   ```bash
   base64 -w 0 release.jks > release.jks.b64
   ```
3. In GitHub → **Settings → Secrets and variables → Actions**, add:
   - `KEYSTORE_BASE64`: contents of `release.jks.b64`
   - `KEYSTORE_PASSWORD`: your keystore password
   - `KEY_ALIAS`: `poruasathi`
   - `KEY_PASSWORD`: your key password
4. Push a version tag:
   ```bash
   git tag v1.0.0 && git push origin v1.0.0
   ```
   GitHub Actions builds the signed APK and attaches it to a new **GitHub Release**.

---

## Folder Structure

```text
porua-sathi/
├── .github/workflows/
│   ├── android.yml          # Test, lint, assembleDebug & upload artifact
│   └── release.yml          # Signed release APK on v* tags
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── app/src/
│   ├── main/
│   │   ├── res/
│   │   │   ├── font/        # Noto Sans Bengali (Regular, Medium, Bold)
│   │   │   ├── values/      # Default Bengali strings
│   │   │   └── values-en/   # English strings
│   │   └── java/com/poruasathi/app/
│   │       ├── di/          # Hilt DI module
│   │       ├── data/        # local (Room), remote (Gemini REST), prefs, pdf/ocr, repo
│   │       ├── domain/      # TextChunker, VectorMath, Sm2Scheduler, PromptBuilder, RetryPolicy
│   │       ├── worker/      # BookIngestionWorker, StudyReminderWorker
│   │       └── ui/          # theme, components, navigation, onboarding, home, library, doubt, summary, quiz, flashcards, planner, settings
│   ├── test/                # JUnit unit tests
│   └── androidTest/         # Compose UI tests
├── .gitignore
└── README.md
```

---

## Open-Source Libraries & Licenses

| Library | Purpose | License |
| :--- | :--- | :--- |
| [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) (`2.0.27.0`) | On-device PDF selectable text extraction | Apache-2.0 |
| [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) (`4.9.0`) | On-device Bengali OCR engine (Tesseract 5.5 + Leptonica) | Apache-2.0 |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) (`ben.traineddata`) | On-demand Bengali LSTM OCR data | Apache-2.0 |
| Custom Kotlin `FloatArray` Cosine Search (Room BLOB) | On-device vector search (zero native bloat) | MIT / Project |
| Jetpack Compose, Material 3, Room, Hilt, WorkManager, DataStore, Security Crypto | Android UI, DB, DI, background work, secure prefs | Apache-2.0 |
| Retrofit & OkHttp | Direct Gemini REST API networking | Apache-2.0 |
| Kotlinx Serialization & Coroutines | JSON parsing and async flows | Apache-2.0 |
| Noto Sans Bengali | Bundled Bengali UI typography | SIL Open Font License 1.1 |

*Alternatives evaluated during research:* `sqlite-vec` (MIT/Apache-2.0), `ObjectBox` (Apache-2.0), and `jelmerk/hnswlib` (Apache-2.0). For a Class 9 textbook corpus (a few thousand chunks), brute-force `FloatArray` cosine search inside Room keeps the APK smaller with zero extra native libraries.
