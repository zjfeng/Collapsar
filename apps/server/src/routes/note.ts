import type { FastifyInstance, FastifyPluginOptions } from "fastify";
import type { CollapsarConfig } from "@collapsar/shared";
import { appendFileSync, existsSync, mkdirSync, writeFileSync } from "node:fs";
import { join } from "node:path";

interface NoteRouteOptions extends FastifyPluginOptions {
  config: CollapsarConfig;
}

const NOTE_FILE = "快速笔记.md";

export async function noteRoute(
  app: FastifyInstance,
  opts: NoteRouteOptions,
): Promise<void> {
  const { config } = opts;

  app.post("/api/note", async (request, reply) => {
    const { text } = request.body as { text?: string };

    if (!text || typeof text !== "string" || !text.trim()) {
      return reply.status(400).send({ status: "error", message: "text 是必填项" });
    }

    const inboxPath = join(config.vault.path, config.vault.inbox);
    if (!existsSync(inboxPath)) {
      mkdirSync(inboxPath, { recursive: true });
    }

    const filePath = join(inboxPath, NOTE_FILE);
    const now = new Date().toLocaleString("zh-CN");
    const entry = [
      "",
      "---",
      "",
      `> ${now}`,
      "",
      text.trim(),
    ].join("\n");

    if (!existsSync(filePath)) {
      // 新建文件，带 frontmatter
      const header = [
        "---",
        "title: \"快速笔记\"",
        "type: ",
        "aliases: []",
        "tags: [clippings, note]",
        "---",
        "",
        "# 快速笔记",
      ].join("\n");
      writeFileSync(filePath, header + entry, "utf-8");
    } else {
      appendFileSync(filePath, entry, "utf-8");
    }

    return reply.status(200).send({ status: "saved" });
  });
}
