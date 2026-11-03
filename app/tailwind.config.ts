import type { Config } from "tailwindcss";

export default {
  content: ["./app/**/*.{ts,tsx}", "./components/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#1f1f1f",
        paper: "#faf9f7",
        accent: "#b8561a",
      },
    },
  },
  plugins: [],
} satisfies Config;
