import { writeFileSync, mkdirSync, existsSync } from "node:fs";
import { join, dirname } from "node:path";
import type { CollapsarConfig, Frontmatter, MediaType } from "@collapsar/shared";
import {
  sanitizeFilename,
  formatTimestampFile,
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

  // 用户字段
  lines.push(`title: "${fm.title.replace(/"/g, '\\"')}"`);
  lines.push(`type: ${fm.type}`);
  lines.push(`aliases: [${fm.aliases.map((a) => `"${a}"`).join(", ")}]`);
  lines.push(`created: ${fm.created}`);
  lines.push(`updated: ${fm.updated}`);
  lines.push(`sources: [${fm.sources.map((s) => `"${s}"`).join(", ")}]`);
  lines.push(`tags: [${fm.tags.join(", ")}]`);

  // 剪藏补充字段
  lines.push(`media: ${fm.media}`);
  lines.push(`domain: ${fm.domain}`);
  if (fm.screenshot) {
    lines.push(`screenshot: ${fm.screenshot}`);
  }

  lines.push("---");
  return lines.join("\n");
}

/**
 * 组装完整的 Markdown 文档
 */
export function buildMarkdown(
  title: string,
  source: string,
  domain: string,
  markdown: string,
  screenshotRelPath: string | null,
  media: MediaType,
): string {
  const nowISO = formatTimestampISO();
  const domainTag = domain !== "unknown" ? domain : "";

  const fm: Frontmatter = {
    title,
    type: "",           // 用户自行维护，Collapsar 不写入
    aliases: [],
    created: nowISO,
    updated: nowISO,
    sources: [source],
    tags: domainTag ? ["clippings", domainTag] : ["clippings"],
    media,
    domain,
    screenshot: screenshotRelPath,
  };

  const parts: string[] = [];
  parts.push(buildFrontmatter(fm));
  parts.push("");

  // 截图
  if (screenshotRelPath) {
    parts.push(`![[${screenshotRelPath}]]`);
    parts.push("");
  }

  // 元信息引用块
  parts.push(`> 原文：[${title}](${source})`);
  parts.push(`> 收藏时间：${new Date().toLocaleString("zh-CN")}`);
  parts.push("");

  // 正文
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

/**
 * 获取截图相对于 Vault 收件箱的路径
 * 用于 Obsidian Wiki 链接 ![[assets/xxx.png]]
 */
export function getScreenshotRelPath(
  timestampFile: string,
  config: CollapsarConfig,
): string {
  const assetsConfig = config.vault.assets; // e.g. "收件箱/assets"
  const assetsDirName = assetsConfig.split("/").pop() || "assets";
  return `${assetsDirName}/${timestampFile}.png`;
}

/**
 * 获取截图绝对路径
 */
export function getScreenshotAbsPath(
  timestampFile: string,
  config: CollapsarConfig,
): string {
  return join(config.vault.path, config.vault.assets, `${timestampFile}.png`);
}
