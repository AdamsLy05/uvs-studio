import { z } from "zod";

/** UVS 1.0 —— 通用视频创作规范的数据定义。字段含义见 docs/UVS-1.0.md */

export const ASPECT_RATIOS = ["16:9", "9:16", "1:1", "4:3", "21:9"] as const;
export const PLATFORMS = ["muse", "generic"] as const;

const nonEmpty = (max: number) => z.string().trim().min(1).max(max);

export const MetaSchema = z.object({
  title: z.string().trim().max(40).optional(),
  logline: z.string().trim().max(120).optional(),
  durationSec: z.number().int().min(1).max(120),
  aspectRatio: z.enum(ASPECT_RATIOS),
  platform: z.enum(PLATFORMS),
  language: z.enum(["zh", "en"]).default("zh"),
});

export const SubjectSchema = z.object({
  id: nonEmpty(20).regex(/^[a-zA-Z][a-zA-Z0-9_-]*$/, "id 需以字母开头"),
  kind: z.enum(["human", "animal", "object", "creature", "scenery", "abstract"]),
  description: nonEmpty(300),
  count: z.number().int().min(1).max(50).default(1),
});

export const EnvironmentSchema = z.object({
  place: nonEmpty(100),
  timeOfDay: z
    .enum(["dawn", "morning", "noon", "afternoon", "dusk", "night"])
    .optional(),
  weather: z.string().trim().max(60).optional(),
  details: z.array(nonEmpty(60)).max(10).optional(),
});

export const ActionSchema = z.object({
  subjectId: nonEmpty(20),
  beat: nonEmpty(120),
  order: z.number().int().min(1),
});

export const CameraSchema = z.object({
  shot: z
    .enum(["extreme-wide", "wide", "full", "medium", "close-up", "extreme-close-up"])
    .optional(),
  movement: z
    .enum(["static", "pan", "tilt", "dolly", "zoom", "handheld", "orbit"])
    .optional(),
  note: z.string().trim().max(120).optional(),
});

export const LightingSchema = z.object({
  quality: z.enum(["hard", "soft", "diffuse"]).optional(),
  direction: z.enum(["front", "side", "back", "top", "bottom"]).optional(),
  colorTemp: z.enum(["warm", "neutral", "cool"]).optional(),
  note: z.string().trim().max(120).optional(),
});

export const VisualStyleSchema = z.object({
  look: z.string().trim().max(60).optional(),
  palette: z.string().trim().max(60).optional(),
  texture: z.string().trim().max(60).optional(),
});

export const AudioSchema = z.object({
  kind: z.enum(["ambience", "music", "sfx", "voice"]),
  description: nonEmpty(120),
});

export const TimelineSegmentSchema = z.object({
  startSec: z.number().min(0),
  endSec: z.number().min(0),
  shot: nonEmpty(120),
  action: z.string().trim().max(120).optional(),
  camera: z.string().trim().max(120).optional(),
  audio: z.string().trim().max(120).optional(),
});

export const ReferenceSchema = z.object({
  type: z.enum(["image", "video", "text"]),
  value: z.string().trim().min(1).max(500),
  note: z.string().trim().max(120).optional(),
});

export const UnknownSchema = z.object({
  field: nonEmpty(80),
  reason: nonEmpty(120),
  level: z.enum(["A", "B", "C"]),
});

export const UVSSchema = z.object({
  version: z.literal("1.0"),
  meta: MetaSchema,
  subject: z.array(SubjectSchema).min(1).max(8),
  environment: EnvironmentSchema,
  action: z.array(ActionSchema).min(1).max(20),
  camera: CameraSchema.optional(),
  lighting: LightingSchema.optional(),
  visualStyle: VisualStyleSchema.optional(),
  audio: z.array(AudioSchema).max(10).optional(),
  timeline: z.array(TimelineSegmentSchema).min(1).max(12),
  constraints: z.array(nonEmpty(80)).max(10).default([]),
  references: z.array(ReferenceSchema).max(5).default([]),
  unknowns: z.array(UnknownSchema).max(20).default([]),
});

export type UVS = z.infer<typeof UVSSchema>;
export type Meta = z.infer<typeof MetaSchema>;
export type Subject = z.infer<typeof SubjectSchema>;
export type TimelineSegment = z.infer<typeof TimelineSegmentSchema>;
export type Unknown = z.infer<typeof UnknownSchema>;

/** unknowns.field 的合法前缀：按顶层维度判断，避免逐个字段维护 */
const FIELD_ROOTS = [
  "meta",
  "subject",
  "environment",
  "action",
  "camera",
  "lighting",
  "visualStyle",
  "audio",
  "timeline",
  "constraints",
  "references",
];

export type Issue = { code: string; path: string; message: string };

/**
 * 跨字段校验。JSON Schema 表达这些约束很别扭，用代码更清楚。
 */
export function validateUVS(input: unknown): { data?: UVS; issues: Issue[] } {
  const parsed = UVSSchema.safeParse(input);
  if (!parsed.success) {
    return {
      issues: parsed.error.issues.map((i) => ({
        code: "schema",
        path: i.path.join("."),
        message: i.message,
      })),
    };
  }

  const uvs = parsed.data;
  const issues: Issue[] = [];
  const total = uvs.meta.durationSec;

  const first = uvs.timeline[0];
  if (first.startSec !== 0) {
    issues.push({ code: "R2", path: "timeline.0.startSec", message: "第一段必须从 0 开始" });
  }

  for (let i = 0; i < uvs.timeline.length; i++) {
    const seg = uvs.timeline[i];
    if (seg.endSec <= seg.startSec) {
      issues.push({
        code: "R4",
        path: `timeline.${i}`,
        message: `第 ${i + 1} 段结束时间必须晚于开始时间`,
      });
    } else if (seg.endSec - seg.startSec < 1) {
      issues.push({
        code: "R4",
        path: `timeline.${i}`,
        message: `第 ${i + 1} 段时长不足 1 秒`,
      });
    }
    const next = uvs.timeline[i + 1];
    if (next && Math.abs(next.startSec - seg.endSec) > 1e-6) {
      issues.push({
        code: "R3",
        path: `timeline.${i}`,
        message: `第 ${i + 1} 段与第 ${i + 2} 段没有首尾相接`,
      });
    }
  }

  const last = uvs.timeline[uvs.timeline.length - 1];
  if (Math.abs(last.endSec - total) > 1e-6) {
    issues.push({
      code: "R5",
      path: "timeline",
      message: `最后一段结束于 ${last.endSec}s，与总时长 ${total}s 不一致`,
    });
  }

  const ids = new Set<string>();
  for (const s of uvs.subject) {
    if (ids.has(s.id)) {
      issues.push({ code: "R6", path: "subject", message: `主体 id 重复：${s.id}` });
    }
    ids.add(s.id);
  }
  for (const [i, a] of uvs.action.entries()) {
    if (!ids.has(a.subjectId)) {
      issues.push({
        code: "R6",
        path: `action.${i}.subjectId`,
        message: `引用了不存在的主体：${a.subjectId}`,
      });
    }
  }

  for (const [i, u] of uvs.unknowns.entries()) {
    const root = u.field.split(".")[0];
    const ok = FIELD_ROOTS.includes(root) && (u.field === root || u.field.startsWith(`${root}.`));
    if (!ok) {
      issues.push({
        code: "R7",
        path: `unknowns.${i}.field`,
        message: `未知项路径不在规范内：${u.field}`,
      });
    }
  }

  return issues.length > 0 ? { issues } : { data: uvs, issues };
}
