import type { Metadata, Viewport } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "UVS Studio",
  description: "把创意整理成结构化视频规范与提示词",
  manifest: "/manifest.webmanifest",
  applicationName: "UVS Studio",
};

export const viewport: Viewport = {
  themeColor: "#221d29",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="zh-CN">
      <body className="min-h-screen antialiased">
        <header className="border-b border-black/5 dark:border-white/10">
          <nav className="mx-auto flex max-w-3xl gap-5 px-4 py-3 text-sm">
            <a href="/" className="font-semibold">工作台</a>
            <a href="/history" className="opacity-70 hover:opacity-100">历史</a>
            <a href="/glossary" className="opacity-70 hover:opacity-100">术语</a>
            <a href="/settings" className="opacity-70 hover:opacity-100">设置</a>
          </nav>
        </header>
        <main className="mx-auto max-w-3xl px-4 py-6">{children}</main>
      </body>
    </html>
  );
}
