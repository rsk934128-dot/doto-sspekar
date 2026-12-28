<p align="center">
  <img src="docs/images/hero_banner.jpg" alt="দ্বৈত স্পিকার (Dual Speaker) ব্যানার" width="100%" />
</p>

<p align="center">
  <img src="docs/images/app_icon.png" alt="দ্বৈত স্পিকার অ্যাপ আইকন" width="96" />
</p>

<h1 align="center">দ্বৈত স্পিকার (Dual Speaker)</h1>

<p align="center">
  <strong>ফোন কল রিসিভ হলেই উপরের ইয়ারপিস ও নিচের লাউডস্পিকারের স্মার্ট ও স্বাভাবিক রাউটিং</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-10D4A8?style=for-the-badge&logo=android&logoColor=04211A" alt="Android" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-56C2F6?style=for-the-badge&logo=kotlin&logoColor=062534" alt="Kotlin Compose" />
  <img src="https://img.shields.io/badge/Design-Material%203-F5A623?style=for-the-badge" alt="Material 3" />
  <img src="https://img.shields.io/badge/Language-বাংলা%20%7C%20English-182C36?style=for-the-badge" alt="Bilingual" />
</p>

---

## পরিচিতি

**দ্বৈত স্পিকার (Dual Speaker)** একটি আধুনিক Android ইউটিলিটি অ্যাপ যা ফোন কল রিসিভ হলে আপনার নির্বাচিত মোড অনুযায়ী **উপরের ইয়ারপিস** এবং **নিচের লাউডস্পিকার** স্বয়ংক্রিয়ভাবে পরিচালনা করে। রুট ছাড়াই বাস্তব `AudioManager`, `TelephonyCallback`, `Proximity Sensor`, `Accelerometer`, `AudioDeviceCallback` এবং `AudioTrack` ব্যবহার করে তৈরি।

> **নোট:** অ্যান্ড্রয়েড সিস্টেম সাধারণত সেলুলার কল চলাকালীন একসাথে একটি আউটপুট (ইয়ারপিস বা স্পিকারফোন) ব্যবহার করে। **স্মার্ট অটো (প্রোক্সিমিটি)** মোডে ফোন কানে রাখলে উপরের ইয়ারপিস এবং কান থেকে সরালেই নিচের স্পিকার স্বাভাবিকভাবে চালু হয়ে যায়।

---

## স্মার্ট কল রাউটিং কীভাবে কাজ করে

<p align="center">
  <img src="docs/images/smart_routing.jpg" alt="স্মার্ট অটো ইয়ারপিস ও লাউডস্পিকার রাউটিং ডায়াগ্রাম" width="100%" />
</p>

| মোড | কাজ |
| --- | --- |
| **স্মার্ট অটো (প্রোক্সিমিটি)** | ফোন কানে রাখলে উপরের ইয়ারপিস, সরালেই নিচের স্পিকার — সাথে সুইচিং ডিলে স্লাইডার (`0s – 2s`) |
| **অটো লাউডস্পিকার** | কল রিসিভ করলেই স্বয়ংক্রিয়ভাবে লাউডস্পিকার চালু হয় |
| **স্বাভাবিক ইয়ারপিস** | উপরের ইয়ারপিসে পরিষ্কার ও স্বাভাবিক ভয়েস কল রাউটিং |
| **ম্যানুয়াল মোড** | কল মনিটর ও লগ রাখে, নিজে থেকে স্পিকার পরিবর্তন করে না |

---

## অডিও টেস্ট, ক্লিনার ও ডায়াগনস্টিকস টুল

<p align="center">
  <img src="docs/images/audio_tools.jpg" alt="স্টেরিও টেস্ট, স্পিকার ক্লিনার ও ভয়েস ক্লিয়ারিটি বুস্ট" width="100%" />
</p>

- **সরাসরি স্টেরিও স্পিকার টেস্ট:** উপরের চ্যানেল, নিচের চ্যানেল ও দুই স্পিকার একসাথে (`AudioTrack` PCM টোন — *Warm Chime*, *Voice Band*, *Stereo Sweep*)।
- **বাম / ডান স্টেরিও ব্যালেন্স স্লাইডার:** রিয়েল-টাইমে উপরের ও নিচের স্পিকারের সাউন্ড ব্যালেন্স পরীক্ষা।
- **ভয়েস ক্লিয়ারিটি বুস্ট টেস্ট (`0–12 dB`):** `LoudnessEnhancer` দিয়ে কল ছাড়াই জোরালো ও পরিষ্কার সাউন্ডের পার্থক্য শুনুন।
- **পানি ও ধুলা স্পিকার ক্লিনার (১৫ সেকেন্ড):** `165–220 Hz` মডুলেটেড পালস ও ঐচ্ছিক হালকা ভাইব্রেশন।
- **হার্ডওয়্যার ইনভেন্টরি:** ইয়ারপিস, লাউডস্পিকার, ব্লুটুথ ও তারযুক্ত হেডসেট লাইভ শনাক্তকরণ।

---

## প্রধান ফিচারসমূহ

### কল কন্ট্রোল ও সুরক্ষা
- **কোয়াইট আওয়ার (রাতের সময় অটো ইয়ারপিস):** নির্ধারিত সময়ে কল এলে লাউডস্পিকার বন্ধ রেখে স্বয়ংক্রিয়ভাবে ইয়ারপিস চালু রাখে।
- **আলাদা ভলিউম প্রিসেট:** ইয়ারপিস এবং লাউডস্পিকারের জন্য আলাদা ভলিউম লেভেল।
- **ইয়ারপিস সর্বোচ্চ ভলিউম সুরক্ষা সীমা:** কানের সুরক্ষায় নির্ধারিত সীমার ওপরে ইয়ারপিস ভলিউম যেতে দেয় না (`50% – 100%`)।
- **ফ্লিপ-টু-স্পিকার:** কল চলাকালীন ফোন স্ক্রিন-নিচে (face-down) রাখলে লাউডস্পিকার চালু হয়।
- **হ্যাপটিক ফিডব্যাক:** ইয়ারপিস ও স্পিকার বদলালে হালকা ভাইব্রেশন।
- **স্ক্রিন চালু রাখা:** অ্যাপ খোলা রেখে স্পিকারফোনে কথা বললে স্ক্রিন বন্ধ হয় না।
- **ব্লুটুথ / হেডসেট অগ্রাধিকার ও অটো-রিফ্রেশ:** সংযোগ বদলালেই লাইভ রুট আপডেট।
- **কল শেষে অটো-রিস্টোর:** কল কেটে গেলে আগের স্পিকার ও ভলিউম ফিরিয়ে আনে।

### দ্রুত ব্যবহার ও কাস্টমাইজেশন
- **নোটিফিকেশন কুইক অ্যাকশন:** কল চলাকালীন নোটিফিকেশন থেকেই *ইয়ারপিস*, *স্পিকার* বা *বন্ধ করুন*।
- **Quick Settings টাইল:** ফোনের কুইক সেটিংস প্যানেল থেকে এক ট্যাপে চালু/বন্ধ।
- **হোম স্ক্রিন উইজেট:** হোম স্ক্রিন থেকেই স্ট্যাটাস দেখা ও টগল করা।
- **লঞ্চার শর্টকাট:** অ্যাপ আইকন চেপে ধরলে সরাসরি *স্পিকার টেস্ট* ও *ক্লিনার* খোলা যায়।
- **কল স্পিকার ব্যবহারের পরিসংখ্যান ও লগ:** ইয়ারপিস, স্পিকার ও হেডসেটে কাটানো সময়ের অনুপাত ও সাম্প্রতিক কল লগ (সম্পূর্ণ ডিভাইসে সংরক্ষিত)।
- **তাৎক্ষণিক ভাষা পরিবর্তন (`বাং / EN`):** রিস্টার্ট ছাড়াই বাংলা ও ইংরেজি সুইচ।
- **থিম নির্বাচন:** *System*, *Dark* এবং *Light* থিম সাপোর্ট।

---

## প্রয়োজনীয় অনুমতি (Permissions)

| অনুমতি | কেন প্রয়োজন |
| --- | --- |
| `READ_PHONE_STATE` | কল রিং ও রিসিভ শনাক্ত করতে (রানটাইম অনুমতি) |
| `POST_NOTIFICATIONS` | কল চলাকালীন নোটিফিকেশন ও ইয়ারপিস/স্পিকার শর্টকাট দেখাতে (Android 13+, ঐচ্ছিক) |
| `MODIFY_AUDIO_SETTINGS` | ইয়ারপিস/স্পিকার রাউটিং ও কল ভলিউম নিয়ন্ত্রণ করতে |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | কল মনিটরিং সার্ভিস নির্ভরযোগ্যভাবে চালু রাখতে |
| `VIBRATE` | স্পিকার ক্লিনার পালস ও সুইচিং ফিডব্যাকের জন্য |

---

## প্রজেক্ট স্ট্রাকচার

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Navigation, Theme, Language & Shortcuts
├── audio/
│   ├── AppAudioRuntime.kt           # Shared live call & output state
│   ├── CallAudioController.kt       # AudioManager routing, volume cap & device callback
│   ├── CallAudioMonitorService.kt   # Foreground call monitor, quiet hours & notifications
│   ├── CallStateReceiver.kt         # PHONE_STATE broadcast bridge
│   ├── DualSpeakerTileService.kt    # Quick Settings tile
│   ├── OrientationMonitor.kt        # Flip-to-speaker accelerometer listener
│   ├── ProximityMonitor.kt          # Hardware proximity sensor listener
│   ├── SpeakerCleanerEngine.kt      # 165–220 Hz pulse + vibration cleaner
│   └── StereoSpeakerTester.kt       # PCM stereo tester, balance & LoudnessEnhancer boost
├── data/
│   ├── SpeakerModels.kt             # Models & quiet-hours helpers
│   └── SpeakerPreferencesRepository.kt # DataStore persistence & call stats
├── widget/
│   └── DualSpeakerWidgetProvider.kt # Home screen AppWidgetProvider
└── ui/
    ├── DualSpeakerViewModel.kt      # MVVM state & actions
    ├── LocaleHelper.kt              # Instant Bengali / English locale context
    ├── components/
    │   └── DualSpeakerVisualizer.kt # Animated dual-speaker Canvas visualizer
    ├── screens/
    │   ├── ControlScreen.kt         # Main control studio screen
    │   └── TestDiagnosticsScreen.kt # Tester, cleaner, stats & hardware diagnostics
    └── theme/
        ├── Color.kt                 # Slate-teal & mint acoustic palette
        ├── Theme.kt                 # Material 3 Dark/Light schemes
        └── Type.kt                  # Hind Siliguri + JetBrains Mono typography
```

---

## বিল্ড ও রান

1. Android Studio বা Gradle দিয়ে প্রজেক্টটি খুলুন।
2. `app` মডিউল সিলেক্ট করে রান করুন (`minSdk 24`, `targetSdk 37`)।
3. প্রথমবার খোলার পর **ফোন স্টেট অনুমতি** (এবং চাইলে **নোটিফিকেশন অনুমতি**) দিন।
4. টার্মিনাল থেকে ডিবাগ বিল্ড করতে:

```bash
./gradlew :app:assembleDebug
```

---

## GitHub থেকে অটোমেটিক APK রিলিজ

এই রিপোজিটরিতে **`.github/workflows/release-apk.yml`** কনফিগার করা আছে। GitHub-এ পুশ করার পর দুইভাবেই APK রিলিজ করতে পারবেন:

1. **ট্যাগ পুশ করে (স্বয়ংক্রিয়):**
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
2. **GitHub ওয়েবসাইট থেকে এক ক্লিকে:**
   - GitHub রিপোর **Actions** ট্যাবে যান -> **Release Android APK** নির্বাচন করুন -> **Run workflow** চেপে ট্যাগ (`v1.0.0`) দিয়ে রান করুন।

### Signed Release APK তৈরি করতে চাইলে (ঐচ্ছিক)
GitHub Repository **Settings -> Secrets and variables -> Actions** অংশে নিচের ৩টি Secret যোগ করুন:
- `KEYSTORE_BASE64`: আপনার `.jks` ফাইলের Base64 টেক্সট (`upload` alias সহ)
- `STORE_PASSWORD`: Keystore password
- `KEY_PASSWORD`: Key password

> এই ৩টি Secret না দেওয়া থাকলে ওয়ার্কফ্লো স্বয়ংক্রিয়ভাবে একটি ইনস্টলযোগ্য **Debug APK** এবং `.sha256` চেকসাম ফাইল **GitHub Releases** পেজে প্রকাশ করবে।

---

## প্রযুক্তি (Tech Stack)

- **Kotlin** & **Jetpack Compose** (Material Design 3)
- **Navigation Compose** ও **Adaptive Layout** (`NavigationBar` / `NavigationRail`)
- **DataStore Preferences** (সম্পূর্ণ অফলাইন ও ডিভাইস-লোকাল স্টোরেজ)
- **Custom Bundled Fonts:** `Hind Siliguri` (বাংলা ও ইংরেজি) এবং `JetBrains Mono` (সংখ্যা/টেলিমেট্রি)
- **Android Hardware APIs:** `AudioManager`, `AudioTrack`, `LoudnessEnhancer`, `TelephonyCallback`, `SensorManager`, `AppWidgetProvider`, `TileService`

---

<p align="center">
  <strong>দ্বৈত স্পিকার</strong> — প্রতিটি কলেই পরিষ্কার ও স্মার্ট অডিও অভিজ্ঞতা।
</p>
