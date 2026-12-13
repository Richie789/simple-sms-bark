<div align="center">

# 简转短信 (SimpleSmsBark)

**专为「安卓机收验证码 → iPhone 实时弹窗查看」打造的极简原生 Android 短信转发工具，基于 [Bark](https://github.com/Finb/Bark) 推送。**

简体中文 | [English](README.en.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-green.svg)](https://developer.android.com/)
[![Release](https://img.shields.io/github/v/release/Richie789/simple-sms-bark)](https://github.com/Richie789/simple-sms-bark/releases)

</div>

---

## 为什么做这个工具？

如果你平时用 iPhone 作为主力机，另外有一台安卓备用机插着国内/副卡，只希望**安卓机收到验证码时能在 iPhone 上第一时间弹窗看到**，市面上现有的全能转发工具往往功能过于庞杂（几十种通道、复杂正则规则、远程指令、层层嵌套的菜单），配起来非常劝退。

**简转短信**把所有用不到的功能全部砍掉，只把这一件事做到极致简单、稳定、好看：
- **单页高质感极简界面**：动态渐变 Hero 状态卡、iOS 风格卡 1 / 卡 2 分段切换器、清爽图标权限清单，30 秒完成配置。
- **双卡精准识别 + 卡 1 / 卡 2 各自管理 N 台 Bark 设备**：
  - 双层兜底自动识别卡 1 / 卡 2 插卡状态、运营商与本机号码（同时支持自定义备注）；
  - 每张卡下采用**独立设备列表**管理多个 Bark（支持自定义设备名、单条测试、群发测试与一键删除），未添加设备的卡不会转发。
- **智能验证码识别**：默认**仅转发验证码短信**（支持中英文常见验证码关键词，过滤垃圾推广短信），也可一键关闭过滤改为「转发全部短信」。
- **iPhone 专属体验优化**：
  - 锁屏标题直接显示 **`验证码 849201 · 微信 [卡1 · 13800138000]`**，正文顶部同时展示 **接收卡** 与 **短信发件号码**（如 `1069xxxx`），来源一目了然；
  - 自动携带 Bark `copy` / `autoCopy=1` 字段，支持一键复制验证码；
  - 自动设置 `level=timeSensitive`（时效性通知），开启专注模式也能及时弹出。
- **独立转发记录页**：转发记录独立成页，支持按「全部 / 卡 1 / 卡 2」筛选，主页更纯粹清爽。
- **应用内检查更新**：启动时静默检测 GitHub Releases 新版本，点击右上角版本胶囊可随时检查并一键下载安装新版 APK。
- **Bark 链接强容错解析**：不管你从 Bark App 里复制了什么格式（带示例文字的整段链接、标准链接、自建服务器地址、甚至纯 Device Key），逐行粘贴进去都能自动清洗识别与去重。
- **稳定防漏发**：支持多段长短信自动合并、网络抖动自动重试（最多 3 次）、轻量静默前台通知保活、开机自启，以及带卡槽色标的最近 20 条转发记录。
- **极致轻量与隐私安全**：纯 Kotlin 编写，零多余第三方网络/统计 SDK，安装包仅约 4.4 MB。短信内容仅从你的安卓机直连你的 Bark 推送地址，不经过任何第三方中转服务器。

---

## 界面预览

| 主页（卡 1 配置） | 主页（卡 2 配置） | 独立转发记录页 |
| :---: | :---: | :---: |
| <img src="docs/images/android-home-sim1.png" width="220" alt="主页卡1" /> | <img src="docs/images/android-home-sim2.png" width="220" alt="主页卡2" /> | <img src="docs/images/android-logs-sim1.png" width="220" alt="转发记录" /> |

---

## 3 步快速上手

### 第 1 步：在 iPhone 上准备 Bark
1. 在 iPhone 的 App Store 搜索并免费安装 **[Bark](https://apps.apple.com/app/bark-customed-notifications/id1403753865)**（开源免费推送工具）。
2. 打开 Bark，点击**允许通知**。
3. 在 Bark 首页点击**复制地址**按钮，获得类似 `https://api.day.app/你的Key/` 的推送链接。

### 第 2 步：在安卓手机上安装 APK
1. 前往本仓库的 [Releases 页面](https://github.com/Richie789/simple-sms-bark/releases) 下载最新的 `SimpleSmsBark-v*.apk`。
2. 传输到安卓手机上点击安装（若系统提示「未知来源应用」，允许安装即可）。

### 第 3 步：30 秒完成配置并测试
1. 打开安卓手机上的 **简转短信**。
2. 在「1. 填写 iPhone 的 Bark 推送地址」输入框中粘贴刚才复制的链接，点击 **「保存并发送测试验证码到 iPhone」**。
   - 正常情况下，1～2 秒内你的 iPhone 就会收到一条测试验证码弹窗。
3. 在「2. 过滤与权限检查」中，依次点击授予 **短信权限**、**通知权限**，并点击 **忽略电池优化**。
4. 打开顶部的 **自动转发总开关**，看到状态变为绿色「运行中」即可大功告成！

---

## 支持粘贴的 Bark 地址格式

无需手动删改链接，以下任意格式直接粘贴均可用：

| 常见复制形式 | 示例输入 | 自动识别结果 |
| :--- | :--- | :--- |
| Bark 首页默认示例链接 | `https://api.day.app/MyKey123/这里改成你自己的推送内容` | `https://api.day.app/MyKey123` |
| 标准带斜杠链接 | `https://api.day.app/MyKey123/` | `https://api.day.app/MyKey123` |
| 自建 Bark 服务器（支持端口） | `https://bark.example.com:8080/MyKey123/测试` | `https://bark.example.com:8080/MyKey123` |
| 仅粘贴 Device Key | `MyKey123` | `https://api.day.app/MyKey123` |

---

## 国产安卓机型后台保活建议

为了防止安卓手机长时间锁屏后把转发服务清理掉，建议按机型完成以下一步设置：

1. **应用内设置**：先点击 App 内的 **「忽略电池优化 → 去设置」**，选择允许。
2. **小米 / 红米（HyperOS / MIUI）**：`设置 → 应用设置 → 应用管理 → 简转短信 → 省电策略 → 无限制`，并开启 **自启动**。
3. **华为 / 荣耀（HarmonyOS / MagicOS）**：`设置 → 应用和服务 → 应用启动管理 → 简转短信 → 关闭自动管理`，手动勾选 **允许自启动、允许关联启动、允许后台活动**。
4. **OPPO / 一加 / 真我（ColorOS）**：`应用详情 → 耗电管理 → 允许完全后台行为` + 开启 **允许自启动**。
5. **vivo / iQOO（OriginOS）**：`应用信息 → 电池 → 允许后台高耗电` + 开启 **自启动**。
6. **后台加锁**：在多任务（最近任务）界面下拉或长按本应用卡片，点击「锁定」。

---

## iPhone → Bark 短信转发（iOS 快捷指令保姆级教程）

> 由于苹果 iOS 系统沙盒不允许任何第三方 App 后台读取或监听短信，因此 iOS 端无法做成独立转发 App；但利用苹果自带的 **「快捷指令自动化」** 同样可以实现验证码自动转发！  
> **系统要求**：推荐使用 **iOS 17 及以上**（支持「立即运行」全自动静默转发；iOS 16 及以下收到短信时会弹出一次确认提示）。

为了让不会手动配 POST / JSON 的朋友也能轻松上手，我们提供了**已通过苹果官方签名的一键导入快捷指令**，导入时会自动弹窗引导填 Bark 地址（支持填多个）：

### 第 1 步：一键导入快捷指令并填写 Bark 地址
1. 在**发件 iPhone** 上直接点击官方 iCloud 链接：  
   👉 **[一键添加「简转短信」快捷指令（iCloud）](https://www.icloud.com/shortcuts/5a0e4b529bf444518f3255622e8ffa40)**  
   *（离线备用文件：[SimpleSmsToBark.shortcut](https://github.com/Richie789/simple-sms-bark/releases/latest/download/SimpleSmsToBark.shortcut)）*
2. 点击 **「设置快捷指令」**。
3. 在弹出的引导输入框里，粘贴接收端 iPhone 的 **Bark 推送地址**（例如 `https://api.day.app/你的Key`）：
   - 如需**同时推送给多台 iPhone**，换行粘贴多个 Bark 地址即可（每行一个）。
   - 注意把 Bark 首页复制过来末尾自带的 `/这里改成你自己的推送内容` 删掉，只保留到 Key 为止（如 `https://api.day.app/AbCdEf123`）。
4. 点击 **「添加快捷指令」**，即自动写入手机！

### 第 2 步：绑定「收到短信」自动化触发器（30 秒）
1. 打开 iPhone 自带的 **「快捷指令」** App → 点击底部 **「自动化」** → 点右上角 **`+`** → 下滑选择 **「信息」**。
2. 设置触发条件：
   - **发件人**：保持空白（不要填，这样所有号码发来的验证码都会触发）。
   - **信息包含**：填入 `验证码`。
   - 开启 **「自动化」**，关闭 **「运行前确认」**（或在旧版 iOS 中选择 **「立即运行」**）。
3. 添加动作：搜索并选择 **「运行快捷指令」**：
   - 选定刚刚导入的 **`SimpleSmsToBark`**。
   - 点开右侧展开箭头，在 **「输入」** 中选择最底部的 **`信息`**（带气泡图标）。
4. 点左上角返回保存，大功告成！

#### 图文对照参考（从左到右：填 Bark 地址 → 选输入「信息」→ 最终完成效果）

| 1. 填入 Bark 地址 | 2. 输入选择「信息」 | 3. 自动化最终配置 |
| :---: | :---: | :---: |
| <img src="docs/images/ios-step1-shortcut.jpg" width="230" alt="填写 Bark 地址" /> | <img src="docs/images/ios-step2-select-input.jpg" width="230" alt="选择输入为信息" /> | <img src="docs/images/ios-step3-automation-done.jpg" width="230" alt="自动化最终配置" /> |

> **同时覆盖中英文验证码技巧**：如果你想同时转发英文短信验证码，重复「第 2 步」再建一条自动化，把「信息包含」设为 `code`，同样指向 `SimpleSmsToBark` 即可。  
> **已知系统限制**：由于苹果 iOS 快捷指令不暴露接收卡槽字段，iPhone 端目前无法像安卓端那样自动区分「卡 1 / 卡 2」。

### 第 3 步：首次运行授权与后期管理
- **首次运行弹窗**：第一次收到验证码自动触发时，iOS 可能会弹窗询问「允许 SimpleSmsToBark 向 api.day.app 发送数据吗？」，请务必选择 **「始终允许」**，之后就会彻底静默自动转发。
- **以后修改 / 增删 Bark 设备**：打开「快捷指令」App → 点击 `SimpleSmsToBark` 右上角的 **`•••`** → 直接修改顶部第一个「文本」框里的 Bark 地址即可（每行一个）。

---

## 常见问题（FAQ）

**Q：为什么普通快递或营销短信没有转发？**  
A：默认开启了「**仅转发验证码短信**」开关，减少垃圾短信打扰。如果你希望所有短信都转发到 iPhone，把该开关关闭即可。

**Q：支持自建 Bark 服务器吗？**  
A：完全支持，兼容 `https://` 与 `http://` 以及自定义端口。

**Q：短信内容安全吗？会不会泄露？**  
A：本项目全部源码开源，无任何广告、统计或中转服务器，短信仅从你的安卓手机直接发往你的 Bark 地址。如果你对隐私有更高要求，可以自行部署开源的 [bark-server](https://github.com/Finb/bark-server) 并将地址填入本应用。

---

## 本地自行编译

环境要求：**JDK 17** 与 **Android SDK（API 34）**。

```bash
git clone https://github.com/Richie789/simple-sms-bark.git
cd simple-sms-bark

# 运行单元测试
./gradlew testDebugUnitTest

# 编译 Release APK
./gradlew assembleRelease
# 生成路径：app/build/outputs/apk/release/app-release.apk
```

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
