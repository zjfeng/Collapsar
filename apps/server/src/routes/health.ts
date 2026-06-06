import type { FastifyInstance } from "fastify";
import { existsSync } from "node:fs";
import { loadConfig } from "@collapsar/shared";

export async function healthRoute(app: FastifyInstance): Promise<void> {
  app.get("/api/health", async (_request, _reply) => {
    let vaultStatus = "disconnected";
    try {
      const config = loadConfig();
      vaultStatus = existsSync(config.vault.path) ? "connected" : "disconnected";
    } catch {
      vaultStatus = "no config";
    }

    return { status: "ok", vault: vaultStatus };
  });
}
