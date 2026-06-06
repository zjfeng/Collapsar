import { writeFileSync, mkdirSync, existsSync } from "node:fs";
import { join } from "node:path";
import type { CollapsarConfig, Frontmatter, MediaType } from "@collapsar/shared";
import {
  sanitizeFilename,
  formatTimestampISO,
} from "@collapsar/shared";

/**
 * 生成文件名（不含扩展名）
 */
export function buildFilename(timestampFile: string, title: string): string {
  const safe = sanitizeFilename(title);
  return `${timestampFile}-${safe}`;
}

/**
 * 组装 YAML frontmatter 字符串
 */
function buildFrontmatter(fm: Frontmatter): string {
  const lines: string[] = ["---"];

  lines.push(`title: "${fm.title.replace(/"/g, '\\"')}"`);
  lines.push(`type: ${fm.type}`);
  lines.push(`aliases: [${fm.aliases.map((a) => `"${a}"`).join(", ")}]`);
  lines.push(`created: ${fm.created}`);
  lines.push(`updated: ${fm.updated}`);
  lines.push(`sources: [${fm.sources.map((s) => `"${s}"`).join(", ")}]`);
  lines.push(`tags: [${fm.tags.join(", ")}]`);

  lines.push(`media: ${fm.media}`);
  lines.push(`domain: ${fm.domain}`);

  lines.push("---");
  return lines.join("\n");
}

/**
 * 组装完整的 Markdown 文档
 * 文章内图片由 turndown 转为 ![](url) 嵌入正文，不需要额外处理
 */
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
    type: "",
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

/**
 * 将 Markdown 写入 Vault 收件箱
 */
export function writeToVault(
  markdown: string,
  filename: string,
  config: CollapsarConfig,
): string {
  const inboxPath = join(config.vault.path, config.vault.inbox);

  if (!existsSync(inboxPath)) {
    mkdirSync(inboxPath, { recursive: true });
  }

  const filePath = join(inboxPath, `${filename}.md`);
  writeFileSync(filePath, markdown, "utf-8");
  return filePath;
}
