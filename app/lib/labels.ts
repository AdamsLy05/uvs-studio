/** 把 UVS 的英文字段路径和原始值翻成人能看懂的中文，供界面展示。 */

export const FIELD_LABELS: Record<string, string> = {
  meta: "基本信息",
  "meta.title": "标题",
  "meta.logline": "一句话概括",
  "meta.language": "语言",
  subject: "主体",
  "subject.description": "主体外观",
  "subject.kind": "主体类型",
  environment: "场景",
  "environment.place": "地点",
  "environment.timeOfDay": "时间",
  "environment.weather": "天气",
  "environment.details": "场景细节",
  action: "动作与事件",
  camera: "镜头",
  "camera.shot": "景别",
  "camera.movement": "运镜",
  lighting: "光线",
  "lighting.quality": "光质",
  "lighting.direction": "光位",
  "lighting.colorTemp": "色温",
  visualStyle: "视觉风格",
  "visualStyle.look": "风格",
  "visualStyle.palette": "配色",
  "visualStyle.texture": "质感",
  audio: "声音",
  timeline: "时间线",
  constraints: "硬性要求",
  references: "参考素材",
};

const SHOT: Record<string, string> = {
  "extreme-wide": "大远景", wide: "远景", full: "全景", medium: "中景",
  "close-up": "特写", "extreme-close-up": "大特写",
};
const MOVE: Record<string, string> = {
  static: "固定机位", pan: "横向摇镜", tilt: "纵向摇镜", dolly: "推轨",
  zoom: "变焦推进", handheld: "手持跟随", orbit: "环绕",
};
const LIGHT: Record<string, string> = { hard: "硬光", soft: "柔光", diffuse: "漫射光" };
const DIR: Record<string, string> = {
  front: "正面光", side: "侧光", back: "逆光", top: "顶光", bottom: "底光",
};
const TEMP: Record<string, string> = { warm: "暖调", neutral: "中性色温", cool: "冷调" };
const TOD: Record<string, string> = {
  dawn: "黎明", morning: "清晨", noon: "正午", afternoon: "午后", dusk: "傍晚", night: "夜晚",
};
const AUDIO: Record<string, string> = {
  ambience: "环境声", music: "配乐", sfx: "音效", voice: "人声",
};

function pick(map: Record<string, string>, v: unknown): string {
  return typeof v === "string" ? map[v] ?? v : "";
}

/** 把一个字段的原始值渲染成中文摘要；改的时候也照这个格式写回去。 */
export function formatFieldValue(field: string, value: unknown): string {
  if (value === undefined || value === null) return "";

  const root = field.split(".")[0];
  const obj = value as Record<string, unknown>;

  if (root === "camera" && typeof value === "object") {
    return [pick(SHOT, obj.shot), pick(MOVE, obj.movement), typeof obj.note === "string" ? obj.note : ""]
      .filter(Boolean).join("，");
  }
  if (root === "lighting" && typeof value === "object") {
    return [pick(LIGHT, obj.quality), pick(DIR, obj.direction), pick(TEMP, obj.colorTemp), typeof obj.note === "string" ? obj.note : ""]
      .filter(Boolean).join("，");
  }
  if (root === "visualStyle" && typeof value === "object") {
    return [obj.look, obj.palette, obj.texture].filter((x) => typeof x === "string" && x).join("，");
  }
  if (root === "audio" && Array.isArray(value)) {
    return value
      .map((a) => {
        const it = a as { kind?: string; description?: string };
        return `${pick(AUDIO, it.kind)}：${it.description ?? ""}`;
      })
      .join("；");
  }
  if (field === "environment.timeOfDay") return pick(TOD, value);
  if (field.startsWith("subject") && typeof value === "object" && "description" in obj) {
    return String(obj.description ?? "");
  }
  if (Array.isArray(value)) return value.map((v) => (typeof v === "string" ? v : JSON.stringify(v))).join("；");
  if (typeof value === "object") return JSON.stringify(value);
  return String(value);
}

export function labelOf(field: string): string {
  return FIELD_LABELS[field] ?? FIELD_LABELS[field.split(".")[0]] ?? field;
}
