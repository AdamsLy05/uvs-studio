"use client";

import { useEffect, useState } from "react";
import { DRAFT_KEY, listProjects, deleteProject, type Project } from "@/lib/store";

export default function HistoryPage() {
  const [items, setItems] = useState<Project[]>([]);
  const [openId, setOpenId] = useState<string | null>(null);

  async function refresh() {
    setItems(await listProjects());
  }

  useEffect(() => {
    void refresh();
  }, []);

  function resume(p: Project) {
    const draft = {
      idea: p.idea,
      duration: p.durationSec,
      aspect: p.aspectRatio,
      platform: p.platform,
      result: { uvs: p.uvs, valid: p.valid, issues: [], questions: [], model: "" },
      qa: [],
      answers: {},
      suggestions: {},
      includeTimeline: true,
      parsedParams: `${p.idea}|${p.durationSec}|${p.aspectRatio}|${p.platform}`,
    };
    localStorage.setItem(DRAFT_KEY, JSON.stringify(draft));
    window.location.href = "/";
  }

  async function remove(id: string) {
    if (!confirm("删除这条记录？")) return;
    await deleteProject(id);
    await refresh();
  }

  return (
    <div className="space-y-5">
      <h1 className="text-xl font-semibold">历史</h1>
      {items.length === 0 && (
        <p className="text-sm opacity-60">还没有记录。去工作台解析一条创意试试。</p>
      )}
      <ul className="space-y-3">
        {items.map((p) => (
          <li key={p.id} className="rounded-lg border border-black/10 p-3 text-sm dark:border-white/10">
            <div className="flex items-start justify-between gap-3">
              <button className="text-left" onClick={() => setOpenId(openId === p.id ? null : p.id)}>
                <div className="font-medium">{p.idea.slice(0, 40) || "（无标题）"}</div>
                <div className="mt-1 text-xs opacity-60">
                  {new Date(p.createdAt).toLocaleString("zh-CN")} · {p.durationSec}s · {p.aspectRatio}
                  {p.valid ? "" : " · 未通过校验"}
                </div>
              </button>
              <div className="flex shrink-0 flex-col items-end gap-2">
                <button onClick={() => resume(p)} className="text-xs text-accent">接着改</button>
                <button onClick={() => remove(p.id)} className="text-xs text-red-600">删除</button>
              </div>
            </div>
            {openId === p.id && (
              <pre className="mt-3 max-h-64 overflow-auto rounded bg-black/5 p-2 text-xs dark:bg-white/5">
                {JSON.stringify(p.uvs, null, 2)}
              </pre>
            )}
          </li>
        ))}
      </ul>
    </div>
  );
}
