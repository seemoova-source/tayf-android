# طيف (Tayf) — Android build notes

- Package `com.seemoova.tayf`, versionName 1.0.0, versionCode 1, minSdk 24, targetSdk 34.
- Source: `/workspace/tayf/src/com/seemoova/tayf`, manifest, res, assets/persona.txt.
- Build: `bash /workspace/tayf/build.sh` (needs the toolchain in /tmp/tc: JDK 17, build-tools 34, platform-34 android.jar — download again if /tmp was wiped).
- Signing key: `/workspace/tayf/tayf-release.jks`, alias `tayf`. Store password is in the Instinct vault entry «طيف — Android keystore (tayf-release.jks)». Keep the same key for every future update or Android will refuse to install over the old version.
- Pure-logic tests (Arabic parsing, JSON, Gemini payloads): `javac -encoding UTF-8 -d /tmp/t src/com/seemoova/tayf/{Json,Arabic,GeminiCore}.java test/TestMain.java && java -cp /tmp/t com.seemoova.tayf.TestMain` — 57 checks.
- Gemini: text `gemini-3.8-flash`, voice `gemini-3.8-flash-tts` voice name `Charon`, endpoint `POST /v1beta/interactions` (route 1), legacy `generateContent` routes 2–3 as fallback, then device TTS.
