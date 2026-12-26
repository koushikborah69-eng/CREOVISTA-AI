# AI Social Creator

**AI Social Creator** (`com.koushik.aisocialcreator`) is a free-only, offline-first native Android studio built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **Media3 (ExoPlayer + Transformer)**, **WorkManager**, and **built-in Android Text-to-Speech**.

It requires **zero paid API keys**, **zero Firebase**, and **zero paid cloud hosting**.

---

## Key Features & Honest Capability Labeling

1. **AI Social Dashboard** — Dark-purple & neon OLED interface covering all 15 studio sections.
2. **One-Click Video Create** — Select local photos/videos with Android Photo Picker, pick aspect ratio (`9:16`, `16:9`, `1:1`), templates, Hindi/Assamese/English caption overlays, auto-generated subtitle cues, built-in TTS voiceover WAV, background music, export progress, cancel, ExoPlayer preview, and MP4 export to `Movies/AI Social Creator`.
3. **Video Editor** — Trim start/end, split clips, merge/reorder timeline, speed (`0.5x–2.0x`), mute/volume toggle, record real voiceover (`MediaRecorder` with runtime `RECORD_AUDIO`), attach TTS voiceover, background music, burned-in text overlays, and Media3 MP4 export with honest error reporting.
4. **Photo Creator & Thumbnail Creator** — Gallery Photo Picker or built-in neon gaming/vlog backdrops, headline/caption overlays, social sizes (`1:1`, `4:5`, `9:16`, `16:9`), watermark toggle, live preview, and PNG export to `Pictures/AI Social Creator`.
5. **Content Generator (Offline Templates / Rule-Based)** — Hindi, Assamese, and English captions, scripts, hashtags, titles, descriptions, short-form ideas, and photo post text. **Clearly labeled as "Offline Template (Rule-Based)" — never falsely labeled as generative LLM AI.**
6. **Voice Studio (Android TTS)** — Free built-in TTS engine checking actual device voice-pack availability for English (`en-IN`), Hindi (`hi-IN`), and Assamese (`as-IN`), with pitch/rate controls and WAV file export.
7. **Auto Pilot (WorkManager)** — Default **3 items/day** across Hindi, Assamese, and English. Strictly prepares drafts locally, saves them to Room, queues them in **Approval Center**, and waits for **explicit user approval**. Never auto-publishes.
8. **Approval Center** — Preview media, caption, hashtags, platform, date, and status. Actions: **Approve**, **Reject**, **Edit** (resets to Pending), **Share/Publish after approval**, plus local history log.
9. **Facebook Studio (Personal Professional Mode)** — Uses **only** official Android `ACTION_SEND` share intents (`FileProvider` content URIs + clipboard copy). No scraping, no unsupported endpoints, no Accessibility automation. User completes the final Share tap inside Facebook.
10. **YouTube Studio (`smooth ff gaming` / `smooth_ff009`)** — Official Google OAuth 2.0 (PKCE) & YouTube Data API v3. Zero client secrets embedded in the APK. Tokens encrypted via **Android Keystore AES-256-GCM**. Shows real upload progress and confirmed Video ID/URL.
11. **Analytics** — Displays only real local Room activity counts and verified connected YouTube API metrics. Unavailable metrics display **"Unavailable"** — never fabricated or zero-filled.
12. **Settings & Security** — Least-privilege permissions, Keystore vault management, token clearing, and device compatibility notes.

---

## Required GitHub Actions Secrets (PKCS12 Signing)

In your GitHub repository → **Settings → Secrets and variables → Actions**, add:

| Secret Name | Description |
| --- | --- |
| `ANDROID_DEBUG_KEYSTORE_BASE64` | Base64-encoded permanent PKCS12 keystore (`base64 -w 0 my-keystore.p12`) |
| `ANDROID_KEYSTORE_PASSWORD` | Store password for the PKCS12 keystore |
| `ANDROID_KEY_ALIAS` | Key alias inside the keystore |
| `ANDROID_KEY_PASSWORD` | Key password for that alias |

The workflow at `.github/workflows/build-apk.yml`:
- Safely validates all secrets using `if` statements (never printing secret values)
- Decodes & verifies the PKCS12 file with `keytool`
- Never auto-generates or rotates your permanent signing key
- Runs unit tests, lint, builds the APK, verifies non-empty output & `apksigner` signature
- Uploads the APK artifact with 7-day retention and removes temporary keystore files

---

## Google Cloud OAuth Setup for YouTube (`smooth_ff009`)

1. Visit **Google Cloud Console** and create/select a project.
2. Enable **YouTube Data API v3**.
3. Configure **OAuth Consent Screen** (External or Internal) and add your Google account email as a Test User.
4. Create an **OAuth 2.0 Client ID** (type: **Android** or **Installed App**).
   - Package name: `com.koushik.aisocialcreator`
   - SHA-1 fingerprint: From your permanent signing keystore (`keytool -list -v`)
   - Redirect URI: `com.koushik.aisocialcreator://oauth2redirect`
5. Open **AI Social Creator → YouTube Studio**, paste **only the public Client ID**, save, and tap **Connect Google**.
6. Never paste or embed a client secret in source code or APKs.

---

## Known Limitations & Honest Notes

- **Android SDK / Platform**: Built inside an AGP 9.1.1 / Compose BOM 2026.06.01 workspace targeting `compileSdk 37` / `minSdk 26` (Android 8.0+). On standard GitHub Actions runners using platform 35, update `compileSdk`/`targetSdk` or install the matching SDK platform as needed.
- **Assamese / Hindi TTS**: Voice quality and offline availability depend on the speech voice packs installed on the user's phone (e.g., Nothing Phone 3a Pro Settings → Accessibility/Text-to-speech).
- **Facebook Personal Professional Mode**: Meta does not expose a direct third-party publish API for personal profiles; sharing uses the official Android share sheet where the user confirms the final tap.
- **Physical Device & Live OAuth Testing**: Video hardware codecs (`Media3 Transformer`), microphone recording, and real Facebook/YouTube OAuth connections must be verified on a physical Android device (e.g., Nothing Phone 3a Pro).
