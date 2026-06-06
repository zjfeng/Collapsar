import puppeteer, { Browser, Page } from "puppeteer";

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
    const bodyHeight = await page.evaluate(() => document.body.scrollHeight);
    const viewportHeight = 900;
    let scrolled = 0;

    while (scrolled < bodyHeight) {
      scrolled += viewportHeight;
      await page.evaluate((s) => window.scrollTo(0, s), scrolled);
      await new Promise((r) => setTimeout(r, 300));
    }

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
 * 含懒加载触发，确保文章图片 src 已被填充
 * 超时 30 秒
 */
export async function fetchPage(url: string): Promise<FetchResult> {
  const browser = await getBrowser();
  const page = await browser.newPage();

  try {
    page.on("error", () => {});

    await page.setViewport({ width: 1280, height: 900 });
    await page.goto(url, {
      waitUntil: "networkidle2",
      timeout: 30_000,
    });

    // 滚动触发懒加载，让文章图片 src 被填充
    await triggerLazyLoad(page);
    const html = await page.content();
    const title = await page.title();

    return { html, title };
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
