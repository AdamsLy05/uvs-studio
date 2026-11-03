import type { UVS } from "./uvs";
import { validateUVS, type Issue } from "./uvs";
import type { StoryboardRow } from "./compose";

/** 导出文件的格式版本。将来 UVS 结构变了，靠它做迁移。 */
export const EXPORT_SCHEMA = 1;

export type ExportBundle = {
  app: "uvs-studio";
  schemaVersion: number;
  exportedAt: string;
  /** 生成这份 UVS 时用的输入，方便重新解析 */
  input?: {
    idea?: string;
    durationSec?: number;
    aspectRatio?: string;
    platform?: string;
  };
  uvs: UVS;
};

export function buildExport(
  uvs: UVS,
  input?: ExportBundle["input"],
): string {
  const bundle: ExportBundle = {
    app: "uvs-studio",
    schemaVersion: EXPORT_SCHEMA,
    exportedAt: new Date().toISOString(),
    input,
    uvs,
  };
  return JSON.stringify(bundle, null, 2);
}

export type ImportResult =
  | { ok: true; uvs: UVS; input?: ExportBundle["input"]; warning?: string }
  | { ok: false; message: string; issues?: Issue[] };

/** 把任意 JSON 文本读成 UVS；错误信息要说人话，不能只抛栈 */
export function importUVS(text: string): ImportResult {
  let raw: unknown;
  try {
    raw = JSON.parse(text);
  } catch (e) {
    return { ok: false, message: `不是合法 JSON：${e instanceof Error ? e.message : "解析失败"}` };
  }

  if (!raw || typeof raw !== "object") {
    return { ok: false, message: "文件内容不像 UVS：顶层应该是一个对象" };
  }

  const obj = raw as Partial<ExportBundle> & { uvs?: unknown };
  let warning: string | undefined;

  // 兼容三种来源：完整导出包 / 只有 uvs 字段 / 裸 UVS
  let uvsCandidate: unknown = obj.uvs ?? raw;
  if (obj.schemaVersion && obj.schemaVersion > EXPORT_SCHEMA) {
    warning = `文件版本 ${obj.schemaVersion} 比当前程序（${EXPORT_SCHEMA}）新，可能有字段读不出来`;
  }

  const result = validateUVS(uvsCandidate);
  if (result.data) {
    return { ok: true, uvs: result.data, input: obj.input, warning };
  }

  // 给出前几条人话提示
  const head = result.issues.slice(0, 4).map((i) => `${i.path || "根节点"}：${i.message}`);
  return {
    ok: false,
    message: `UVS 校验没过（${result.issues.length} 处）\n` + head.join("\n"),
    issues: result.issues,
  };
}

export function downloadText(filename: string, text: string, mime = "application/json"): void {
  const blob = new Blob([text], { type: `${mime};charset=utf-8` });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function csvCell(v: string | number | undefined): string {
  const s = v === undefined || v === null ? "" : String(v);
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}

/** 分镜转 CSV。带 BOM，Excel 打开中文不乱码 */
export function storyboardCSV(rows: StoryboardRow[]): string {
  const header = ["镜号", "时间", "画面", "动作", "镜头", "声音"];
  const lines = [header.map(csvCell).join(",")];
  for (const r of rows) {
    lines.push([r.index, r.range, r.shot, r.action, r.camera, r.audio].map(csvCell).join(","));
  }
  return "\ufeff" + lines.join("\r\n");
}
