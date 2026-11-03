# UVS Studio · 安卓版

把「一段中文创意」变成结构化 UVS、可直接粘贴的中文/英文提示词、分镜表和平台适配说明。
除了「解析」和「翻译」，其余全部离线。

> 本目录是仓库的 `android/` 子目录；仓库根下的 `app/` 是 **Web 版**（Next.js），两者互不干扰。

- Kotlin + Jetpack Compose（Material 3）+ Room
- 包名 `com.myai.uvs`，minSdk 26 / targetSdk 35 / versionName 1.0.0
- 解析直连 `https://api.deepseek.com/chat/completions`，不经过任何中转服务器

## 一、clone 之后先做两件事

1. **建 `android/local.properties`**（该文件已被 `.gitignore` 排除，不要提交）：

   ```
   sdk.dir=/你的/Android/Sdk 路径
   ```

   或者直接设环境变量 `ANDROID_HOME` / `ANDROID_SDK_ROOT`，AGP 会自动识别。

2. **签名证书不在仓库里**。`app/uvs-release.jks` 与 `local.properties` 一样被排除，
   `app/build.gradle.kts` 里的 `selfUse` 签名配置只是自用占位（口令 `uvsstudio`）。
   `./gradlew test` 和 `./gradlew assembleDebug` 不需要它；要打 release 包请自备 jks，
   或把该 signingConfig 换成自己的配置。

环境要求：**JDK 17**、**Android SDK Platform 35 + Build-Tools 35.0.1**。
Gradle 用仓库自带的 wrapper（8.9，走腾讯云镜像，国内可直连），无需另外安装。
依赖仓库在 `settings.gradle.kts` 里配了阿里云镜像。

```bash
cd android
./gradlew test                 # 单元测试
./gradlew assembleDebug        # debug APK
./gradlew assembleRelease      # release APK（需自备签名证书）
```

## 二、现在能做什么

| 页面 | 能力 |
|---|---|
| 工作台 | 创意输入 → 时长/画幅/平台 → 解析 → A 级确认（缺信息必须先答）→ B/C 级建议可改 → 中文提示词（可含/不含分镜）→ 英文译文 → 分镜表 → 平台适配说明 → 导出 JSON / 分享 CSV / 保存到历史 |
| 历史 | Room 本地库：搜索、重命名、删除、单条导出、继续编辑；显示条数与占用空间；断网可翻 |
| 设置 | API Key（加密存、可验证、可清除）、模型选择、新工程默认参数、清空历史与草稿 |
| 术语表 | 景别 / 运镜 / 光线 / 声音 / 主体类型，中英对照，可搜索 |

## 三、测试

```bash
cd android && ./gradlew test
```

40 个 JVM 测试，全部通过：

| 测试类 | 数量 | 覆盖 |
|---|---|---|
| `golden.PromptGoldenTest` | 5 | 提示词 / 分镜 / CSV / 三段解析提示词，与 Web 版**逐字**比对 |
| `data.UvsValidatorTest` | 18 | R2–R7 每条都有反例，外加 schema 越界、枚举、id 规则、非法 JSON |
| `data.TransferTest` | 9 | 导出→导入往返提示词一致、裸 UVS 导入、版本提示、CSV 转义与 BOM、文件名 |
| `data.ParseRulesTest` | 6 | 创意长度、时长 1–120、Muse 10 秒上限、Muse 三档画幅 |
| `ui.AppSmokeTest` | 2 | Robolectric 真拉起 MainActivity 与整棵 Compose 树（主题、导航、DataStore 都走到） |

### Golden 是怎么来的

不是手抄的：把 Web 版 `lib/compose.ts`、`prompt.ts`、`transfer.ts` 原封不动编译成 CommonJS，
用 5 组固定样例（含中文引号、破折号、换行、多主体、单段、六段 10 秒横屏）跑出字符串，
再生成 Kotlin 测试文件。Web 版源码就在**同一个仓库**里，重新生成：

```bash
# 在仓库根建临时目录
mkdir -p .golden-gen/src
cd .golden-gen
npm i typescript zod
cp ../app/lib/{uvs,compose,prompt,platforms,labels,transfer}.ts src/
npx tsc src/*.ts --outDir out --module commonjs --target es2020 --esModuleInterop --skipLibCheck
node gen.js                        # 生成器见交付包 golden/gen.js
cp PromptGoldenTest.kt ../android/app/src/test/java/com/myai/uvs/golden/
```

## 四、代码地图（与 Web 版一一对应）

| Web 版 `app/lib/` | 这里 `android/app/src/main/java/com/myai/uvs/` |
|---|---|
| `lib/uvs.ts` | `data/UvsSchema.kt`（数据类 + `AppJson`） |
| `validateUVS` | `data/UvsValidator.kt`（结构校验 + R2–R7） |
| `lib/compose.ts` | `data/PromptComposer.kt` + `data/StoryboardComposer.kt` |
| `lib/prompt.ts` | `data/PromptBuilder.kt`（system / user / repair） |
| `lib/platforms.ts` | `data/Platforms.kt` |
| `lib/labels.ts` | `data/Labels.kt` |
| `lib/glossary.ts` | `data/Glossary.kt` |
| `lib/transfer.ts` | `data/Transfer.kt`（导出包 / 导入 / CSV） |
| `lib/store.ts` | `data/DraftStore.kt` + `data/local/ProjectRepository.kt` |
| `api/parse/route.ts` | `data/DeepSeekClient.kt` + `data/ParseUseCase.kt` |
| `api/translate/route.ts` | `DeepSeekClient.translate()` |
| `app/page.tsx` | `ui/workbench/WorkbenchScreen.kt` + `WorkbenchViewModel.kt` |

## 五、与计划书不一致的地方

1. **Key 的落地方式**：计划书写 `EncryptedSharedPreferences`，实际用 `AndroidKeyStore` 里的
   AES-256-GCM 密钥加密后写 `SharedPreferences`（`data/Prefs.kt`）。底层是同一套机制，
   但不引入已废弃的 `androidx.security:security-crypto:1.1.0-alpha06`。依然不硬编码、不进日志。
2. **真机验证范围**：已在 vivo 真机完成安装、四个页面渲染与导航走查；
   「填 Key → 联网解析 → 导出/导入往返」的完整链路仍需人工跑一次。
3. **debug 包名**带 `.debug` 后缀（`com.myai.uvs.debug`），方便和 release 同时装；release 才是 `com.myai.uvs`。
4. **模型**默认 `deepseek-chat`。设置里能切 `deepseek-reasoner`，但 reasoner 对
   `response_format=json_object` 的兼容性没有实测过，切过去如果报 400，切回 chat。
5. **加分项没做**：参考图/首帧、提示词手动编辑 + diff、无 Key 离线模板降级，计划书里标的是「有时间再做」。

## 六、已知限制

- 解析一定需要 Key，并且会产生 token 费用；Key 只在「解析」「翻译」「验证连接」三处被读取。
- Muse 的 10 秒 / 6 段上限：超时长在解析前就拦下；段数超限只标 `R9` 提示，不阻止展示结果（与 Web 版行为一致）。
- 历史「占用空间」按 UVS 文本字节估算，不是数据库文件的真实体积。
- 翻译结果不落盘，只缓存在当前工作台状态里。

## 七、目录

```
android/
├─ app/src/main/java/com/myai/uvs/
│  ├─ data/            数据模型、校验、提示词、平台表、术语、传输、Key/设置、草稿
│  ├─ data/local/      Room 实体/DAO/仓库、历史→工作台交接
│  ├─ ui/              导航、四个页面、主题、通用组件
│  ├─ MainActivity.kt
│  └─ UvsApp.kt        容器：数据库、Key、设置、解析用例
├─ app/src/test/       40 个测试（含 golden）
├─ gradle/             wrapper（Gradle 8.9，腾讯云镜像）
└─ .gitignore          排除 build / .gradle / local.properties / 签名与安装包
```
