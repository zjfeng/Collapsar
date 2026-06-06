import type { FastifyInstance, FastifyPluginOptions } from "fastify";
import type { CollapsarConfig } from "@collapsar/shared";
import { formatTimestampFile, formatTimestampISO } from "@collapsar/shared";
import { writeFileSync, mkdirSync, existsSync } from "node:fs";
import { join } from "node:path";

interface NoteRouteOptions extends FastifyPluginOptions {
  config: CollapsarConfig;
}

export async function noteRoute(
  app: FastifyInstance,
  opts: NoteRouteOptions,
): Promise<void> {
  const { config } = opts;

  app.post("/api/note", async (request, reply) => {
    const { text, title } = request.body as { text?: string; title?: string };

    if (!text || typeof text !== "string" || !text.trim()) {
      return reply.status(400).send({ status: "error", message: "text 是必填项" });
    }

    const nowISO = formatTimestampISO();
    const timestampFile = formatTimestampFile();
    const noteTitle = title?.trim() || text.trim().slice(0, 30);

    const markdown = [
      "---",
      `title: "${noteTitle.replace(/"/g, '\\"')}"`,
      "type: ",
      "aliases: []",
      `created: ${nowISO}`,
      `updated: ${nowISO}`,
      "sources: []",
      "tags: [clippings, note]",
      "media: note",
      "domain: local",
      "---",
      "",
      text.trim(),
      "",
      `> 收藏时间：${new Date().toLocaleString("zh-CN")}`,
    ].join("\n");

    const inboxPath = join(config.vault.path, config.vault.inbox);
    if (!existsSync(inboxPath)) {
      mkdirSync(inboxPath, { recursive: true });
    }

    const safeName = noteTitle.replace(/[<>:"/\\|?*]/g, "").slice(0, 40);
    const filename = `${timestampFile}-${safeName}.md`;
    const filePath = join(inboxPath, filename);
    writeFileSync(filePath, markdown, "utf-8");

    return reply.status(200).send({ status: "saved", filename });
  });
}
