export type PlatformNote = { label: string; value: string; known: boolean };

export type PlatformLimits = {
  maxDurationSec: number;
  aspectRatios: readonly string[];
  maxSegments: number;
  negativeStyle: "merge" | "field";
};

export type PlatformInfo = {
  name: string;
  updatedAt?: string;
  limits?: PlatformLimits;
  notes: PlatformNote[];
};

/**
 * 平台能力表。
 * Muse 一栏依据《Muse 视频生成适配说明（实测验证版）2026-11-02》，
 * 全部为真实调用 + ffprobe 核验的结果；未验证项明确标"未验证"。
 */
export const PLATFORMS: Record<string, PlatformInfo> = {
  muse: {
    name: "Muse",
    updatedAt: "2026-11-02",
    limits: {
      maxDurationSec: 10,
      aspectRatios: ["9:16", "16:9", "4:3"],
      maxSegments: 6,
      negativeStyle: "merge",
    },
    notes: [
      { label: "生成方式", value: "在对话里用自然语言描述，提示词会原样传给视频子代理再扩展成分镜", known: true },
      { label: "语言", value: "中英文提示词都可以", known: true },
      { label: "单次时长", value: "上限 10 秒（要 20 秒也只给 10 秒）；提示词写多少给多少", known: true },
      { label: "画幅", value: "9:16 / 16:9 / 4:3 已验证；1:1 及特殊比例未验证", known: true },
      { label: "负面提示词", value: "没有独立字段，排除性要求要写进正向提示词末尾", known: true },
      { label: "参考图 / 首帧", value: "支持，首图作为人物或场景锚点，可维持跨片段一致性", known: true },
      { label: "真人照片动起来", value: "受内容审核限制，大动作（后空翻、跳舞）可能被直接拒绝，换说法也绕不过", known: true },
      { label: "单次段数", value: "同一条消息最多 6 段，超长内容靠多段拼接", known: true },
      { label: "声音", value: "在提示词里写即可，例如「只要现场环境音，不要配乐」", known: true },
      { label: "输出", value: "mp4（H.264 + AAC），可直接发布", known: true },
    ],
  },
  generic: {
    name: "通用",
    notes: [
      { label: "说明", value: "不绑定具体平台，只输出结构化描述与提示词", known: true },
      { label: "时长", value: "按 UVS 规范 1–120 秒", known: true },
      { label: "适配", value: "把提示词按目标平台习惯自行调整", known: true },
    ],
  },
};

export function limitsOf(platform: string): PlatformLimits | null {
  return PLATFORMS[platform]?.limits ?? null;
}

export const MUSE_ASPECTS = ["9:16", "16:9", "4:3"] as const;
