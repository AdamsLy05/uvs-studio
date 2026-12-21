# UVS Studio

> 理砚集 · 作品 02 / 视频规范与提示词工具  
> 当前公开记录：[`.github.io/blog/work/uvs-studio/`](https://adamsly05.github.io/blog/work/uvs-studio/)

UVS Studio 是一个把中文创意整理为结构化视频规范（UVS）、可复制提示词与分镜表的个人工具。仓库同时提供 Next.js Web 版和 Kotlin/Jetpack Compose Android 版，两个实现共享同一套 UVS 核心规则。

## 功能

- 将创意解析为带校验和缺口问题的结构化 UVS
- 生成中文提示词、英文译文、分段说明与 CSV 分镜表
- 导出和导入 UVS JSON，支持往返校验
- 在本地保存历史项目与草稿
- Android 版可在 AndroidKeyStore 加密保存自己的 API Key；Web 版由服务端环境变量读取 Key
- 提供景别、运镜、光线、声音等中英术语表

## 仓库结构

```text
app/       Next.js 15 Web 应用
android/   Kotlin + Jetpack Compose + Room Android 应用
docs/      UVS 1.0 规范
examples/  示例 UVS 数据
```

## Web 版

环境要求：Node.js 20 或更高版本。当前依赖已升级到 `next@15.5.31`、`zod@4.6.7`，并通过 override 将 Next.js 内嵌的 `postcss` 统一到已修复版本。

```powershell
cd app
npm ci
npm test
npm run typecheck
npm run build
npm start
```

开发模式使用 `npm run dev`。如需调用解析或翻译接口，在 `app/.env.local` 配置：

```dotenv
DEEPSEEK_API_KEY=你的服务端密钥
DEEPSEEK_MODEL=deepseek-chat
```

Web 版不会把服务端 Key 发送给浏览器。历史项目存在浏览器 IndexedDB，草稿存在 `localStorage`；除调用 DeepSeek 的解析与翻译请求外，其余生成与导出离线完成。

## Android 版

环境要求：

- JDK 17
- Android SDK Platform 35
- Android Build-Tools 35.0.1

```powershell
cd android
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

Android 版默认连接 DeepSeek。API Key 由用户在应用设置页填写，通过 AndroidKeyStore 的 AES-256-GCM 密钥加密后保存，不硬编码进仓库。发布签名应当由本地、CI Secret 或安全环境变量注入，不应提交到源码。

## 质量状态

2026-12-21 在 Windows 上完成 Web 版复验：

- `npm test`：通过
- `npm run typecheck`：通过
- `npm run build`：通过
- `npm audit`：升级与 override 后为 0 项已知漏洞

Android 工程保留了单元测试、Golden 测试、Robolectric 冒烟测试及 Gradle Wrapper。当前复兴工作环境未安装 Android SDK/JDK，因此本轮没有把源码中的既有测试描述当作本次实跑结果；具备 SDK 的机器应按上述命令重新验证。

## 数据与模型边界

- 解析与翻译需要有效 API Key，并可能产生模型调用费用
- 未确认的信息应进入 `unknowns` 或问题列表，不应被包装成确定内容
- UVS 校验和平台限制会阻止无效结果定稿；Muse 等平台的上限由代码显式约束

## 许可证

原创源码和项目文档采用 [MIT License](LICENSE)。依赖包、DeepSeek 服务名称及第三方组件的许可不因本项目而改变，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

参与贡献前请阅读 [CONTRIBUTING.md](CONTRIBUTING.md)；安全问题请按 [SECURITY.md](SECURITY.md) 私下报告。
