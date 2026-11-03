import type { UVS } from "./uvs";

const SHOT_CN: Record<string, string> = {
  "extreme-wide": "大远景",
  wide: "远景",
  full: "全景",
  medium: "中景",
  "close-up": "特写",
  "extreme-close-up": "大特写",
};

const MOVE_CN: Record<string, string> = {
  static: "固定机位",
  pan: "横向摇镜",
  tilt: "纵向摇镜",
  dolly: "推轨",
  zoom: "变焦推进",
  handheld: "手持跟随",
  orbit: "环绕",
};

const LIGHT_CN: Record<string, string> = {
  hard: "硬光",
  soft: "柔光",
  diffuse: "漫射光",
};

const DIR_CN: Record<string, string> = {
  front: "正面光",
  side: "侧光",
  back: "逆光",
  top: "顶光",
  bottom: "底光",
};

const TEMP_CN: Record<string, string> = { warm: "暖调", neutral: "中性色温", cool: "冷调" };

const TOD_CN: Record<string, string> = {
  dawn: "黎明",
  morning: "清晨",
  noon: "正午",
  afternoon: "午后",
  dusk: "傍晚",
  night: "夜晚",
};

const AUDIO_CN: Record<string, string> = {
  ambience: "环境声",
  music: "配乐",
  sfx: "音效",
  voice: "人声",
};

/**
 * 从同一份 UVS 拼出中文提示词。纯模板，不调用模型，保证与 JSON 不矛盾。
 * includeTimeline：把分镜段落也并进同一段话，方便整体粘贴。
 */
export function composePrompt(uvs: UVS, options: { includeTimeline?: boolean } = {}): string {
  const includeTimeline = options.includeTimeline ?? true;
  const parts: string[] = [];
  const m = uvs.meta;
  const ratio = m.aspectRatio === "9:16" ? "竖屏" : m.aspectRatio === "16:9" ? "横屏" : m.aspectRatio;

  parts.push(`${m.durationSec} 秒${ratio}（${m.aspectRatio}）。`);

  const env = uvs.environment;
  const envBits = [
    env.timeOfDay ? TOD_CN[env.timeOfDay] ?? env.timeOfDay : "",
    env.weather ? env.weather : "",
    env.place,
  ].filter(Boolean);
  if (envBits.length) parts.push(`场景：${envBits.join("，")}。`);

  const subjects = uvs.subject
    .map((s) => `${s.description}${s.count > 1 ? `（${s.count} 个）` : ""}`)
    .join("；");
  parts.push(`主体：${subjects}。`);

  const beats = [...uvs.action]
    .sort((a, b) => a.order - b.order)
    .map((a) => a.beat)
    .join("，然后");
  if (beats) parts.push(`动作与事件：${beats}。`);

  const cam = uvs.camera;
  if (cam) {
    const camBits = [cam.shot ? SHOT_CN[cam.shot] ?? cam.shot : "", cam.movement ? MOVE_CN[cam.movement] ?? cam.movement : ""]
      .filter(Boolean)
      .join("，");
    if (camBits) parts.push(`镜头：${camBits}${cam.note ? `，${cam.note}` : ""}。`);
  }

  const light = uvs.lighting;
  if (light) {
    const lightBits = [
      light.quality ? LIGHT_CN[light.quality] ?? light.quality : "",
      light.direction ? DIR_CN[light.direction] ?? light.direction : "",
      light.colorTemp ? TEMP_CN[light.colorTemp] ?? light.colorTemp : "",
    ]
      .filter(Boolean)
      .join("、");
    if (lightBits) parts.push(`光线：${lightBits}${light.note ? `，${light.note}` : ""}。`);
  }

  const style = uvs.visualStyle;
  if (style) {
    const styleBits = [style.look, style.palette, style.texture].filter(Boolean).join("，");
    if (styleBits) parts.push(`风格：${styleBits}。`);
  }

  if (uvs.audio && uvs.audio.length) {
    const audio = uvs.audio.map((a) => `${AUDIO_CN[a.kind] ?? a.kind}：${a.description}`).join("；");
    parts.push(`声音：${audio}。`);
  }

  if (includeTimeline && uvs.timeline.length > 1) {
    const segs = uvs.timeline
      .map((s, i) => {
        const extra = [s.camera, s.audio].filter(Boolean).join("，");
        return `${i + 1}. ${s.startSec}–${s.endSec} 秒：${s.shot}${s.action ? `，${s.action}` : ""}${
          extra ? `，${extra}` : ""
        }`;
      })
      .join("；");
    parts.push(`分镜顺序：${segs}。`);
  }

  if (uvs.constraints.length) {
    parts.push(`要求：${uvs.constraints.join("；")}。`);
  }

  return parts.join("");
}

export type StoryboardRow = {
  index: number;
  range: string;
  shot: string;
  action?: string;
  camera?: string;
  audio?: string;
};

export function composeStoryboard(uvs: UVS): StoryboardRow[] {
  return uvs.timeline.map((s, i) => ({
    index: i + 1,
    range: `${s.startSec}–${s.endSec}s`,
    shot: s.shot,
    action: s.action,
    camera: s.camera,
    audio: s.audio,
  }));
}
