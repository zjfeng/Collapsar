import type { FastifyInstance, FastifyPluginOptions } from "fastify";
import type { CollapsarConfig } from "@collapsar/shared";
import { formatTimestampFile, formatTimestampISO } from "@collapsar/shared";
import { writeFileSync, mkdirSync, existsSync } from "node:fs";
import { join, extname } from "node:path";
import { pipeline } from "node:stream/promises";
import { createWriteStream } from "node:fs";
import { randomUUID } from "node:crypto";

interface UploadRouteOptions extends FastifyPluginOptions {
  config: CollapsarConfig;
}

export async function uploadRoute(
  app: FastifyInstance,
  opts: UploadRouteOptions,
): Promise<void> {
  const { config } = opts;

  app.post("/api/upload", async (request, reply) => {
    const data = await request.file();
    if (!data) {
      return reply.status(400).send({ status: "error", message: "没有上传文件" });
    }

    const ext = extname(data.filename) || ".png";
    const timestampFile = formatTimestampFile();
    const imgFilename = `${timestampFile}-${randomUUID().slice(0, 8)}${ext}`;

    // 截图 → 收件箱/截图/
    const targetDir = join(config.vault.path, config.vault.inbox, "截图");
    if (!existsSync(targetDir)) {
      mkdirSync(targetDir, { recursive: true });
    }

    const imgPath = join(targetDir, imgFilename);
    await pipeline(data.file, createWriteStream(imgPath));

    // 生成 Markdown
    const nowISO = formatTimestampISO();
    const title = data.filename.replace(ext, "");

    const markdown = [
      "---",
      `title: "${title}"`,
      "type: 来源",
      "aliases: []",
      `created: ${nowISO}`,
      `updated: ${nowISO}`,
      "sources: []",
      "tags: [clippings, screenshot]",
      "ingested: false",
      "media: image",
      "domain: local",
      "---",
      "",
      `![[${imgFilename}]]`,
      "",
      `> 收藏时间：${new Date().toLocaleString("zh-CN")}`,
      `> 来源：手机截图`,
    ].join("\n");

    const safeTitle = title.replace(/[<>:"/\\|?*]/g, "").slice(0, 30);
    const mdPath = join(targetDir, `${timestampFile}-${safeTitle}.md`);
    writeFileSync(mdPath, markdown, "utf-8");

    return reply.status(200).send({ status: "saved", filename: imgFilename });
  });
}
