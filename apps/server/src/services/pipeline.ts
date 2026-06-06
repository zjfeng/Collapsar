import type { CollapsarConfig } from "@collapsar/shared";
import { detectMediaType, parseDomain, formatTimestampFile } from "@collapsar/shared";
import { extractContent } from "@collapsar/extractor";
import { fetchPage } from "@collapsar/screenshotter";
import {
  buildMarkdown,
  writeToVault,
  buildFilename,
  getInboxSubfolder,
} from "./writer.js";

export interface PipelineInput {
  url: string;
  title?: string;
}

export interface PipelineOutput {
  filename: string;
  markdownPath: string;
}

/**
 * 完整的剪藏流水线：
 * 1. Puppeteer 抓取页面（含懒加载触发，确保文章图片 src 被填充）
 * 2. Readability 提取正文（文章内图片由 turndown 转为 Markdown）
 * 3. 组装 Markdown（含 frontmatter + 元信息）
 * 4. 写入 Vault
 */
export async function runPipeline(
  input: PipelineInput,
  config: CollapsarConfig,
): Promise<PipelineOutput> {
  const media = detectMediaType(input.url);
  const domain = parseDomain(input.url);
  const timestampFile = formatTimestampFile();

  let pageTitle = input.title ?? "";
  let markdown = "";

  if (media === "article") {
    try {
      const { html, title: fetchedTitle } = await fetchPage(input.url);
      pageTitle = input.title || fetchedTitle || domain;
      const extracted = extractContent(html, input.url);
      markdown = extracted.markdown;

      if (extracted.title && !input.title) {
        pageTitle = extracted.title;
      }
    } catch {
      pageTitle = input.title || domain;
      markdown = `> 无法提取正文`;
    }
  } else {
    pageTitle = input.title || `${media}: ${input.url}`;
    markdown = `> 类型：${media}\n> 链接：[${input.url}](${input.url})`;
  }

  const md = buildMarkdown(pageTitle, input.url, domain, markdown, media);

  const filename = buildFilename(timestampFile, pageTitle);
  const subfolder = getInboxSubfolder(media);
  const markdownPath = writeToVault(md, filename, config, subfolder);

  return { filename, markdownPath };
}
