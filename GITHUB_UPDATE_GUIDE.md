# ROOTX WA AI — GitHub Remote Update Guide

Yeh repo **`RootXMod-eng/RootX-Wa-AI`** app ke andar pehle se pre-saved hai.

## Kaise Kaam Karta Hai (Push → Update In App)

### 1. Instant Live AI Update (Bina APK download kiye!)
1. GitHub par `rootx_update.json` file edit karein.
2. `configVersion` ko **1 number badha dein** (e.g. `1` → `2`).
3. `promptRules`, `announcement`, `extraIgnoredKeywords`, `recommendedModel`, ya `autoRules` update karke commit kar dein.
4. App kholte hi (ya **Brain → GitHub Remote Update → Check & Save** dabate hi) naya OTA banner dikhega — **Apply OTA Now** dabate hi live update lag jayega!

### 2. Full App Code / UI Update (Automatic GitHub Release)
1. Jab bhi aap naya code **`main`** branch par push karoge, GitHub Actions (`.github/workflows/release.yml`) **apne-aap** naya APK build karke **Releases** me publish kar dega (`v1.0.1`, `v1.0.2`, ...).
2. Purane installed app ko jaise hi open/resume karoge, app GitHub Releases API check karke **"New GitHub Release · v..."** banner dikhayega.
3. Banner par tap karke **Open Release Page** se seedha naya APK download aur install kar sakte ho (same `debug.keystore` hone par data/chats/API key safe rahenge).

## Note on Signing Key
- Repo me `debug.keystore.base64` rakhne (ya **Settings → Secrets → Actions → `DEBUG_KEYSTORE_BASE64`** add karne) se GitHub Actions wala APK existing app ke upar bina uninstall kiye cleanly update ho jata hai.
- Locked Identity (`ROOTX WA AI` / `RootXMod team` / `PRANAV PATEL`) remote updates se kabhi nahi badlegi.
