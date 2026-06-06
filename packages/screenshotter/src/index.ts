import puppeteer, { Browser, Page } from "puppeteer";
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

/**
 * 滚动页面触发懒加载图片，然后回到顶部
 */
async function triggerLazyLoad(page: Page): Promise<void> {
  try {
    // 获取页面总高度
    const bodyHeight = await page.evaluate(() => document.body.scrollHeight);
    const viewportHeight = 900;
    let scrolled = 0;

    // 逐步滚动到底部
    while (scrolled < bodyHeight) {
      scrolled += viewportHeight;
      await page.evaluate((s) => window.scrollTo(0, s), scrolled);
      await new Promise((r) => setTimeout(r, 300)); // 等图片加载
    }

    // 滚回顶部
    await page.evaluate(() => window.scrollTo(0, 0));
    await new Promise((r) => setTimeout(r, 500));
  } catch {
    // 滚动失败不影响主流程
  }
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

    // 触发懒加载后重新获取 HTML（图片 src 已被填充）
    await triggerLazyLoad(page);
    const html = await page.content();
    const title = await page.title();

    return { html, title };
  } finally {
    await page.close();
  }
}

/**
 * 截取页面全尺寸截图，保存到指定路径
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

    // 触发所有懒加载
    await triggerLazyLoad(page);

    // 确保输出目录存在
    const dir = dirname(outputPath);
    if (!existsSync(dir)) {
      mkdirSync(dir, { recursive: true });
    }

    await page.screenshot({
      path: outputPath,
      type: "png",
      fullPage: true, // 全页截图，包含所有懒加载后的图片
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
