<div align="center">

# SimpleSmsBark (簡転SMS)

**Android端末に届いた認証コード（OTP）を、[Bark](https://github.com/Finb/Bark) 経由で iPhone に即座にプッシュ通知する超シンプルな Android アプリ。**

[简体中文](README.md) | [English](README.en.md) | [繁體中文](README.zh-TW.md) | 日本語

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-green.svg)](https://developer.android.com/)
[![Release](https://img.shields.io/github/v/release/Richie789/simple-sms-bark)](https://github.com/Richie789/simple-sms-bark/releases)

</div>

---

## 特徴

既存の多機能な SMS 転送アプリは設定画面やルールが複雑になりがちです。**SimpleSmsBark** は「サブの Android 端末に届いた認証コードを、メインの iPhone ですぐ確認する」という 1 点だけに絞り込みました。

- **1 画面で完結する洗練された UI**：グラデーション状態カード、SIM 1 / SIM 2 セグメント切替、アイコン付き権限チェックリストで 30 秒セットアップ。
- **デュアル SIM 独立管理（SIM 1 / SIM 2 → 複数の Bark 端末）**：SIM 1 / SIM 2 の挿入状態とキャリアを自動検出し、SIM ごとに複数の Bark 端末をリスト形式で追加・テスト・削除可能。通知本文には**受信 SIM** と **SMS 送信元番号**の両方を明記します。
- **独立した転送履歴画面**：履歴を別画面に分離し、「すべて / SIM 1 / SIM 2」で絞り込み可能。
- **認証コード自動判定**：デフォルトでは**認証コード（OTP）を含む SMS のみ転送**します（中国語・英語の主要キーワード対応）。ワンタップで「すべての SMS を転送」にも切り替え可能。
- **iPhone に最適化された通知体験**：
  - 認証コード・送信元ブランド・SIM タグを自動抽出し、iPhone のロック画面タイトルに分かりやすく表示。
  - Bark の `copy` / `autoCopy=1` により簡単にコピー可能、`level=timeSensitive`（即時通知）で集中モード中でも見逃しを防止。
- **アプリ内アップデート機能**：GitHub Releases から最新バージョンを自動確認し、アプリ内からワンタップで APK をダウンロード・更新可能。
- **柔軟な Bark URL 解析**：Bark アプリからそのままコピーしたサンプル付き URL、標準 URL、セルフホスト Bark サーバー URL、Device Key 単体のいずれを貼り付けても自動で整形・重複排除します。
- **高い信頼性**：分割された長文 SMS の自動結合、ネットワーク一時障害時の自動リトライ（最大 3 回）、サイレントなフォアグラウンド通知によるバックグラウンド維持、再起動後の自動復帰に対応。
- **軽量・プライバシー重視**：純 Kotlin 製、余計な解析 SDK なし（APK 約 4.4 MB）。SMS 内容は Android からあなたの Bark エンドポイントへ直接送信されます。

---

## スクリーンショット

| ホーム（SIM 1） | ホーム（SIM 2） | 転送履歴 |
| :---: | :---: | :---: |
| <img src="docs/images/android-home-sim1.png" width="220" /> | <img src="docs/images/android-home-sim2.png" width="220" /> | <img src="docs/images/android-logs-sim1.png" width="220" /> |

---

## 3 ステップ導入ガイド

### ステップ 1：iPhone に Bark をインストール
1. App Store から無料の **[Bark](https://apps.apple.com/app/bark-customed-notifications/id1403753865)** をインストールします。
2. アプリを開いて**通知を許可**します。
3. ホーム画面のコピーボタンから、自分のプッシュ URL（例：`https://api.day.app/YOUR_KEY/`）をコピーします。

### ステップ 2：Android に APK をインストール
1. [Releases ページ](https://github.com/Richie789/simple-sms-bark/releases) から最新の `SimpleSmsBark-v*.apk` をダウンロードします。
2. Android 端末に転送してインストールします（「提供元不明のアプリ」の許可が必要な場合があります）。

### ステップ 3：設定してテスト送信（30 秒）
1. Android で **SimpleSmsBark** を開きます。
2. コピーした Bark URL を貼り付け、**テスト送信ボタン**を押して iPhone に通知が届くことを確認します。
3. **SMS 権限**・**通知権限**を許可し、**バッテリー最適化の除外**を設定します。
4. 画面上部の**自動転送スイッチ**をオンにすれば完了です！

---

## 対応している Bark URL 形式

| コピー元の形式 | 入力例 | 自動解析結果 |
| :--- | :--- | :--- |
| Bark のサンプル付き URL | `https://api.day.app/MyKey123/サンプル本文` | `https://api.day.app/MyKey123` |
| 標準 URL | `https://api.day.app/MyKey123/` | `https://api.day.app/MyKey123` |
| セルフホスト Bark サーバー | `https://bark.example.com:8080/MyKey123/test` | `https://bark.example.com:8080/MyKey123` |
| Device Key のみ | `MyKey123` | `https://api.day.app/MyKey123` |

---

## バックグラウンド動作を安定させるコツ

一部の Android メーカー（Xiaomi / Huawei / OPPO / vivo など）では画面消灯中にバックグラウンドアプリが強制終了されることがあります。
- アプリ内の「バッテリー最適化の除外」をオンにしてください。
- 端末の「設定 → アプリ管理」から、省電力制限を「制限なし」にし、「自動起動」を許可するとさらに安定します。

---

## iPhone → Bark 転送（iOS ショートカット詳細ガイド）

> iOS ではサードパーティ製アプリがバックグラウンドで SMS を読み取れないため、Apple 公式の **「ショートカット（オートメーション）」** を使用します。  
> **推奨環境**：**iOS 17 以降**（「すぐに実行」で完全自動・サイレント転送が可能。iOS 16 以前は確認通知が表示されます）。

### ステップ 1：ワンタップでショートカットを追加
1. **送信側の iPhone** で公式 iCloud リンクを開きます：  
   👉 **[`SimpleSmsToBark` ショートカットを追加（iCloud）](https://www.icloud.com/shortcuts/5a0e4b529bf444518f3255622e8ffa40)**  
   *（オフラインバックアップ：[SimpleSmsToBark.shortcut](https://github.com/Richie789/simple-sms-bark/releases/latest/download/SimpleSmsToBark.shortcut)）*
2. **「ショートカットを設定」** をタップします。
3. 受信側 iPhone の **Bark URL**（例：`https://api.day.app/YOUR_KEY`）を貼り付けます。
   - 複数の iPhone へ同時送信したい場合は、**1 行に 1 つずつ**改行して貼り付けてください。
   - 末尾にサンプル本文が付いている場合は削除し、`https://api.day.app/YOUR_KEY` の形にしてください。
4. **「ショートカットを追加」** をタップして完了です。

### ステップ 2：「メッセージ受信時」のオートメーションを設定（30 秒）
1. **「ショートカット」** アプリ → 下部の **「オートメーション」** → 右上の **`+`** → **「メッセージ」** を選択します。
2. トリガーを設定します：
   - **送信者**：空欄のまま（すべての送信者に対応）。
   - **メッセージの内容**：`認証コード` や `code` などを入力。
   - **「オートメーション」** をオン、**「実行の前に尋ねる」** をオフ（または **「すぐに実行」**）にします。
3. アクション **「ショートカットを実行」** を追加して **`SimpleSmsToBark`** を選び、「入力」で一番下の **`メッセージ`**（吹き出しアイコン）を選択して保存すれば完了です！

| 1. Bark URL を入力 | 2. 入力に「メッセージ」を選択 | 3. 最終設定画面 |
| :---: | :---: | :---: |
| <img src="docs/images/ios-step1-shortcut.jpg" width="230" /> | <img src="docs/images/ios-step2-select-input.jpg" width="230" /> | <img src="docs/images/ios-step3-automation-done.jpg" width="230" /> |

> **iOS の制限事項**：Apple のショートカットでは受信した SIM スロット（SIM 1 / SIM 2）を取得できないため、Android アプリのようなデュアル SIM 識別は非対応です。

### ステップ 3：初回許可と Bark URL の変更方法
- **初回実行時**：`api.day.app` へのデータ送信許可を求められたら **「常に許可」** を選択してください。以降は完全に自動実行されます。
- **後から送信先を追加・変更する**：ショートカットアプリの `SimpleSmsToBark` の **`•••`** をタップし、先頭の「テキスト」欄の Bark URL を編集してください（1 行 1 URL）。

---

## ソースからビルドする

必要環境：**JDK 17** および **Android SDK (API 34)**

```bash
git clone https://github.com/Richie789/simple-sms-bark.git
cd simple-sms-bark

# ユニットテストを実行
./gradlew testDebugUnitTest

# Release APK をビルド
./gradlew assembleRelease
```

---

## ライセンス

[MIT License](LICENSE) の下で公開されています。
