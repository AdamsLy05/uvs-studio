"use client";

import { useEffect, useRef, useState } from "react";
import { DRAFT_KEY, saveProject } from "@/lib/store";
import { composePrompt, composeStoryboard } from "@/lib/compose";
import { PLATFORMS, limitsOf } from "@/lib/platforms";
import { formatFieldValue, labelOf } from "@/lib/labels";
import type { UVS } from "@/lib/uvs";
import { buildExport, downloadText, importUVS, storyboardCSV } from "@/lib/transfer";

type Question = { field?: string; question?: string };
type QA = { question: string; answer: string };
type Unknown = { field?: string; reason?: string; level?: string };
type Issue = { code: string; path: string; message: string };
type Result = { uvs: unknown; valid: boolean; issues: Issue[]; questions: Question[]; model: string };

function getByPath(obj: unknown, path: string): unknown {
  return path.split(".").reduce<unknown>((acc, key) => {
    if (acc && typeof acc === "object" && key in (acc as Record<string, unknown>)) {
      return (acc as Record<string, unknown>)[key];
    }
    return undefined;
  }, obj);
}

export default function Workbench() {
  const [idea, setIdea] = useState("");
  const [duration, setDuration] = useState(5);
  const [aspect, setAspect] = useState("9:16");
  const [platform, setPlatform] = useState("muse");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<Result | null>(null);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [qa, setQa] = useState<QA[]>([]);
  const [suggestions, setSuggestions] = useState<Record<string, string>>({});
  const [includeTimeline, setIncludeTimeline] = useState(true);
  const [lang, setLang] = useState<"zh" | "en">("zh");
  const [enPrompt, setEnPrompt] = useState<{ src: string; text: string }>({ src: "", text: "" });
  const [translating, setTranslating] = useState(false);
  const [copied, setCopied] = useState(false);
  const [saved, setSaved] = useState(false);
  const [parsedParams, setParsedParams] = useState<string>("");
  const [confirmClear, setConfirmClear] = useState(false);
  const [importMsg, setImportMsg] = useState<string | null>(null);
  const importRef = useRef<HTMLInputElement | null>(null);
  const restored = useRef(false);

  useEffect(() => {
    try {
      const raw = localStorage.getItem(DRAFT_KEY);
      if (raw) {
        const d = JSON.parse(raw) as Record<string, unknown>;
        if (typeof d.idea === "string") setIdea(d.idea);
        if (typeof d.duration === "number") setDuration(d.duration);
        if (typeof d.aspect === "string") setAspect(d.aspect);
        if (typeof d.platform === "string") setPlatform(d.platform);
        if (d.result) setResult(d.result as Result);
        if (Array.isArray(d.qa)) setQa(d.qa as QA[]);
        if (d.answers) setAnswers(d.answers as Record<string, string>);
        if (d.suggestions) setSuggestions(d.suggestions as Record<string, string>);
        if (typeof d.includeTimeline === "boolean") setIncludeTimeline(d.includeTimeline);
        if (typeof d.parsedParams === "string") setParsedParams(d.parsedParams);
      }
    } catch {
      /* 草稿损坏就当没有 */
    } finally {
      restored.current = true;
    }
  }, []);

  useEffect(() => {
    if (!restored.current) return;
    try {
      localStorage.setItem(
        DRAFT_KEY,
        JSON.stringify({ idea, duration, aspect, platform, result, qa, answers, suggestions, includeTimeline, parsedParams }),
      );
    } catch {
      /* 忽略配额错误 */
    }
  }, [idea, duration, aspect, platform, result, qa, answers, suggestions, includeTimeline, parsedParams]);

  const rawUvs = (result?.uvs ?? null) as (UVS & { unknowns?: Unknown[] }) | null;
  const aUnknowns = ((rawUvs?.unknowns ?? []) as Unknown[]).filter(
    (u) => u.field && u.level === "A",
  );
  const askItems: { key: string; text: string }[] = result
    ? [
        ...result.questions.map((q, i) => ({
          key: `q${i}`,
          text: q.question ?? labelOf(q.field ?? ""),
        })),
        ...aUnknowns
          .filter(
            (u) =>
              !result.questions.some(
                (q) => q.field && u.field && q.field.split(".")[0] === u.field.split(".")[0],
              ),
          )
          .map((u) => ({
            key: `a:${u.field}`,
            text: `${labelOf(u.field as string)}：${u.reason ?? "还没确定"}`,
          })),
      ]
    : [];
  const uvs = result?.valid ? (result.uvs as UVS) : null;
  const prompt = uvs ? composePrompt(uvs, { includeTimeline }) : "";
  const board = uvs ? composeStoryboard(uvs) : [];
  const platformInfo = uvs ? PLATFORMS[uvs.meta.platform] ?? PLATFORMS.generic : null;
  const limits = limitsOf(platform);
  const aspectOptions = limits ? limits.aspectRatios : ["16:9", "9:16", "1:1", "4:3", "21:9"];
  const maxDuration = limits ? limits.maxDurationSec : 120;

  useEffect(() => {
    setEnPrompt((prev) => (prev.src === prompt ? prev : { src: prompt, text: "" }));
    setLang("zh");
  }, [prompt]);

  async function translate(text: string) {
    if (!text || translating) return;
    setTranslating(true);
    try {
      const res = await fetch("/api/translate", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text }),
      });
      const data = await res.json();
      if (!res.ok) {
        setError(data.error ?? "翻译失败");
        return;
      }
      setEnPrompt({ src: text, text: data.text as string });
    } catch (e) {
      setError(e instanceof Error ? e.message : "翻译失败");
    } finally {
      setTranslating(false);
    }
  }

  async function parseWith(text: string, history: QA[] = qa) {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch("/api/parse", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ idea: text, durationSec: duration, aspectRatio: aspect, platform, qa: history }),
      });
      const data = await res.json();
      if (!res.ok) {
        setError(data.error ?? "解析失败");
        return;
      }
      setResult(data as Result);
      setParsedParams(`${text}|${duration}|${aspect}|${platform}`);
      setAnswers({});
      const pre: Record<string, string> = {};
      const u = (data as Result).uvs as { unknowns?: Unknown[] } | undefined;
      for (const item of u?.unknowns ?? []) {
        if (item.field) pre[item.field] = formatFieldValue(item.field, getByPath(u, item.field));
      }
      setSuggestions(pre);
    } catch (e) {
      setError(e instanceof Error ? e.message : "网络错误");
    } finally {
      setLoading(false);
    }
  }

  function applyAnswers() {
    if (!result) return;
    const entries = askItems
      .map((item) => {
        const a = (answers[item.key] ?? "").trim();
        if (!a) return null;
        return { question: item.text, answer: a };
      })
      .filter(Boolean) as QA[];
    if (entries.length === 0) return;
    const next = [...qa, ...entries];
    setQa(next);
    void parseWith(idea, next);
  }

  function applySuggestions() {
    const entries = Object.entries(suggestions)
      .map(([field, value]) => ({ field, value: value.trim() }))
      .filter((x) => x.value !== "")
      .map((x) => ({ question: `${labelOf(x.field)} 请按这个描述填写`, answer: x.value }));
    if (entries.length === 0) return;
    const next = [...qa, ...entries];
    setQa(next);
    void parseWith(idea, next);
  }

  const answeredCount = askItems.filter((i) => (answers[i.key] ?? "").trim().length > 0).length;
  const unknowns = ((uvs?.unknowns ?? []) as Unknown[]).filter(
    (u) => u.field && (u.level === "B" || u.level === "C"),
  );

  function clearAll() {
    if (!confirmClear) {
      setConfirmClear(true);
      setTimeout(() => setConfirmClear(false), 3000);
      return;
    }
    setIdea("");
    setDuration(5);
    setAspect("9:16");
    setPlatform("muse");
    setResult(null);
    setQa([]);
    setAnswers({});
    setSuggestions({});
    setParsedParams("");
    setError(null);
    setEnPrompt({ src: "", text: "" });
    setLang("zh");
    setConfirmClear(false);
    try {
      localStorage.removeItem(DRAFT_KEY);
    } catch {
      /* 忽略 */
    }
  }

  async function save() {
    if (!result) return;
    await saveProject({
      id: crypto.randomUUID(),
      createdAt: Date.now(),
      idea,
      durationSec: duration,
      aspectRatio: aspect,
      platform,
      uvs: result.uvs,
      valid: result.valid,
    });
    setSaved(true);
    setTimeout(() => setSaved(false), 2000);
  }

  async function handleImport(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    const text = await file.text();
    const res = importUVS(text);
    if (!res.ok) {
      setImportMsg(res.message.split("\n")[0]);
      setError(res.message);
      return;
    }
    setResult({ uvs: res.uvs, valid: true, issues: [], questions: [], model: "导入" });
    setError(null);
    setImportMsg(res.warning ?? "已导入");
    if (res.input) {
      if (typeof res.input.idea === "string") setIdea(res.input.idea);
      if (typeof res.input.durationSec === "number") setDuration(res.input.durationSec);
      if (typeof res.input.aspectRatio === "string") setAspect(res.input.aspectRatio);
      if (typeof res.input.platform === "string") setPlatform(res.input.platform);
    }
    setTimeout(() => setImportMsg(null), 2500);
  }

  return (
    <div className="space-y-6">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">工作台</h1>
          <p className="mt-1 text-sm opacity-60">写下创意，拆成 UVS 结构。</p>
          {importMsg && <p className="mt-1 text-xs text-emerald-600">{importMsg}</p>}
        </div>
        <button
          onClick={clearAll}
          className={`shrink-0 rounded-full border px-3 py-1 text-xs transition-colors ${
            confirmClear
              ? "border-red-400 bg-red-500 text-white"
              : "border-black/15 opacity-60 dark:border-white/15"
          }`}
        >
          {confirmClear ? "再点一次清空" : "清空"}
        </button>
        <input
          ref={importRef}
          type="file"
          accept="application/json,.json"
          className="hidden"
          onChange={handleImport}
        />
        <button
          onClick={() => importRef.current?.click()}
          className="shrink-0 rounded-full border border-black/15 px-3 py-1 text-xs opacity-60 transition-colors dark:border-white/15"
          title="导入之前导出的 UVS JSON"
        >
          导入 JSON
        </button>
      </div>

      <textarea
        value={idea}
        onChange={(e) => setIdea(e.target.value)}
        rows={4}
        placeholder="例如：雨夜，一只橘猫在便利店窗后打瞌睡，镜头慢慢推近"
        className="w-full rounded-lg border border-black/10 bg-white p-3 text-sm outline-none focus:border-accent dark:border-white/10 dark:bg-white/5"
      />

      <div className="flex flex-wrap gap-3 text-sm">
        <label className="flex items-center gap-2">
          时长
          <input type="number" min={1} max={maxDuration} value={duration}
            onChange={(e) => setDuration(Number(e.target.value))}
            className="w-16 rounded border border-black/10 bg-white px-2 py-1 dark:border-white/10 dark:bg-white/5" />
          秒
          {limits && <span className="text-xs opacity-50">（上限 {limits.maxDurationSec}）</span>}
        </label>
        <label className="flex items-center gap-2">
          画幅
          <select value={aspect} onChange={(e) => setAspect(e.target.value)}
            className="rounded border border-black/10 bg-white px-2 py-1 dark:border-white/10 dark:bg-white/5">
            {aspectOptions.map((v) => <option key={v}>{v}</option>)}
          </select>
        </label>
        <label className="flex items-center gap-2">
          平台
          <select
            value={platform}
            onChange={(e) => {
              const next = e.target.value;
              setPlatform(next);
              const l = limitsOf(next);
              if (l) {
                if (!l.aspectRatios.includes(aspect)) setAspect(l.aspectRatios[0]);
                if (duration > l.maxDurationSec) setDuration(l.maxDurationSec);
              }
            }}
            className="rounded border border-black/10 bg-white px-2 py-1 dark:border-white/10 dark:bg-white/5">
            <option value="muse">Muse</option>
            <option value="generic">通用</option>
          </select>
        </label>
      </div>

      <button onClick={() => void parseWith(idea)} disabled={loading || idea.trim().length < 4}
        className="rounded-lg bg-accent px-4 py-2 text-sm font-medium text-white disabled:opacity-40">
        {loading ? "解析中…" : "解析"}
      </button>

      {qa.length > 0 && (
        <details className="rounded-lg border border-black/10 p-3 text-xs dark:border-white/10">
          <summary className="cursor-pointer opacity-70">已确认信息（{qa.length} 条，不会再问）</summary>
          <ul className="mt-2 space-y-1 opacity-80">
            {qa.map((x, i) => (
              <li key={i}><span className="opacity-60">{x.question}</span> → {x.answer}</li>
            ))}
          </ul>
          <button onClick={() => setQa([])} className="mt-2 underline opacity-60">清空</button>
        </details>
      )}

      {error && (
        <div className="rounded-lg border border-red-300 bg-red-50 p-3 text-sm text-red-700 dark:border-red-900 dark:bg-red-950 dark:text-red-300">
          {error}
        </div>
      )}

      {result && parsedParams !== `${idea}|${duration}|${aspect}|${platform}` && (
        <div className="rounded-lg border border-amber-300 bg-amber-50 p-3 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/40 dark:text-amber-300">
          参数改过了，下面还是上一次的结果。点「解析」按新参数重新生成。
        </div>
      )}

      {result && (
        <div className="space-y-4">
          <section
            className={
              askItems.length > 0
                ? "rounded-lg border border-amber-300 bg-amber-50 p-3 dark:border-amber-900 dark:bg-amber-950/40"
                : "rounded-lg border border-green-300 bg-green-50 p-3 dark:border-green-900 dark:bg-green-950/40"
            }
          >
            <h2 className="text-sm font-semibold">
              {askItems.length > 0 ? "需要你确认（A 级）" : "A 级信息已齐全"}
            </h2>

            {askItems.length > 0 ? (
              <>
                <p className="mt-1 text-xs opacity-70">直接在下面填，填完点按钮，会自动合并并重新解析。</p>
                <ul className="mt-3 space-y-3">
                  {askItems.map((item) => (
                    <li key={item.key}>
                      <div className="text-sm">{item.text}</div>
                      <input
                        value={answers[item.key] ?? ""}
                        onChange={(e) => setAnswers({ ...answers, [item.key]: e.target.value })}
                        placeholder="在这里回答…"
                        className="mt-1 w-full rounded border border-black/15 bg-white px-2 py-1.5 text-xs outline-none focus:border-accent dark:border-white/15 dark:bg-white/5"
                      />
                    </li>
                  ))}
                </ul>
                <button
                  onClick={applyAnswers}
                  disabled={loading || answeredCount === 0}
                  className="mt-3 w-full rounded-lg bg-amber-600 px-4 py-2 text-sm font-medium text-white disabled:opacity-40"
                >
                  {loading ? "重新解析中…" : `应用并重新解析（已填 ${answeredCount} 项）`}
                </button>
              </>
            ) : (
              <>
                <p className="mt-1 text-xs opacity-70">它这样理解你的创意，确认一下是不是你要的：</p>
                <dl className="mt-2 space-y-1.5 text-sm">
                  <div className="flex gap-2">
                    <dt className="w-14 shrink-0 text-xs opacity-60">主体</dt>
                    <dd>{rawUvs?.subject?.map((s) => s.description).join("；") || "—"}</dd>
                  </div>
                  <div className="flex gap-2">
                    <dt className="w-14 shrink-0 text-xs opacity-60">事件</dt>
                    <dd>{rawUvs?.action?.map((a) => a.beat).join("，") || "—"}</dd>
                  </div>
                  <div className="flex gap-2">
                    <dt className="w-14 shrink-0 text-xs opacity-60">概括</dt>
                    <dd>{rawUvs?.meta?.logline || "—"}</dd>
                  </div>
                </dl>
                <p className="mt-2 text-xs opacity-60">不对的话，改上面的创意或直接回答下面的建议，再解析一次。</p>
              </>
            )}
          </section>

          {unknowns.length > 0 && (
            <section className="rounded-lg border border-sky-300 bg-sky-50 p-3 dark:border-sky-900 dark:bg-sky-950/40">
              <h2 className="text-sm font-semibold">模型替你猜的（B / C 级，可以改）</h2>
              <p className="mt-1 text-xs opacity-70">这些是它自己填的，不是你要求的。改完点按钮写回结构。</p>
              <ul className="mt-3 space-y-3">
                {unknowns.map((u) => {
                  const field = u.field as string;
                  return (
                    <li key={field}>
                      <div className="flex items-center gap-2 text-sm">
                        <span className="rounded bg-black/10 px-1.5 py-0.5 text-xs dark:bg-white/10">{u.level}</span>
                        <span>{labelOf(field)}</span>
                      </div>
                      <input value={suggestions[field] ?? ""}
                        onChange={(e) => setSuggestions({ ...suggestions, [field]: e.target.value })}
                        placeholder="留空表示删掉这一项"
                        className="mt-1 w-full rounded border border-black/15 bg-white px-2 py-1.5 text-xs outline-none focus:border-accent dark:border-white/15 dark:bg-white/5" />
                    </li>
                  );
                })}
              </ul>
              <button onClick={applySuggestions} disabled={loading}
                className="mt-3 w-full rounded-lg bg-sky-600 px-4 py-2 text-sm font-medium text-white disabled:opacity-40">
                {loading ? "重新解析中…" : "应用这些值并重新解析"}
              </button>
            </section>
          )}

          <section className="rounded-lg border border-black/10 p-3 text-sm dark:border-white/10">
            <div className="flex items-center justify-between">
              <h2 className="font-semibold">校验</h2>
              <span className={result.valid ? "text-green-600" : result.questions.length > 0 ? "text-amber-600" : "text-red-600"}>
                {result.valid ? "通过" : askItems.length > 0 ? "待确认" : `${result.issues.length} 个问题`}
              </span>
            </div>
            {result.issues.length > 0 && (
              <ul className="mt-2 space-y-1 text-xs opacity-70">
                {result.issues.map((i, idx) => (
                  <li key={idx}><code className="rounded bg-black/5 px-1 dark:bg-white/10">{i.code}</code> {i.message}</li>
                ))}
              </ul>
            )}
          </section>

          {uvs && platformInfo && (
            <>
              <section className="rounded-lg border border-black/10 p-3 dark:border-white/10">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h2 className="text-sm font-semibold">提示词（可直接粘贴）</h2>
                  <div className="flex items-center gap-3 text-xs">
                    <label className="flex items-center gap-1 opacity-70">
                      <input type="checkbox" checked={includeTimeline} onChange={(e) => setIncludeTimeline(e.target.checked)} />
                      含分镜
                    </label>
                    <div className="flex overflow-hidden rounded-full border border-black/15 dark:border-white/15">
                      <button
                        onClick={() => setLang("zh")}
                        className={`px-2.5 py-1 ${lang === "zh" ? "bg-accent text-white" : "opacity-60"}`}
                      >
                        中文
                      </button>
                      <button
                        onClick={() => {
                          setLang("en");
                          if (lang !== "en" && enPrompt.text === "") void translate(prompt);
                        }}
                        className={`px-2.5 py-1 ${lang === "en" ? "bg-accent text-white" : "opacity-60"}`}
                      >
                        英文
                      </button>
                    </div>
                    <button
                      onClick={() => {
                        const text = lang === "en" && enPrompt.text ? enPrompt.text : prompt;
                        void navigator.clipboard.writeText(text).then(() => {
                          setCopied(true);
                          setTimeout(() => setCopied(false), 1600);
                        });
                      }}
                      className={`rounded-full px-2.5 py-1 transition-colors ${
                        copied ? "bg-green-600 text-white" : "underline opacity-70"
                      }`}
                    >
                      {copied ? "已复制 ✓" : "复制"}
                    </button>
                    <button
                      onClick={() => {
                        const name = (uvs.meta.title || "uvs").replace(/[\\/:*?"<>|\s]+/g, "-").slice(0, 40);
                        downloadText(`uvs-${name}.json`, buildExport(uvs, {
                          idea,
                          durationSec: duration,
                          aspectRatio: aspect,
                          platform,
                        }));
                      }}
                      className="underline opacity-70"
                      title="导出成 JSON，可以再导入回来"
                    >
                      导出 JSON
                    </button>
                  </div>
                </div>
                <p className="mt-2 whitespace-pre-wrap rounded bg-black/5 p-3 text-sm leading-relaxed dark:bg-white/5">
                  {lang === "zh" ? prompt : enPrompt.text || (translating ? "正在翻译…" : "点「英文」生成译文")}
                </p>
              </section>

              <section className="rounded-lg border border-black/10 p-3 dark:border-white/10">
                <div className="flex items-center justify-between">
                  <h2 className="text-sm font-semibold">分镜时间轴</h2>
                  <div className="flex items-center gap-3">
                    <button
                      onClick={() => downloadText(`storyboard-${Date.now()}.csv`, storyboardCSV(board), "text/csv")}
                      className="text-xs underline opacity-60"
                      title="带 BOM 的 CSV，Excel 直接打开不乱码"
                    >
                      导出 CSV
                    </button>
                    <a href="/glossary" className="text-xs underline opacity-60">英文术语看不懂？</a>
                  </div>
                </div>
                <div className="mt-2 overflow-x-auto">
                  <table className="w-full border-collapse text-xs">
                    <thead>
                      <tr className="text-left opacity-60">
                        <th className="border-b border-black/10 py-1 pr-2 dark:border-white/10">#</th>
                        <th className="border-b border-black/10 py-1 pr-2 dark:border-white/10">时间</th>
                        <th className="border-b border-black/10 py-1 pr-2 dark:border-white/10">画面</th>
                        <th className="border-b border-black/10 py-1 dark:border-white/10">镜头 / 声音</th>
                      </tr>
                    </thead>
                    <tbody>
                      {board.map((row) => (
                        <tr key={row.index} className="align-top">
                          <td className="border-b border-black/5 py-2 pr-2 opacity-50 dark:border-white/5">{row.index}</td>
                          <td className="whitespace-nowrap border-b border-black/5 py-2 pr-2 dark:border-white/5">{row.range}</td>
                          <td className="border-b border-black/5 py-2 pr-2 dark:border-white/5">{row.shot}</td>
                          <td className="border-b border-black/5 py-2 text-xs opacity-70 dark:border-white/5">
                            {[row.camera, row.audio].filter(Boolean).join(" · ") || "—"}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>

              <section className="rounded-lg border border-black/10 p-3 text-sm dark:border-white/10">
                <div className="flex items-baseline justify-between">
                  <h2 className="font-semibold">{platformInfo.name} · 适配说明</h2>
                  {platformInfo.updatedAt && (
                    <span className="text-xs opacity-50">实测于 {platformInfo.updatedAt}</span>
                  )}
                </div>
                <dl className="mt-2 space-y-2 text-xs">
                  {platformInfo.notes.map((n) => (
                    <div key={n.label} className="flex gap-2">
                      <dt className="w-20 shrink-0 opacity-60">{n.label}</dt>
                      <dd className={n.known ? "" : "text-amber-700 dark:text-amber-400"}>
                        {n.known ? n.value : (
                          <>
                            <span className="rounded bg-amber-100 px-1 dark:bg-amber-900/50">未知</span>{" "}
                            {n.value.replace(/^未知\s*—\s*/, "")}
                          </>
                        )}
                      </dd>
                    </div>
                  ))}
                </dl>
              </section>

              <section className="rounded-lg border border-black/10 p-3 dark:border-white/10">
                <div className="flex items-center justify-between">
                  <h2 className="text-sm font-semibold">UVS JSON</h2>
                  <button onClick={save} className={`text-xs ${saved ? "text-green-600" : "underline opacity-70"}`}>
                    {saved ? "已保存 ✓" : "保存到历史"}
                  </button>
                </div>
                <pre className="mt-2 max-h-80 overflow-auto rounded bg-black/5 p-2 text-xs dark:bg-white/5">
                  {JSON.stringify(result.uvs, null, 2)}
                </pre>
              </section>
            </>
          )}
        </div>
      )}
    </div>
  );
}
