/**
 * 冒烟测试：导出/导入往返 + 坏输入拒绝 + CSV 生成。
 * 运行：npm run test
 */
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";

import { buildExport, importUVS, storyboardCSV } from "../lib/transfer.ts";
import { validateUVS } from "../lib/uvs.ts";
import { composePrompt, composeStoryboard } from "../lib/compose.ts";

const samplePath = path.join(import.meta.dirname, "..", "..", "examples", "uvs-sample.json");
const raw = JSON.parse(fs.readFileSync(samplePath, "utf8"));
const checked = validateUVS((raw as { uvs?: unknown }).uvs ?? raw);
assert.ok(checked.data, `样例 UVS 没通过校验：${JSON.stringify(checked.issues?.slice(0, 3))}`);
const uvs = checked.data!;

// 1. 导出 → 导入 → 提示词逐字一致
const exported = buildExport(uvs, {
  idea: "冒烟测试",
  durationSec: uvs.meta.durationSec,
  aspectRatio: uvs.meta.aspectRatio,
  platform: uvs.meta.platform,
});
const back = importUVS(exported);
assert.ok(back.ok, "导出的文件应该能导入回来");
if (back.ok) {
  assert.equal(
    composePrompt(back.uvs, { includeTimeline: true }),
    composePrompt(uvs, { includeTimeline: true }),
    "往返后提示词应完全一致",
  );
}

// 2. 裸 UVS（没有导出包装）也能读
assert.ok(importUVS(JSON.stringify(uvs)).ok, "裸 UVS 应可导入");

// 3. 坏输入要被挡住，并给出人话
const broken = importUVS('{"uvs": {"version": "1.0"}}');
assert.equal(broken.ok, false, "残缺 UVS 必须被拒绝");
if (!broken.ok) assert.match(broken.message, /校验没过/);

const notJson = importUVS("这不是 JSON");
assert.equal(notJson.ok, false, "非 JSON 必须被拒绝");

// 4. CSV：带 BOM、表头正确、行数对得上
const csv = storyboardCSV(composeStoryboard(uvs));
assert.equal(csv.charCodeAt(0), 0xfeff, "CSV 应带 BOM，否则 Excel 中文乱码");
const lines = csv.split("\r\n");
assert.equal(lines[0].replace("\ufeff", ""), "镜号,时间,画面,动作,镜头,声音");
assert.equal(lines.length, uvs.timeline.length + 1, "CSV 行数 = 分镜段数 + 表头");

console.log("✓ 往返提示词一致 / 裸 UVS 可导入 / 坏输入被拒 / CSV 正确");
