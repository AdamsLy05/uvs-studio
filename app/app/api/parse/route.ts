import { NextResponse } from "next/server";
import { buildRepairPrompt, buildSystemPrompt, buildUserPrompt } from "@/lib/prompt";
import { validateUVS } from "@/lib/uvs";
import { limitsOf } from "@/lib/platforms";

export const runtime = "nodejs";

const ENDPOINT = "https://api.deepseek.com/chat/completions";
const MODEL = process.env.DEEPSEEK_MODEL ?? "deepseek-chat";

type Body = {
  idea?: unknown;
  durationSec?: unknown;
  aspectRatio?: unknown;
  platform?: unknown;
  qa?: unknown;
};

/** 同一维度的问题只保留一个，避免换着说法重复问 */
function dedupeQuestions(list: unknown[]): { field?: string; question?: string }[] {
  const seen = new Set<string>();
  const seenRoot = new Map<string, number>();
  const out: { field?: string; question?: string }[] = [];
  for (const raw of list) {
    if (!raw || typeof raw !== "object") continue;
    const q = raw as { field?: string; question?: string };
    const text = (q.question ?? "").replace(/[\s，。？！、,.?!]/g, "");
    if (text && seen.has(text)) continue;
    if (text) seen.add(text);
    const root = (q.field ?? "").split(".")[0];
    if (root) {
      const n = seenRoot.get(root) ?? 0;
      if (n >= 1) continue;
      seenRoot.set(root, n + 1);
    }
    out.push(q);
  }
  return out;
}

export async function POST(req: Request) {
  const key = process.env.DEEPSEEK_API_KEY;
  if (!key) {
    return NextResponse.json(
      { error: "服务端没有配置 DEEPSEEK_API_KEY。请在 .env.local 里填入后再试。" },
      { status: 503 },
    );
  }

  let body: Body;
  try {
    body = (await req.json()) as Body;
  } catch {
    return NextResponse.json({ error: "请求格式不正确" }, { status: 400 });
  }

  const idea = typeof body.idea === "string" ? body.idea.trim() : "";
  const qa = Array.isArray(body.qa)
    ? (body.qa as { question?: unknown; answer?: unknown }[])
        .filter((x) => typeof x?.answer === "string" && x.answer.trim() !== "")
        .map((x) => ({ question: String(x.question ?? ""), answer: String(x.answer) }))
    : [];
  const durationSec = Number(body.durationSec);
  const aspectRatio = typeof body.aspectRatio === "string" ? body.aspectRatio : "9:16";
  const platform = typeof body.platform === "string" ? body.platform : "muse";

  if (idea.length < 4) {
    return NextResponse.json({ error: "创意太短了，再多写一点" }, { status: 400 });
  }
  if (!Number.isInteger(durationSec) || durationSec < 1 || durationSec > 120) {
    return NextResponse.json({ error: "时长需要在 1–120 秒之间" }, { status: 400 });
  }

  // 平台硬限制：超出直接拒绝，避免给出无法执行的需求
  const limits = limitsOf(platform);
  if (limits) {
    if (durationSec > limits.maxDurationSec) {
      return NextResponse.json(
        { error: `${platform === "muse" ? "Muse" : "该平台"}单次上限 ${limits.maxDurationSec} 秒，请把时长调到 ${limits.maxDurationSec} 以内` },
        { status: 400 },
      );
    }
    if (!limits.aspectRatios.includes(aspectRatio)) {
      return NextResponse.json(
        { error: `目标平台只支持 ${limits.aspectRatios.join(" / ")} 三种画幅` },
        { status: 400 },
      );
    }
  }

  async function callModel(messages: { role: string; content: string }[]): Promise<
    { ok: true; content: string } | { ok: false; status: number; error: string; detail?: string }
  > {
    let res: Response;
    try {
      res = await fetch(ENDPOINT, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${key}`,
        },
        body: JSON.stringify({
          model: MODEL,
          temperature: 0.3,
          response_format: { type: "json_object" },
          messages,
        }),
        signal: AbortSignal.timeout(60_000),
      });
    } catch (e) {
      return {
        ok: false,
        status: 502,
        error: `调用模型失败：${e instanceof Error ? e.message : "网络错误"}`,
      };
    }
    if (!res.ok) {
      const detail = await res.text().catch(() => "");
      return { ok: false, status: 502, error: `模型接口返回 ${res.status}`, detail: detail.slice(0, 300) };
    }
    const payload = (await res.json()) as { choices?: { message?: { content?: string } }[] };
    return { ok: true, content: payload.choices?.[0]?.message?.content ?? "" };
  }

  const system = { role: "system", content: buildSystemPrompt() };
  const user = {
    role: "user",
    content: buildUserPrompt({ idea, durationSec, aspectRatio, platform }, qa),
  };

  const first = await callModel([system, user]);
  if (!first.ok) {
    return NextResponse.json({ error: first.error, detail: first.detail }, { status: first.status });
  }

  let parsed: { uvs?: unknown; questions?: unknown };
  try {
    parsed = JSON.parse(first.content);
  } catch {
    return NextResponse.json(
      { error: "模型返回的不是合法 JSON，可以重试一次", raw: first.content.slice(0, 500) },
      { status: 502 },
    );
  }

  let check = validateUVS(parsed.uvs);
  let repaired = false;
  let finalRaw = parsed;

  // 校验没过就带着错误回模型修一次，只改错不重写
  if (!check.data && check.issues.length > 0) {
    const fix = await callModel([
      system,
      { role: "user", content: buildRepairPrompt(first.content, check.issues) },
    ]);
    if (fix.ok) {
      try {
        const second = JSON.parse(fix.content) as { uvs?: unknown; questions?: unknown };
        const recheck = validateUVS(second.uvs);
        if (recheck.data) {
          check = recheck;
          finalRaw = second;
          repaired = true;
        } else if (recheck.issues.length < check.issues.length) {
          check = recheck;
          finalRaw = second;
          repaired = true;
        }
      } catch {
        // 修复输出仍不合法，保留第一次的结果与错误
      }
    }
  }

  const rawQuestions = Array.isArray(finalRaw.questions) ? finalRaw.questions : [];
  const questions = dedupeQuestions(rawQuestions);

  // A 级缺口存在时不得定稿：有任何一个 level "A" 的未知项，就不算通过
  const unknownList = (((finalRaw.uvs as { unknowns?: { level?: string }[] })?.unknowns) ?? []);
  const segments = (((finalRaw.uvs as { timeline?: unknown[] })?.timeline) ?? []).length;
  const segmentLimit = limits?.maxSegments ?? 12;
  if (segments > segmentLimit) {
    check.issues.push({
      code: "R9",
      path: "timeline",
      message: `当前平台单条消息最多 ${segmentLimit} 段，这里是 ${segments} 段，需要拆成多条`,
    });
  }
  const aLevelCount = unknownList.filter((u) => u.level === "A").length;
  const finalized = Boolean(check.data) && aLevelCount === 0;

  return NextResponse.json({
    uvs: check.data ?? finalRaw.uvs,
    valid: finalized,
    issues: check.issues,
    questions,
    repaired,
    model: MODEL,
  });
}
