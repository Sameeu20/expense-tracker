import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "standalone",
  transpilePackages: ["@expense-tracker/api-client"],
};

export default nextConfig;
