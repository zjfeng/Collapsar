import type { FastifyInstance } from "fastify";
import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";

const APK_PATH = join(import.meta.dirname, "..", "..", "..", "..", "android", "app", "build", "outputs", "apk", "debug", "app-debug.apk");

export async function updateRoute(app: FastifyInstance): Promise<void> {
  // 版本信息
  app.get("/api/update", async (_request, _reply) => {
    const versionCode = 3; // 手动递增
    const versionName = "1.3.0";
    const apkExists = existsSync(APK_PATH);

    return {
      versionCode,
      versionName,
      apkUrl: apkExists ? "/api/update/download" : null,
      apkSize: apkExists ? readFileSync(APK_PATH).length : 0,
    };
  });

  // APK 下载
  app.get("/api/update/download", async (_request, reply) => {
    if (!existsSync(APK_PATH)) {
      return reply.status(404).send({ error: "APK not found" });
    }
    const apk = readFileSync(APK_PATH);
    reply.header("Content-Type", "application/vnd.android.package-archive");
    reply.header("Content-Disposition", "attachment; filename=collapsar.apk");
    return reply.send(apk);
  });
}
