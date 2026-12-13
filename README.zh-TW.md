<div align="center">

# 簡轉簡訊 (SimpleSmsBark)

**專為「Android 手機收驗證碼 → iPhone 即時彈窗查看」打造的極簡原生 Android 簡訊轉發工具，基於 [Bark](https://github.com/Finb/Bark) 推播。**

[简体中文](README.md) | [English](README.en.md) | 繁體中文 | [日本語](README.ja.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-green.svg)](https://developer.android.com/)
[![Release](https://img.shields.io/github/v/release/Richie789/simple-sms-bark)](https://github.com/Richie789/simple-sms-bark/releases)

</div>

---

## 為什麼需要這個工具？

如果你平時使用 iPhone 作為主力機，另外還有一台 Android 備用機插著副卡，只希望**Android 收到驗證碼時能在 iPhone 上第一時間彈出通知**，市面上許多全能轉發工具往往設定過於繁瑣（數十種通道、正規表示式規則、多層選單）。

**簡轉簡訊**只保留你真正需要的功能，把這件事做到最簡單、最穩定：
- **單頁質感極簡介面**：動態漸層狀態總控卡、卡 1 / 卡 2 分段切換器與圖示權限清單，30 秒完成設定。
- **雙卡獨立管理（卡 1 / 卡 2 各自管理 N 台 Bark 裝置）**：自動辨識卡 1 / 卡 2 插卡狀態與電信商，每張卡以獨立清單新增、備註、單筆測試與刪除多個 Bark 裝置；推播內容同時顯示**接收卡**與**簡訊發件號碼**。
- **獨立轉發紀錄頁面**：紀錄獨立分頁並支援「全部 / 卡 1 / 卡 2」篩選，首頁更清爽。
- **智慧驗證碼辨識**：預設**僅轉發驗證碼簡訊**（支援中英文常見驗證碼關鍵字），也可一鍵切換為「轉發全部簡訊」。
- **iPhone 專屬體驗最佳化**：
  - 自動擷取驗證碼、發送方名稱與卡槽標記，iPhone 鎖定畫面通知標題直接顯示 **`验证码 849201 · 微信 [卡1 · 13800138000]`**；
  - 自動帶入 Bark `copy` / `autoCopy=1` 欄位與 `level=timeSensitive`（時效性通知），開啟專注模式也能即時提醒。
- **App 內檢查更新**：支援自動檢測 GitHub Releases 新版本，並可於應用內一鍵下載安裝新版 APK。
- **Bark 連結自動容錯**：無論你從 Bark 複製了整段範例網址、標準網址、自架伺服器網址或純 Device Key，貼上後都會自動整理辨識與去重。
- **穩定防漏傳**：支援長簡訊自動合併、網路波動自動重試（最多 3 次）、輕量靜默前景通知保活、開機自動啟動與最近 20 筆轉發紀錄。
- **輕量與隱私**：純 Kotlin 開發，無任何多餘第三方統計/廣告 SDK，安裝包僅約 4.4 MB，簡訊內容直連你的 Bark 位址，不經第三方中繼。

---

## 介面預覽

| 首頁（卡 1） | 首頁（卡 2） | 獨立轉發紀錄頁 |
| :---: | :---: | :---: |
| <img src="docs/images/android-home-sim1.png" width="220" /> | <img src="docs/images/android-home-sim2.png" width="220" /> | <img src="docs/images/android-logs-sim1.png" width="220" /> |

---

## 3 步驟快速上手

### 步驟 1：在 iPhone 上安裝 Bark
1. 於 App Store 免費下載 **[Bark](https://apps.apple.com/app/bark-customed-notifications/id1403753865)**。
2. 開啟 Bark 並**允許通知**。
3. 點擊首頁的複製按鈕，取得你的推播網址（例如 `https://api.day.app/你的Key/`）。

### 步驟 2：在 Android 手機安裝 APK
1. 前往 [Releases 頁面](https://github.com/Richie789/simple-sms-bark/releases) 下載最新版本的 `SimpleSmsBark-v*.apk`。
2. 傳到 Android 手機上安裝（若提示未知來源，允許即可）。

### 步驟 3：30 秒完成設定並測試
1. 開啟 **簡轉簡訊**。
2. 貼上 iPhone 的 Bark 推播網址，點擊 **「保存并发送测试验证码到 iPhone」** 確認 iPhone 能收到測試通知。
3. 依序授予 **簡訊權限**、**通知權限**，並點擊 **忽略電池最佳化**。
4. 開啟頂部的 **自動轉發總開關**，狀態變為綠色「運行中」即完成！

---

## 支援貼上的 Bark 網址格式

| 複製形式 | 範例輸入 | 自動辨識結果 |
| :--- | :--- | :--- |
| Bark 首頁預設範例連結 | `https://api.day.app/MyKey123/这里改成你自己的推送内容` | `https://api.day.app/MyKey123` |
| 標準連結 | `https://api.day.app/MyKey123/` | `https://api.day.app/MyKey123` |
| 自架 Bark 伺服器 | `https://bark.example.com:8080/MyKey123/test` | `https://bark.example.com:8080/MyKey123` |
| 僅貼上 Device Key | `MyKey123` | `https://api.day.app/MyKey123` |

---

## Android 背景保活建議

為了避免手機長時間鎖屏後被系統中止背景服務：
1. 在 App 內點擊 **忽略電池最佳化** 並允許。
2. **小米 / 華為 / OPPO / vivo** 等機型，建議在系統「應用程式管理 → 電池/啟動管理」中設為「無限制」並開啟「允許背景自啟動」。

---

## iPhone → Bark 簡訊轉發（iOS 捷徑完整教學）

> 由於 iOS 系統限制第三方 App 背景讀取簡訊，可搭配蘋果內建的 **「捷徑自動化」** 實現自動轉發。  
> **系統建議**：**iOS 17 及以上**支援「立即執行」全自動靜默轉發；iOS 16 以下執行前會跳出確認通知。

### 步驟 1：一鍵匯入捷徑並填入 Bark 網址
1. 在**發件 iPhone** 直接點擊官方 iCloud 連結：  
   👉 **[一鍵加入「簡轉簡訊」捷徑（iCloud）](https://www.icloud.com/shortcuts/5a0e4b529bf444518f3255622e8ffa40)**  
   *（備用離線檔案：[SimpleSmsToBark.shortcut](https://github.com/Richie789/simple-sms-bark/releases/latest/download/SimpleSmsToBark.shortcut)）*
2. 點擊 **「設定捷徑」**，貼上接收端 iPhone 的 Bark 推播網址（例如 `https://api.day.app/你的Key`，支援多行貼上多個網址同時推給多台 iPhone；請移除網址尾端的範例文字）。
3. 點擊 **「加入捷徑」** 完成匯入。

### 步驟 2：建立「收到訊息」自動化觸發器（30 秒）
1. 開啟 iPhone 內建 **「捷徑」** App → 切換到底部 **「自動化」** → 點右上角 **`+`** → 選擇 **「訊息」**。
2. 設定條件：
   - **寄件人**：留空即可（所有號碼寄來的驗證碼都會觸發）。
   - **訊息包含**：填入 `驗證碼`（如需同時覆蓋簡體或英文，可重複此步驟再建一條填 `验证码` 或 `code`）。
   - 開啟 **「自動化」** 並關閉 **「執行前詢問」**（或選 **「立即執行」**）。
3. 加入動作 **「執行捷徑」** 選擇 **`SimpleSmsToBark`**，展開後在「輸入」選擇最底部的 **`訊息`**（氣泡圖示），返回儲存即可！

| 1. 填入 Bark 網址 | 2. 輸入選擇「訊息」 | 3. 自動化最終設定 |
| :---: | :---: | :---: |
| <img src="docs/images/ios-step1-shortcut.jpg" width="230" /> | <img src="docs/images/ios-step2-select-input.jpg" width="230" /> | <img src="docs/images/ios-step3-automation-done.jpg" width="230" /> |

> **已知限制**：iOS 捷徑目前不提供卡槽欄位，因此 iPhone 端無法自動區分卡 1 / 卡 2。

### 步驟 3：首次權限與後續修改
- **首次自動觸發**：若系統詢問是否允許傳送資料至 `api.day.app`，請選擇 **「永遠允許」**。
- **日後增刪 Bark 裝置**：開啟「捷徑」App → 點 `SimpleSmsToBark` 右上角 **`•••`** → 直接編輯第一格「文字」內的 Bark 網址（每行一個）。

---

## 從原始碼編譯

環境需求：**JDK 17** 與 **Android SDK（API 34）**。

```bash
git clone https://github.com/Richie789/simple-sms-bark.git
cd simple-sms-bark
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

---

## 授權條款

採用 [MIT License](LICENSE) 授權。
