import type { FastifyInstance } from "fastify";
import { appendFileSync, existsSync, mkdirSync, writeFileSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";

const NOTES_DIR = join(homedir(), "collapsar", "notes");
const NOTE_FILE = "快速笔记.md";

export async function noteRoute(app: FastifyInstance): Promise<void> {
  app.post("/api/note", async (request, reply) => {
    const { text } = request.body as { text?: string };

    if (!text || typeof text !== "string" || !text.trim()) {
      return reply.status(400).send({ status: "error", message: "text 是必填项" });
    }

    if (!existsSync(NOTES_DIR)) {
      mkdirSync(NOTES_DIR, { recursive: true });
    }

    const filePath = join(NOTES_DIR, NOTE_FILE);
    const now = new Date().toLocaleString("zh-CN");
    const entry = ["", "---", "", `> ${now}`, "", text.trim()].join("\n");

    if (!existsSync(filePath)) {
      const header = [
        "---",
        "title: \"快速笔记\"",
        "type: ",
        "aliases: []",
        "tags: [notes]",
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
