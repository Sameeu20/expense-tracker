import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  output: "standalone",
  transpilePackages: ["@expense-tracker/api-client"],
  // Statement PDFs go through a server action, up to 15 MB.
  experimental: { serverActions: { bodySizeLimit: "16mb" } },
};

export default nextConfig;
