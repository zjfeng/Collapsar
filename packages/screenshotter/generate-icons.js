#!/usr/bin/env node
/**
 * 读取 SVG 文件，用 data URI 嵌入 HTML img 标签，Puppeteer 截图生成各密度 PNG
 */
import puppeteer from "puppeteer";
import { mkdirSync, writeFileSync, existsSync, readFileSync } from "node:fs";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = dirname(fileURLToPath(import.meta.url));
const PROJECT = join(__dirname, "..", "..");
const RES = join(PROJECT, "android", "app", "src", "main", "res");

const SIZES = [
  [48, "mipmap-mdpi"],
  [72, "mipmap-hdpi"],
  [96, "mipmap-xhdpi"],
  [144, "mipmap-xxhdpi"],
  [192, "mipmap-xxxhdpi"],
];

// 读取 SVG 内容并编码为 data URI
const svgContent = readFileSync(join(__dirname, "icon.svg"), "utf-8");
const dataUri = "data:image/svg+xml," + encodeURIComponent(svgContent);

async function main() {
  const browser = await puppeteer.launch({ headless: true });

  for (const [size, folder] of SIZES) {
    const dir = join(RES, folder);
    if (!existsSync(dir)) mkdirSync(dir, { recursive: true });

    const page = await browser.newPage();
    await page.setViewport({ width: size, height: size, deviceScaleFactor: 2 });

    // 用 img 标签加载 SVG（比 setContent 渲染更可靠）
    await page.setContent(`
      <!DOCTYPE html>
      <html><head><style>
        body { margin: 0; background: #0d0d1a; width: ${size}px; height: ${size}px; }
        img { width: ${size}px; height: ${size}px; display: block; }
      </style></head>
      <body><img src="${dataUri}" alt="icon" /></body></html>
    `, { waitUntil: "networkidle0" });

    // 等 1 秒让 SVG 滤镜渲染完成
    await new Promise(r => setTimeout(r, 1000));

    const buf = await page.screenshot({ type: "png" });
    const out = join(dir, "ic_launcher.png");
    writeFileSync(out, buf);
    console.log(`  ${folder}: ${out} (${size}x${size} @2x, ${buf.length} bytes)`);
    await page.close();
  }

  // Default mipmap
  {
    const dir = join(RES, "mipmap");
    if (!existsSync(dir)) mkdirSync(dir, { recursive: true });
    const page = await browser.newPage();
    await page.setViewport({ width: 192, height: 192, deviceScaleFactor: 2 });
    await page.setContent(`
      <!DOCTYPE html>
      <html><head><style>
        body { margin: 0; background: #0d0d1a; width: 192px; height: 192px; }
        img { width: 192px; height: 192px; display: block; }
      </style></head>
      <body><img src="${dataUri}" alt="icon" /></body></html>
    `, { waitUntil: "networkidle0" });
    await new Promise(r => setTimeout(r, 1000));
    const buf = await page.screenshot({ type: "png" });
    writeFileSync(join(dir, "ic_launcher.png"), buf);
    console.log(`  mipmap: ${join(dir, "ic_launcher.png")} (${buf.length} bytes)`);
    await page.close();
  }

  await browser.close();
  console.log("\nDone!");
}

main().catch(e => { console.error(e); process.exit(1); });
