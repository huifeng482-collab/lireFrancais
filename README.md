# L'Écrit (`lireFrancais`)

**L'Écrit** 是一款基于 Kotlin、Jetpack Compose 与 Material 3 构建的原生 Android 沉浸式法语阅读器（MVVM 架构），同时提供 **标准纸书风版（Editorial Paper）** 与 **墨水屏高对比度极简版（E-Ink Monochrome）** 两个 Product Flavor。

---

## 核心功能

- **实时法语 RSS 订阅与原网页正文提取**
  - 内置 15 个可用法语 RSS / Atom 订阅源（9 个默认开启：Franceinfo、France 24、RFI、Le Monde、The Conversation FR、20 Minutes、Slate.fr、Numerama、RFI Français Facile；6 个细分频道一键开关），支持添加/管理自定义订阅源。
  - 集成 Jsoup 原网页正文抓取，自动补全仅提供摘要的 RSS 文章。
- **离线 CEFR 难度分级与真实个性化推荐**
  - 本地法语难度估算（基于 Kandel–Moles 可读性公式与长词比例），自动标注 `A2` / `B1` / `B2` / `C1`。
  - 持久化文末阅读回执（`太简单 / 刚好 / 太难`、`感兴趣 / 无感`）与已读记录，动态计算当前舒适难度并实时重排首页推荐列表。
- **长按查词（离线 16 万词库 + 有道法汉兜底）**
  - 精准法语分词与句境提取（剥离 `l'`、`d'`、`qu'` 等省音前缀，保留连字符复合词）。
  - 内置预构建只读 SQLite 离线法汉词典（[french_zh_dict.db](app/src/main/assets/french_zh_dict.db)，160,899 词条，支持变位/复数跳链查原形），内存占用极低；未命中时自动回退至境内直连有道法汉词典接口。
- **DeepSeek API 按需原句译析**
  - 在设置面板中填入自备的 DeepSeek API Key（兼容 OpenAI 格式 Base URL 与模型名）并支持一键测试连接。
  - 阅读查词浮层内可按需点击「DeepSeek 译原句与语法拆解」，获取整句自然译文、语境义与语法点拨。
- **阅读历史、收藏夹与断点自动续读**
  - 历史记录与收藏夹均附带文章正文快照离线存档；退出重启应用后自动定位回上次停止阅读的文章与精确滚动位置。
- **墨水屏专版（`eink` Flavor）**
  - 纯黑/纯白高对比度配色，移除动画、阴影与水波纹；支持左右 25% 热区翻页、音量键/实体翻页键翻页、页码计算以及一键 160ms 全黑全刷消残影。

---

## 目录结构

```text
app/src/
├── main/
│   ├── assets/french_zh_dict.db                 # 160,899 词条只读 SQLite 离线词库
│   └── kotlin/com/lecrit/frenchreader/
│       ├── MainActivity.kt                      # 入口与冷启动恢复上次阅读路由
│       ├── data/                                # 词典仓库、RSS 抓取、DeepSeek 与本地偏好/历史收藏存储
│       ├── model/                               # 文章、查词与阅读画像模型
│       ├── ui/home/                             # 首页列表、RSS 管理、历史收藏书架与设置弹窗
│       ├── ui/reader/                           # 阅读器正文、长按查词浮层与阅读回执
│       ├── ui/theme/                            # Editorial Paper 与 E-Ink 主题色彩/排版
│       └── util/                                # 法语分词、难度分级、推荐引擎、墨水屏分页与存档编解码
├── eink/res/                                    # 墨水屏版独立应用名与资源覆盖
└── test/kotlin/com/lecrit/frenchreader/         # 纯 JVM 单元测试
```

---

## 构建与测试

环境要求：`minSdk = 26`、`compileSdk = 35`、`targetSdk = 35`、JDK 17+。

```bash
# 运行标准版与墨水屏版全部单元测试
./gradlew testStandardDebugUnitTest testEinkDebugUnitTest

# 编译双版本 Debug APK
./gradlew assembleStandardDebug assembleEinkDebug
```

> 注（Windows）：若工作区路径本身包含分号 `;`，`gradlew.bat` 的 JVM classpath 解析会异常，可先用 `subst X: .` 映射临时盘符后再执行构建命令。

---

## 技术栈与开源协议

- **UI / 架构**：Kotlin + Jetpack Compose (BOM 2025.05.00) + Material 3 + Navigation Compose + ViewModel / StateFlow
- **网络 / 解析**：OkHttp 4 + Jsoup + Android 原生只读 SQLite
- **协议**：本项目基于 [MIT License](LICENSE) 开源。
