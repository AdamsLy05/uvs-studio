import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "UVS Studio",
    short_name: "UVS",
    description: "把创意整理成结构化视频规范与提示词",
    start_url: "/",
    display: "standalone",
    background_color: "#faf9f7",
    theme_color: "#221d29",
    icons: [
      { src: "/icon-192.png", sizes: "192x192", type: "image/png" },
      { src: "/icon-512.png", sizes: "512x512", type: "image/png" },
      { src: "/icon-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
  };
}
