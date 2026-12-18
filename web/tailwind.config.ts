import type { Config } from "tailwindcss";

const config: Config = {
  content: ["./src/**/*.{js,ts,jsx,tsx,mdx}"],
  theme: {
    extend: {
      colors: {
        canvas: "#0D0F14",
        surface: "#141821",
        surfaceAlt: "#1D2330",
        accent: "#29B6F6",
      },
    },
  },
  plugins: [],
};

export default config;
