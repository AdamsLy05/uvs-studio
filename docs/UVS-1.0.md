# UVS 1.0 · Universal Video Specification

> 通用视频创作与提示词规范 · 草案 v0.1
> 状态：待确认 ｜ 2026-11-02

## 0. 这份规范解决什么

把「一段自然语言创意」变成「一份结构化、可校验、能派生多种输出的数据」。

所有输出（JSON、中文提示词、分镜、适配说明）都从**同一份 UVS 数据**生成，不允许各自独立发挥——这是不矛盾的唯一保证。

原则三条：

1. **结构先于文案**。先定字段，再写提示词。
2. **不知道就说不知道**。缺的信息进 `unknowns`，不许编。
3. **单位统一**。时长一律秒，时间线一律相对起点。

---

## 1. 顶层结构

```json
{
  "version": "1.0",
  "meta": {},
  "subject": [],
  "environment": {},
  "action": [],
  "camera": [],
  "lighting": {},
  "visualStyle": {},
  "audio": [],
  "timeline": [],
  "constraints": [],
  "references": [],
  "unknowns": []
}
```

| 字段 | 必填 | 说明 |
|---|---|---|
| `version` | 是 | 固定 `"1.0"` |
| `meta` | 是 | 本次创作的全局参数 |
| `subject` | 是 | 至少一项 |
| `environment` | 是 | 场景与环境 |
| `action` | 是 | 至少一项 |
| `camera` | 否 | 缺省时由生成阶段按 C 级补全 |
| `lighting` | 否 | 同上 |
| `visualStyle` | 否 | 同上 |
| `audio` | 否 | 同上 |
| `timeline` | 是 | 1–12 段，与 `meta.durationSec` 对齐 |
| `constraints` | 否 | 用户明确的硬约束，**生成时不得违背** |
| `references` | 否 | 参考素材链接或描述 |
| `unknowns` | 否 | 显式记录的未知项 |

---

## 2. 字段定义

### 2.1 meta

| 字段 | 类型 | 必填 | 约束 |
|---|---|---|---|
| `title` | string | 否 | ≤ 40 字 |
| `logline` | string | 否 | 一句话概括，≤ 120 字 |
| `durationSec` | number | 是 | 1–120，整数；默认 5 |
| `aspectRatio` | enum | 是 | `16:9` `9:16` `1:1` `4:3` `21:9` |
| `platform` | enum | 是 | `muse` `generic` |
| `language` | enum | 否 | `zh` `en`，默认 `zh` |

### 2.2 subject（数组，≥1）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `id` | string | 是 | 本文件内唯一，如 `s1` |
| `kind` | enum | 是 | `human` `animal` `object` `creature` `scenery` `abstract` |
| `description` | string | 是 | 外观、年龄、服饰等可观察特征 |
| `count` | number | 否 | 数量，默认 1 |

> 涉及真人的 `description` 只写外观，不写身份推断。

### 2.3 environment

| 字段 | 类型 | 必填 |
|---|---|---|
| `place` | string | 是 |
| `timeOfDay` | enum `dawn` `morning` `noon` `afternoon` `dusk` `night` | 否 |
| `weather` | string | 否 |
| `details` | string[] | 否 |

### 2.4 action（数组，≥1）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `subjectId` | string | 是 | 引用 `subject[].id` |
| `beat` | string | 是 | 这一拍做什么，一句话 |
| `order` | number | 是 | 从 1 递增 |

### 2.5 camera

| 字段 | 类型 | 必填 |
|---|---|---|
| `shot` | enum `extreme-wide` `wide` `full` `medium` `close-up` `extreme-close-up` | 否 |
| `movement` | enum `static` `pan` `tilt` `dolly` `zoom` `handheld` `orbit` | 否 |
| `note` | string | 否 |

### 2.6 lighting

| 字段 | 类型 | 必填 |
|---|---|---|
| `quality` | enum `hard` `soft` `diffuse` | 否 |
| `direction` | enum `front` `side` `back` `top` `bottom` | 否 |
| `colorTemp` | enum `warm` `neutral` `cool` | 否 |
| `note` | string | 否 |

### 2.7 visualStyle

| 字段 | 类型 | 必填 |
|---|---|---|
| `look` | string | 否 | 如「实拍感」「动画」 |
| `palette` | string | 否 |
| `texture` | string | 否 | 如「胶片颗粒」 |

### 2.8 audio（数组）

| 字段 | 类型 | 必填 |
|---|---|---|
| `kind` | enum `ambience` `music` `sfx` `voice` | 是 |
| `description` | string | 是 |

### 2.9 timeline（数组，≥1）

| 字段 | 类型 | 必填 | 约束 |
|---|---|---|---|
| `startSec` | number | 是 | 从 0 开始 |
| `endSec` | number | 是 | > startSec，且 ≥ startSec+1 |
| `shot` | string | 是 | 这一段画面的概括 |
| `action` | string | 否 | 这一段的动作 |
| `camera` | string | 否 | 这一段的运镜 |
| `audio` | string | 否 | 这一段的声音 |

### 2.10 constraints / references

`constraints`：字符串数组，用户的硬性要求（「不要真人」「不要文字」「必须竖屏」）。
`references`：`{ type: "image"|"video"|"text", value: string, note?: string }`。

### 2.11 unknowns（关键）

```json
{ "field": "software.camera.movement", "reason": "用户未指定", "level": "B" }
```

| 字段 | 类型 | 必填 |
|---|---|---|
| `field` | string | 是 | 指向本规范内的字段路径 |
| `reason` | string | 是 |
| `level` | enum `A` `B` `C` | 是 |

**用途**：给模型一个"诚实出口"。任何它不确定的信息都写进来，而不是编一个看起来合理的值。

---

## 3. 校验规则

| 编号 | 规则 |
|---|---|
| R1 | `durationSec` 为 1–120 的整数 |
| R2 | `timeline` 按 `startSec` 升序，**第一段从 0 开始** |
| R3 | 相邻段落**首尾相接**，不重叠不留空 |
| R4 | 每段时长 ≥ 1 秒 |
| R5 | **最后一段的 `endSec` 等于 `durationSec`** |
| R6 | `subject[].id` 唯一；`action[].subjectId` 必须存在 |
| R7 | `unknowns[].field` 必须是规范内的合法路径 |
| R8 | `constraints` 中的每一条，生成阶段不得违背 |

R2–R5 由 Schema 之外的一道校验函数保证（JSON Schema 表达跨字段约束很别扭，用代码更清楚）。

---

## 4. 信息确认分级

| 级别 | 字段 | 处理 |
|---|---|---|
| **A** | `meta.durationSec` `meta.aspectRatio` `meta.platform`、`subject[].kind` 与核心描述、`action` 主线、结局 | 必须问，未答不得定稿 |
| **B** | `camera` `lighting` `environment.details` `audio` | 给建议，可选采纳 |
| **C** | `timeline` 切分、转折衔接、普通技术参数 | 自动补全，事后可改 |

流程约束：**A 级未确认时，`status` 停留在 `awaiting-confirmation`，不产出最终 JSON。**

---

## 5. 输出派生规则

同一份 UVS 派生四种输出，禁止各写各的：

1. **JSON**：UVS 本体，通过 Schema 校验
2. **自然语言提示词**：按 `subject → action → environment → camera → lighting → style → audio` 顺序组织，中文，一段话
3. **分镜时间轴**：来自 `timeline[]`，标注秒区间
4. **适配说明**：来自平台能力表 + `unknowns`，**未知项显式标注**

---

## 6. 第一版的范围决定

| 决定 | 值 | 理由 |
|---|---|---|
| 时长上限 | 120 秒 | 目标平台以短视频为主，留余量 |
| 时间线段数 | 1–12 段 | 配合「每段 ≥1 秒」，超长会失去意义 |
| 平台枚举 | `muse` / `generic` | 先只支持一个真实平台，其余走通用 |
| 默认时长 | 5 秒 | 与常用短片一致 |

## 7. 版本与兼容

- 当前 `version: "1.0"`，字段只增不改；删改字段须升 `1.1`
- 历史记录里保存 `version`，读取时按版本迁移

## 8. 平台限制（Muse，2026-11-02 实测）

| 项 | 限制 | 处理方式 |
|---|---|---|
| 单次时长 | 上限 10 秒 | 超出直接拒绝，提示改短 |
| 画幅 | 仅 9:16 / 16:9 / 4:3 | UI 只给这三档 |
| 负面提示词 | 无独立字段 | 约束写进正向提示词末尾 |
| 单次段数 | 最多 6 段 | 超出给出 R9 提醒，建议拆条 |

依据：《Muse 视频生成适配说明（实测验证版）》。
