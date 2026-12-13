# Evolo

Evolo 是一款面向个人使用的 Android 习惯与计划管理应用。它把每日任务、温和提醒、积分奖励和可选的 AI 计划建议放在一起，强调计划由用户决定、逐步调整，未完成时不惩罚。

## 功能

- **今天**：查看每日任务、打卡或取消打卡、记录实际用时与备注；支持使用休息券和查看连续天数、积分及全勤奖励。
- **计划**：创建、编辑、排序任务；支持每日或按星期安排、目标时长、积分和提醒时间。
- **奖励**：设置积分奖励、查看兑换进度并兑换；保留兑换记录。
- **统计与复盘**：查看周、月、年完成率，近 12 周热力图、每日任务明细和任务完成率；可生成每周复盘建议。
- **AI 访谈**：开始新对话时，可以直接描述计划想法，也可以让 AI 通过提问梳理。AI 可建议新计划，也可按要求修改已有任务；只有用户在预览页确认后才写入计划。奖励仅在用户提出相关需求时生成。
- **提醒**：使用精确闹钟发送本地通知；提供通知、精确闹钟和后台运行设置指引。
- **本地备份**：将任务、打卡、积分流水、奖励和复盘数据导出为 JSON，也可以在确认后导入。

## 技术栈

- Kotlin、Jetpack Compose、Material 3
- MVVM、Repository、Navigation Compose、Hilt
- Room、DataStore、Coroutines / Flow
- OkHttp 与 kotlinx.serialization，用于调用 OpenAI 兼容的 Chat Completions API
- `minSdk 26`，`targetSdk 36`，`compileSdk 36.1`

## 开发环境

- Android Studio（支持项目使用的 Android Gradle Plugin 9.0）
- JDK 17 或更新版本
- Android SDK Platform 36.1
- Gradle Wrapper 9.5.1（首次构建需要网络下载 Gradle 和依赖）

在 Windows PowerShell 中构建：

```powershell
./gradlew.bat testDebugUnitTest
./gradlew.bat assembleDebug
./gradlew.bat assembleRelease
```

macOS / Linux：

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

APK 输出目录为 `app/build/outputs/apk/`。项目没有提交 Release 签名密钥；`assembleRelease` 生成的包需要使用 Android Studio 的 **Build > Generate Signed Bundle / APK** 签名后再安装或分发。请将正式签名密钥和密码保存在仓库之外，不要提交到 Git。

## 配置 AI

在应用的 **设置 → AI 配置** 中填写兼容 API 地址、模型和 API Key，然后使用“测试连接”确认配置。服务地址填写 API 根地址，例如 `https://api.deepseek.com`；应用会请求其 `/chat/completions` 接口。

AI 功能是可选的；未配置或网络不可用时，手动计划、打卡、积分、提醒和统计仍可使用。提交给 AI 的对话内容会发送到设置中选定的 AI 服务。API Key 使用 Android Keystore 加密保存在本机，不包含在数据备份中。

## 通知设置

Android 13 及以上需要允许通知；Android 12 及以上可能需要允许精确闹钟。荣耀等系统还可能限制应用后台运行。若提醒没有按时到达，可在应用的 **设置 → 提醒与后台设置** 查看权限状态，并按引导调整系统的电池和自启动设置。

## 项目结构

```text
app/src/main/java/com/evolo/app/
├── data/       # Room、DataStore、AI、备份与 Repository
├── di/         # Hilt 依赖注入
├── domain/     # 日期、积分、统计、AI 校验等业务规则
├── reminder/   # 精确闹钟、通知与开机恢复
└── ui/         # Compose 页面、导航、组件与主题
```

主要单元测试位于 `app/src/test/java/com/evolo/app/`。运行完整单元测试：

```powershell
./gradlew.bat testDebugUnitTest
```

Evolo 以本地存储和侧载安装为主，没有账号系统、云同步或自建应用后端。
