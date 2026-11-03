import { GLOSSARY } from "@/lib/glossary";

export const metadata = { title: "术语 · UVS Studio" };

export default function GlossaryPage() {
  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-xl font-semibold">术语表</h1>
        <p className="mt-1 text-sm opacity-60">
          这些英文是视频拍摄里的通用说法，写提示词时用英文更准。这里每个词都给了中文和一句人话解释。
        </p>
      </div>

      {GLOSSARY.map((group) => (
        <section key={group.title}>
          <h2 className="text-base font-semibold">{group.title}</h2>
          <p className="mt-1 text-xs opacity-60">{group.hint}</p>
          <ul className="mt-3 space-y-2">
            {group.terms.map((t) => (
              <li key={t.en} className="rounded-lg border border-black/10 p-3 dark:border-white/10">
                <div className="flex flex-wrap items-baseline gap-2">
                  <code className="rounded bg-black/5 px-1.5 py-0.5 text-xs dark:bg-white/10">{t.en}</code>
                  <span className="text-sm font-medium">{t.zh}</span>
                </div>
                <p className="mt-1 text-xs opacity-70">{t.desc}</p>
              </li>
            ))}
          </ul>
        </section>
      ))}
    </div>
  );
}
