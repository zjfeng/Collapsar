import { writeFileSync, mkdirSync, existsSync } from "node:fs";
import { join } from "node:path";
import type { CollapsarConfig, Frontmatter, MediaType } from "@collapsar/shared";
import { sanitizeFilename, formatTimestampISO } from "@collapsar/shared";

/**
 * 根据 media 类型获取收件箱子目录
 */
export function getInboxSubfolder(media: MediaType): string {
  if (media === "image") return "截图";
  return "clipper";  // article / note / video
}

/**
 * 生成文件名（不含扩展名）
 */
export function buildFilename(timestampFile: string, title: string): string {
  const safe = sanitizeFilename(title);
  return `${timestampFile}-${safe}`;
}

function buildFrontmatter(fm: Frontmatter): string {
  const lines: string[] = ["---"];

  lines.push(`title: "${fm.title.replace(/"/g, '\\"')}"`);
  lines.push(`type: ${fm.type}`);
  lines.push(`aliases: [${fm.aliases.map((a) => `"${a}"`).join(", ")}]`);
  lines.push(`created: ${fm.created}`);
  lines.push(`updated: ${fm.updated}`);
  lines.push(`sources: [${fm.sources.map((s) => `"${s}"`).join(", ")}]`);
  lines.push(`tags: [${fm.tags.join(", ")}]`);
  lines.push(`ingested: false`);
  lines.push(`media: ${fm.media}`);
  lines.push(`domain: ${fm.domain}`);

  lines.push("---");
  return lines.join("\n");
}

export function buildMarkdown(
  title: string,
  source: string,
  domain: string,
  markdown: string,
  media: MediaType,
): string {
  const nowISO = formatTimestampISO();
  const domainTag = domain !== "unknown" ? domain : "";

  const fm: Frontmatter = {
    title,
    type: "来源",
    aliases: [],
    created: nowISO,
    updated: nowISO,
    sources: [source],
    tags: domainTag ? ["clippings", domainTag] : ["clippings"],
    media,
    domain,
    screenshot: null,
  };

  const parts: string[] = [];
  parts.push(buildFrontmatter(fm));
  parts.push("");

  parts.push(`> 原文：[${title}](${source})`);
  parts.push(`> 收藏时间：${new Date().toLocaleString("zh-CN")}`);
  parts.push("");

  parts.push(markdown);

  return parts.join("\n");
}

export function writeToVault(
  markdown: string,
  filename: string,
  config: CollapsarConfig,
  subfolder?: string,
): string {
  let targetPath = join(config.vault.path, config.vault.inbox);
  if (subfolder) {
    targetPath = join(targetPath, subfolder);
  }

  if (!existsSync(targetPath)) {
    mkdirSync(targetPath, { recursive: true });
  }

  const filePath = join(targetPath, `${filename}.md`);
  writeFileSync(filePath, markdown, "utf-8");
  return filePath;
}
