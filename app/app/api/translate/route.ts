import { NextResponse } from "next/server";

export const runtime = "nodejs";

const ENDPOINT = "https://api.deepseek.com/chat/completions";
const MODEL = process.env.DEEPSEEK_MODEL ?? "deepseek-chat";

const SYSTEM = `你是视频提示词的译者。把中文视频创作提示词译成自然、地道的英文，供视频生成模型直接使用。

要求：
1. 不要逐字直译。按英语视频提示词的惯用表达重写，读起来像人写的。
2. 使用行业通用术语：close-up / medium shot / dolly-in / handheld / dolly / zoom / warm lighting / soft light 等。
3. 时长、画幅（如 5 seconds, 9:16 vertical）照原样保留。
4. 所有硬性要求（不要出现真人、不要品牌标识等）必须完整译出，放在结尾。
5. 不要添加原文没有的内容，不要解释，不要 markdown，只输出译文一段话。`;

export async function POST(req: Request) {
  const key = process.env.DEEPSEEK_API_KEY;
  if (!key) {
    return NextResponse.json({ error: "服务端没有配置 DEEPSEEK_API_KEY" }, { status: 503 });
  }

  let body: { text?: unknown };
  try {
    body = (await req.json()) as { text?: unknown };
  } catch {
    return NextResponse.json({ error: "请求格式不正确" }, { status: 400 });
  }

  const text = typeof body.text === "string" ? body.text.trim() : "";
  if (text.length < 4) {
    return NextResponse.json({ error: "没有可翻译的内容" }, { status: 400 });
  }

  let res: Response;
  try {
    res = await fetch(ENDPOINT, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${key}` },
      body: JSON.stringify({
        model: MODEL,
        temperature: 0.4,
        messages: [
          { role: "system", content: SYSTEM },
          { role: "user", content: text },
        ],
      }),
      signal: AbortSignal.timeout(60_000),
    });
  } catch (e) {
    return NextResponse.json(
      { error: `翻译失败：${e instanceof Error ? e.message : "网络错误"}` },
      { status: 502 },
    );
  }

  if (!res.ok) {
    return NextResponse.json({ error: `翻译接口返回 ${res.status}` }, { status: 502 });
  }

  const payload = (await res.json()) as { choices?: { message?: { content?: string } }[] };
  const out = (payload.choices?.[0]?.message?.content ?? "").trim();
  if (!out) {
    return NextResponse.json({ error: "翻译结果为空，重试一次" }, { status: 502 });
  }
  return NextResponse.json({ text: out });
}
