<div align="center">

# SimpleSmsBark (简转短信)

**An ultra-minimal Android SMS forwarder built for one job: instantly forwarding OTP / verification codes from your Android phone to your iPhone via [Bark](https://github.com/Finb/Bark).**

[简体中文](README.md) | English | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-green.svg)](https://developer.android.com/)
[![Release](https://img.shields.io/github/v/release/Richie789/simple-sms-bark)](https://github.com/Richie789/simple-sms-bark/releases)

</div>

---

## Why SimpleSmsBark?

Many existing SMS forwarders are feature-packed Swiss Army knives with 20+ channels, regex rule engines, remote commands, and multi-level menus. If you carry a secondary Android phone (for a local SIM card) and simply want **verification codes to pop up on your iPhone**, setting them up feels unnecessarily complex.

**SimpleSmsBark** strips away everything you don't need:
- **Single-Screen Polished UI**: Dynamic hero status card, segmented SIM 1 / SIM 2 switcher, clean icon-based permission checklist — configure everything in 30 seconds.
- **Dual-SIM Independent Routing (SIM 1 & SIM 2 → N Bark devices)**: Automatically identifies whether an incoming SMS arrived on SIM 1 or SIM 2 (with dual-layer SIM state fallback + carrier/number detection or custom label), and lets you add/manage **multiple named Bark devices** per SIM with individual test & delete controls. Leave a SIM empty to ignore it.
- **Smart OTP Detection**: Defaults to forwarding **verification codes only** (Chinese & English OTP keywords supported), with a one-tap toggle to forward all SMS.
- **iPhone-First Experience**:
  - Automatically extracts the verification code, sender brand, SIM tag, and **SMS sender phone number** — showing both receiving SIM (`接收卡`) and sender number (`发件号码`) clearly in your iPhone notification.
  - Sends Bark `copy` & `autoCopy=1` fields for effortless one-tap copy, plus `level=timeSensitive` so codes break through Focus modes.
- **Dedicated History Page**: Clean standalone Forwarding Logs screen with All / SIM 1 / SIM 2 filters, keeping the home screen focused and clutter-free.
- **In-App Auto Update**: Automatically checks GitHub Releases for new versions and supports one-tap in-app APK download & install.
- **Forgiving Bark URL Parser**: Paste whatever Bark gives you — the full example URL (`https://api.day.app/YOUR_KEY/Example text`), a standard URL, a self-hosted Bark server URL, or just your raw Device Key. It cleans and validates every line automatically.
- **Reliable Background Delivery**: Automatically concatenates multi-part long SMS, retries up to 3 times on transient network failures, runs a silent foreground keep-alive notification, and resumes after reboot.
- **Privacy & Zero Bloat**: Pure Kotlin, zero third-party networking/analytics SDKs, ~4.4 MB APK. SMS content is sent directly from your Android phone to your Bark endpoints — nothing passes through any third-party server controlled by us.

---

## Screenshots

| Home (SIM 1) | Home (SIM 2) | Forwarding Logs |
| :---: | :---: | :---: |
| <img src="docs/images/android-home-sim1.png" width="220" alt="Home SIM 1" /> | <img src="docs/images/android-home-sim2.png" width="220" alt="Home SIM 2" /> | <img src="docs/images/android-logs-sim1.png" width="220" alt="Forwarding Logs" /> |

---

## Quick Start (3 Steps)

### Step 1: Set up Bark on your iPhone
1. Install **[Bark](https://apps.apple.com/app/bark-customed-notifications/id1403753865)** (free & open-source) from the iOS App Store.
2. Open Bark and **Allow Notifications**.
3. Tap the copy button on the Bark home screen to copy your push URL (e.g., `https://api.day.app/AbCdEf123456/`).

### Step 2: Install SimpleSmsBark on your Android phone
1. Download the latest `SimpleSmsBark-v*.apk` from the [Releases](https://github.com/Richie789/simple-sms-bark/releases) page.
2. Transfer it to your Android phone and install it (allow "Install unknown apps" if prompted).

### Step 3: Configure & Test (30 Seconds)
1. Open **简转短信 (SimpleSmsBark)** on your Android phone.
2. Paste your iPhone's Bark URL into Step 1 and tap **Save & Send Test Code** (`保存并发送测试验证码到 iPhone`).
   - Your iPhone should receive a test push notification within 1–2 seconds.
3. Grant the required **SMS permission**, **Notification permission**, and tap **Ignore Battery Optimization** (`忽略电池优化`).
4. Toggle **Auto-Forward Master Switch** (`自动转发总开关`) **ON**. You're all set!

---

## Supported Bark URL Formats

You don't need to worry about exact URL syntax. All of the following work out of the box:

| Format | Example | Parsed Target |
| :--- | :--- | :--- |
| Bark default copied example | `https://api.day.app/MyKey123/这里改成你自己的推送内容` | `https://api.day.app/MyKey123` |
| Standard Bark URL | `https://api.day.app/MyKey123/` | `https://api.day.app/MyKey123` |
| Self-hosted Bark server | `https://bark.example.com:8080/MyKey123/test` | `https://bark.example.com:8080/MyKey123` |
| Bare Device Key | `MyKey123` | `https://api.day.app/MyKey123` |

---

## Keeping It Alive on Android (OEM Tips)

Android vendors aggressively kill background apps when the screen is locked. To ensure you never miss a verification code:

1. **In-app**: Tap **Ignore Battery Optimization** (`忽略电池优化`) inside SimpleSmsBark.
2. **Xiaomi / HyperOS / MIUI**: `Settings → Apps → SimpleSmsBark → Battery saver → No restrictions`, and enable **Autostart**.
3. **Huawei / Honor (HarmonyOS / MagicOS)**: `Settings → Apps → App launch → SimpleSmsBark → Manage manually` (enable Auto-launch, Secondary launch, and Run in background).
4. **OPPO / OnePlus / Realme (ColorOS)**: `App info → Battery usage → Allow background activity` + `Allow auto-launch`.
5. **vivo / iQOO (OriginOS)**: `App info → Battery → High background power consumption` + `Autostart`.
6. **Lock in Recents**: Optionally lock SimpleSmsBark in the Android recent apps switcher.

---

## iPhone → Bark (iOS Shortcuts Guide)

> Because Apple's iOS sandbox does not allow any third-party app to read incoming SMS in the background, iOS forwarding uses Apple's built-in **Shortcuts Automation**.  
> **Requirement**: **iOS 17 or later** is recommended for fully silent background execution (**Run Immediately**). On iOS 16 and earlier, iOS will ask for confirmation before running.

To save you from building POST/JSON requests by hand, we provide an **Apple-signed, one-tap Shortcut** that prompts for your Bark URL(s) on import:

### Step 1: One-Tap Import & Enter Bark URL(s)
1. On your **sender iPhone**, open the official iCloud link:  
   👉 **[Add `SimpleSmsToBark` Shortcut (iCloud)](https://www.icloud.com/shortcuts/5a0e4b529bf444518f3255622e8ffa40)**  
   *(Offline backup: [SimpleSmsToBark.shortcut](https://github.com/Richie789/simple-sms-bark/releases/latest/download/SimpleSmsToBark.shortcut))*
2. Tap **Set Up Shortcut**.
3. Paste the receiver iPhone's **Bark URL** (e.g., `https://api.day.app/YOUR_KEY`).
   - To forward to **multiple iPhones**, paste multiple Bark URLs **one per line**.
   - Make sure to remove any trailing example text like `/Example content` so only `https://api.day.app/YOUR_KEY` remains.
4. Tap **Add Shortcut**.

### Step 2: Create the "When I Get a Message" Automation (30 Seconds)
1. Open Apple's **Shortcuts** app → tap the **Automation** tab at the bottom → tap **`+`** in the top-right corner → choose **Message**.
2. Configure the trigger:
   - **Sender**: Leave blank (so OTPs from any number will match).
   - **Message Contains**: Enter `code` (or `验证码` for Chinese OTPs).
   - Keep **Automation** ON and turn **Ask Before Running** OFF (or select **Run Immediately**).
3. Add action **Run Shortcut**:
   - Choose **`SimpleSmsToBark`**.
   - Expand the action, tap **Input**, and select **`Message`** (the chat-bubble option at the bottom).
4. Tap back to save — you're all set!

#### Visual Walkthrough

| 1. Paste Bark URL(s) | 2. Select Input → Message | 3. Final Automation Setup |
| :---: | :---: | :---: |
| <img src="docs/images/ios-step1-shortcut.jpg" width="230" alt="Paste Bark URLs" /> | <img src="docs/images/ios-step2-select-input.jpg" width="230" alt="Select Message as input" /> | <img src="docs/images/ios-step3-automation-done.jpg" width="230" alt="Final automation config" /> |

> **Tip (Multiple Keywords)**: Want to match both English (`code`) and Chinese (`验证码`) OTPs? Repeat Step 2 to create a second automation with the other keyword, pointing to the same `SimpleSmsToBark` shortcut.  
> **Known iOS Limitation**: Apple's Shortcuts Message trigger does not expose which SIM slot (SIM 1 vs. SIM 2) received the SMS, unlike the Android app.

### Step 3: First-Run Permission & Managing Bark URLs Later
- **First-run prompt**: The very first time it runs, iOS may ask *"Allow SimpleSmsToBark to send data to api.day.app?"* — tap **Always Allow** so all future OTPs forward silently.
- **Edit / Add / Remove Bark devices later**: Open **Shortcuts** → tap **`•••`** on `SimpleSmsToBark` → edit the **Text** box at the top (one Bark URL per line).

---

## FAQ

**Q: Why didn't a normal promotional SMS get forwarded?**  
A: By default, **Only forward verification codes** (`仅转发验证码短信`) is enabled to keep your iPhone quiet. Turn that switch off if you want every SMS forwarded.

**Q: Does this work with a self-hosted Bark server?**  
A: Yes! Both `https://` and `http://` (with custom ports) are supported.

**Q: Is my SMS data safe?**  
A: All code is open-source and auditable. The app contains no telemetry, ads, or intermediate servers. For maximum privacy, you can self-host [bark-server](https://github.com/Finb/bark-server) and point SimpleSmsBark directly to your own server.

---

## Build from Source

Requirements: **JDK 17** and **Android SDK (API 34)**.

```bash
git clone https://github.com/Richie789/simple-sms-bark.git
cd simple-sms-bark

# Run unit tests
./gradlew testDebugUnitTest

# Build Release APK
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

---

## License

Released under the [MIT License](LICENSE).
