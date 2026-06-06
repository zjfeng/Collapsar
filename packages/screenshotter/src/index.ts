import puppeteer, { Browser } from "puppeteer";
import { existsSync, mkdirSync } from "node:fs";
import { dirname } from "node:path";

let browser: Browser | null = null;

async function getBrowser(): Promise<Browser> {
  if (!browser || !browser.connected) {
    browser = await puppeteer.launch({
      headless: true,
      args: ["--no-sandbox", "--disable-setuid-sandbox"],
    });
  }
  return browser;
}

export interface FetchResult {
  html: string;
  title: string;
}

/**
 * 打开页面并获取 HTML 内容和标题
 * 超时 30 秒
 */
export async function fetchPage(url: string): Promise<FetchResult> {
  const browser = await getBrowser();
  const page = await browser.newPage();

  try {
    page.on("error", () => {}); // 静默处理页面崩溃

    await page.setViewport({ width: 1280, height: 900 });
    await page.goto(url, {
      waitUntil: "networkidle2",
      timeout: 30_000,
    });

    const html = await page.content();
    const title = await page.title();

    return { html, title };
  } finally {
    await page.close();
  }
}

/**
 * 截取页面首屏截图，保存到指定路径
 * 返回保存的绝对路径，失败返回 null
 */
export async function takeScreenshot(
  url: string,
  outputPath: string,
): Promise<string | null> {
  const browser = await getBrowser();
  const page = await browser.newPage();

  try {
    page.on("error", () => {}); // 静默处理页面崩溃

    await page.setViewport({ width: 1280, height: 900 });
    await page.goto(url, {
      waitUntil: "networkidle2",
      timeout: 30_000,
    });

    // 确保输出目录存在
    const dir = dirname(outputPath);
    if (!existsSync(dir)) {
      mkdirSync(dir, { recursive: true });
    }

    await page.screenshot({
      path: outputPath,
      type: "png",
      fullPage: false, // 仅首屏
    });

    return outputPath;
  } catch {
    return null;
  } finally {
    await page.close();
  }
}

/**
 * 关闭 browser 实例，一般在进程退出时调用
 */
export async function closeBrowser(): Promise<void> {
  if (browser) {
    await browser.close();
    browser = null;
  }
}
