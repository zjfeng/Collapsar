import type { CollapsarConfig } from "@collapsar/shared";
import { detectMediaType, parseDomain, formatTimestampFile } from "@collapsar/shared";
import { extractContent } from "@collapsar/extractor";
import { fetchPage, takeScreenshot } from "@collapsar/screenshotter";
import {
  buildMarkdown,
  writeToVault,
  buildFilename,
  getScreenshotRelPath,
  getScreenshotAbsPath,
} from "./writer.js";

export interface PipelineInput {
  url: string;
  title?: string;
}

export interface PipelineOutput {
  filename: string;
  markdownPath: string;
  screenshotPath: string | null;
}

/**
 * 完整的剪藏流水线：
 * 1. Puppeteer 抓取页面
 * 2. Readability 提取正文
 * 3. 截取首屏
 * 4. 组装 Markdown
 * 5. 写入 Vault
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
  let screenshotRel: string | null = null;

  // 仅对 article 类型抓取全文，image/video 直接保存元信息
  if (media === "article") {
    try {
      const { html, title: fetchedTitle } = await fetchPage(input.url);
      pageTitle = input.title || fetchedTitle || domain;
      const extracted = extractContent(html, input.url);
      markdown = extracted.markdown;

      // 如果 extractContent 返回了更准确的标题，使用它
      if (extracted.title && !input.title) {
        pageTitle = extracted.title;
      }

      // 截取首屏
      try {
        const screenshotAbs = getScreenshotAbsPath(timestampFile, config);
        const result = await takeScreenshot(input.url, screenshotAbs);
        if (result) {
          screenshotRel = getScreenshotRelPath(timestampFile, config);
        }
      } catch {
        // 截图失败不影响正文保存
      }
    } catch {
      // 抓取失败时仅保存链接信息
      pageTitle = input.title || domain;
      markdown = `> 无法提取正文`;
    }
  } else {
    // image 或 video 类型，不抓取，仅保存元信息和链接
    pageTitle = input.title || `${media}: ${input.url}`;
    markdown = `> 类型：${media}\n> 链接：[${input.url}](${input.url})`;
  }

  // 组装 Markdown
  const md = buildMarkdown(
    pageTitle,
    input.url,
    domain,
    markdown,
    screenshotRel,
    media,
  );

  // 写入 Vault
  const filename = buildFilename(timestampFile, pageTitle);
  const markdownPath = writeToVault(md, filename, config);

  return {
    filename,
    markdownPath,
    screenshotPath: screenshotRel,
  };
}
