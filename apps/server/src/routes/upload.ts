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
    const filename = `${timestampFile}-${randomUUID().slice(0, 8)}${ext}`;

    // 保存图片
    const assetsPath = join(config.vault.path, config.vault.assets);
    if (!existsSync(assetsPath)) {
      mkdirSync(assetsPath, { recursive: true });
    }
    const filePath = join(assetsPath, filename);
    await pipeline(data.file, createWriteStream(filePath));

    // 生成 Markdown 笔记
    const nowISO = formatTimestampISO();
    const assetsDirName = config.vault.assets.split("/").pop() || "assets";
    const relPath = `${assetsDirName}/${filename}`;
    const title = data.filename.replace(ext, "");

    const markdown = [
      "---",
      `title: "${title}"`,
      "type: ",
      "aliases: []",
      `created: ${nowISO}`,
      `updated: ${nowISO}`,
      `sources: []`,
      `tags: [clippings, screenshot]`,
      `media: image`,
      `domain: local`,
      `screenshot: ${relPath}`,
      "---",
      "",
      `![[${relPath}]]`,
      "",
      `> 收藏时间：${new Date().toLocaleString("zh-CN")}`,
      `> 来源：手机截图`,
    ].join("\n");

    const inboxPath = join(config.vault.path, config.vault.inbox);
    if (!existsSync(inboxPath)) {
      mkdirSync(inboxPath, { recursive: true });
    }
    const mdPath = join(inboxPath, `${timestampFile}-${title.slice(0, 30)}.md`);
    writeFileSync(mdPath, markdown, "utf-8");

    return reply.status(200).send({ status: "saved", filename });
  });
}
