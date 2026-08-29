import Fastify from "fastify";
import multipart from "@fastify/multipart";
import { existsSync, mkdirSync } from "node:fs";
import { join } from "node:path";
import { networkInterfaces } from "node:os";
import { loadConfig } from "@collapsar/shared";
import { closeBrowser } from "@collapsar/screenshotter";
import { healthRoute } from "./routes/health.js";
import { clipRoute } from "./routes/clip.js";
import { uploadRoute } from "./routes/upload.js";
import { updateRoute } from "./routes/update.js";
import { noteRoute } from "./routes/note.js";

function getLanIp(): string | null {
  const nets = networkInterfaces();
  for (const [, addrs] of Object.entries(nets)) {
    if (!addrs) continue;
    for (const addr of addrs) {
      if (addr.family === "IPv4" && !addr.internal) {
        return addr.address;
      }
    }
  }
  return null;
}

const config = loadConfig();

// 验证 Vault 路径存在
if (!existsSync(config.vault.path)) {
  console.error(`Vault 路径不存在: ${config.vault.path}`);
  process.exit(1);
}

// 确保收件箱和 assets 目录存在
const inboxPath = join(config.vault.path, config.vault.inbox);
const assetsPath = join(config.vault.path, config.vault.assets);
if (!existsSync(inboxPath)) mkdirSync(inboxPath, { recursive: true });
if (!existsSync(assetsPath)) mkdirSync(assetsPath, { recursive: true });

const app = Fastify({
  logger: true,
});

// 全局错误处理
app.setErrorHandler((error, _request, reply) => {
  app.log.error(error);
  reply.status(500).send({
    status: "error",
    message: "内部服务器错误",
  });
});

// 注册 multipart 插件（用于图片上传）
await app.register(multipart, { limits: { fileSize: 10 * 1024 * 1024 } });

// 注册路由
await app.register(healthRoute);
await app.register(clipRoute, { config });
await app.register(uploadRoute, { config });
await app.register(updateRoute);
await app.register(noteRoute);

// 优雅退出
process.on("SIGINT", async () => {
  await closeBrowser();
  await app.close();
  process.exit(0);
});

process.on("SIGTERM", async () => {
  await closeBrowser();
  await app.close();
  process.exit(0);
});

// 防止 Puppeteer 清理错误导致进程崩溃
process.on("unhandledRejection", (reason) => {
  app.log.error({ err: reason }, "Unhandled rejection");
});

try {
  await app.listen({ port: config.server.port, host: "0.0.0.0" });
  const lanIp = getLanIp();
  console.log(`Collapsar server running on http://localhost:${config.server.port}`);
  if (lanIp) {
    console.log(`  LAN access: http://${lanIp}:${config.server.port}`);
  }
} catch (err) {
  app.log.error(err);
  await closeBrowser();
  process.exit(1);
}
