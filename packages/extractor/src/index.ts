import { JSDOM } from "jsdom";
import { Readability } from "@mozilla/readability";
import TurndownService from "turndown";

const turndown = new TurndownService({
  headingStyle: "atx",
  codeBlockStyle: "fenced",
  emDelimiter: "*",
});

export interface ExtractedContent {
  title: string;
  markdown: string;
}

/**
 * 从 HTML 字符串提取正文内容
 */
export function extractContent(html: string, url: string): ExtractedContent {
  const dom = new JSDOM(html, { url });
  const reader = new Readability(dom.window.document);
  const article = reader.parse();

  if (!article) {
    return {
      title: dom.window.document.title || new URL(url).hostname,
      markdown: `> 无法提取正文\n\n> 原文：[${new URL(url).hostname}](${url})`,
    };
  }

  const markdown = turndown.turndown(article.content);

  return {
    title: article.title || dom.window.document.title || new URL(url).hostname,
    markdown,
  };
}

/**
 * 从 HTML 中提取页面标题
 */
export function extractTitle(html: string): string | null {
  const dom = new JSDOM(html);
  const title = dom.window.document.title;
  return title || null;
}
