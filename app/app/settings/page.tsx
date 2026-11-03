export const dynamic = "force-dynamic";

export default function SettingsPage() {
  const configured = Boolean(process.env.DEEPSEEK_API_KEY);
  const model = process.env.DEEPSEEK_MODEL ?? "deepseek-chat";

  return (
    <div className="space-y-5 text-sm">
      <h1 className="text-xl font-semibold">设置</h1>

      <section className="rounded-lg border border-black/10 p-4 dark:border-white/10">
        <h2 className="font-semibold">模型接口</h2>
        <dl className="mt-3 space-y-2">
          <div className="flex justify-between gap-4">
            <dt className="opacity-60">服务商</dt>
            <dd>DeepSeek</dd>
          </div>
          <div className="flex justify-between gap-4">
            <dt className="opacity-60">模型</dt>
            <dd><code className="rounded bg-black/5 px-1 dark:bg-white/10">{model}</code></dd>
          </div>
          <div className="flex justify-between gap-4">
            <dt className="opacity-60">API Key</dt>
            <dd className={configured ? "text-green-600" : "text-red-600"}>
              {configured ? "已配置" : "未配置"}
            </dd>
          </div>
        </dl>
        <p className="mt-3 text-xs opacity-60">
          Key 只从服务端环境变量 <code className="rounded bg-black/5 px-1 dark:bg-white/10">DEEPSEEK_API_KEY</code> 读取，
          不会写入前端，也不会存进浏览器。要更换就改项目根目录的 <code className="rounded bg-black/5 px-1 dark:bg-white/10">.env.local</code>，然后重启服务。
        </p>
      </section>

      <section className="rounded-lg border border-black/10 p-4 dark:border-white/10">
        <h2 className="font-semibold">平台能力</h2>
        <p className="mt-2 opacity-80">
          第一版只内置 <strong>Muse</strong> 与<strong>通用</strong>两档。平台能力未知的部分一律标注「未知」，
          不做推测——这条来自任务书的硬要求。
        </p>
      </section>

      <section className="rounded-lg border border-black/10 p-4 dark:border-white/10">
        <h2 className="font-semibold">数据</h2>
        <p className="mt-2 opacity-80">历史记录只存在这台设备的浏览器里（IndexedDB），不会上传。</p>
      </section>
    </div>
  );
}
