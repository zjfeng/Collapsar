#!/usr/bin/env node
/**
 * 用 Puppeteer 渲染 SVG 黑洞图标为 PNG，生成各密度版本
 */
import puppeteer from "puppeteer";
import { mkdirSync, writeFileSync, existsSync } from "node:fs";
import { join, dirname } from "node:path";

const SVG = `<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 160 160">
  <defs>
    <filter id="g1"><feGaussianBlur stdDeviation="5"/></filter>
    <filter id="g2"><feGaussianBlur stdDeviation="3"/></filter>
  </defs>
  <rect width="160" height="160" fill="#0d0d1a" rx="32"/>

  <!-- 紫色光晕 -->
  <circle cx="80" cy="80" r="54" fill="none" stroke="#7c3aed" stroke-width="18" opacity="0.18" filter="url(#g1)"/>
  <circle cx="80" cy="80" r="48" fill="none" stroke="#a78bfa" stroke-width="8" opacity="0.2" filter="url(#g2)"/>

  <!-- 光子环外层 -->
  <circle cx="80" cy="80" r="46" fill="none" stroke="#a78bfa" stroke-width="4" opacity="0.6"/>
  <!-- 光子环内层 -->
  <circle cx="80" cy="80" r="45" fill="none" stroke="#c4b5fd" stroke-width="3.5" opacity="0.85"/>

  <!-- 亮弧底部（多普勒效应） -->
  <path d="M38,64 A45,45 0 0,0 122,96" fill="none" stroke="#ffffff" stroke-width="4" opacity="0.95" stroke-linecap="round"/>
  <path d="M40,62 A45,45 0 0,0 120,98" fill="none" stroke="#ddd6fe" stroke-width="2" opacity="0.6" stroke-linecap="round"/>

  <!-- 黑洞阴影 -->
  <circle cx="80" cy="80" r="42" fill="#000000"/>
  <circle cx="80" cy="80" r="40" fill="#010205"/>

  <!-- 内部微弱环光 -->
  <circle cx="80" cy="80" r="41" fill="none" stroke="#1a0825" stroke-width="2" opacity="0.4"/>

  <!-- 四角旋转粒子块 -->
  <g transform="rotate(-35,30,40)">
    <rect x="26" y="36" width="8" height="5" fill="#ddd6fe" opacity="0.9" rx="1"/>
    <rect x="38" y="48" width="5" height="4" fill="#c4b5fd" opacity="0.7" rx="1"/>
  </g>
  <g transform="rotate(35,130,40)">
    <rect x="126" y="36" width="8" height="5" fill="#ddd6fe" opacity="0.9" rx="1"/>
    <rect x="114" y="48" width="5" height="4" fill="#c4b5fd" opacity="0.7" rx="1"/>
  </g>
  <g transform="rotate(35,30,120)">
    <rect x="26" y="116" width="8" height="5" fill="#c4b5fd" opacity="0.85" rx="1"/>
    <rect x="38" y="104" width="5" height="4" fill="#a78bfa" opacity="0.65" rx="1"/>
  </g>
  <g transform="rotate(-35,130,120)">
    <rect x="126" y="116" width="8" height="5" fill="#c4b5fd" opacity="0.8" rx="1"/>
    <rect x="114" y="104" width="5" height="4" fill="#a78bfa" opacity="0.6" rx="1"/>
  </g>

  <!-- 上方粒子 -->
  <rect x="72" y="14" width="7" height="7" fill="#ddd6fe" opacity="0.85" rx="1.5"/>
  <rect x="74" y="24" width="4" height="4" fill="#c4b5fd" opacity="0.6" rx="1"/>

  <!-- 下方粒子 -->
  <rect x="78" y="136" width="7" height="7" fill="#c4b5fd" opacity="0.7" rx="1.5"/>
  <rect x="80" y="130" width="4" height="4" fill="#a78bfa" opacity="0.5" rx="1"/>

  <!-- 左侧粒子 -->
  <rect x="14" y="74" width="7" height="7" fill="#c4b5fd" opacity="0.75" rx="1.5"/>
  <rect x="24" y="76" width="4" height="4" fill="#a78bfa" opacity="0.55" rx="1"/>

  <!-- 右侧粒子 -->
  <rect x="138" y="74" width="7" height="7" fill="#c4b5fd" opacity="0.7" rx="1.5"/>
  <rect x="130" y="76" width="4" height="4" fill="#a78bfa" opacity="0.5" rx="1"/>
</svg>`;

const ICON_SIZES = {
  "mdpi": 48,
  "hdpi": 72,
  "xhdpi": 96,
  "xxhdpi": 144,
  "xxxhdpi": 192,
};

async function main() {
  const browser = await puppeteer.launch({ headless: true });
  const page = await browser.newPage();

  // 渲染 SVG 为 1024x1024 PNG
  await page.setViewport({ width: 1024, height: 1024, deviceScaleFactor: 1 });
  await page.setContent(`
    <html><body style="margin:0;background:#0d0d1a;width:1024px;height:1024px;">
      ${SVG}
    </body></html>
  `);

  const baseDir = join(import.meta.dirname, "..", "android", "app", "src", "main", "res");

  for (const [density, size] of Object.entries(ICON_SIZES)) {
    const dir = join(baseDir, `mipmap-${density}`);
    if (!existsSync(dir)) mkdirSync(dir, { recursive: true });

    // 调整 viewport 重新渲染该尺寸
    await page.setViewport({ width: size, height: size, deviceScaleFactor: 1 });
    await page.setContent(`
      <html><body style="margin:0;background:#0d0d1a;width:${size}px;height:${size}px;">
        ${SVG}
      </body></html>
    `);

    const buf = await page.screenshot({ type: "png" });
    const file = join(dir, "ic_launcher.png");
    writeFileSync(file, buf);
    console.log(`  ${density}: ${file} (${size}x${size})`);
  }

  // Adaptive icon foreground (108dp, content in 72dp safe zone)
  const fgDir = join(baseDir, "drawable");
  await page.setViewport({ width: 108, height: 108, deviceScaleFactor: 1 });
  await page.setContent(`
    <html><body style="margin:0;background:transparent;width:108px;height:108px;">
      <svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 160 160">
        <defs>
          <filter id="g1"><feGaussianBlur stdDeviation="5"/></filter>
          <filter id="g2"><feGaussianBlur stdDeviation="3"/></filter>
        </defs>
        <!-- 光晕 -->
        <circle cx="80" cy="80" r="54" fill="none" stroke="#7c3aed" stroke-width="18" opacity="0.18" filter="url(#g1)"/>
        <circle cx="80" cy="80" r="48" fill="none" stroke="#a78bfa" stroke-width="8" opacity="0.2" filter="url(#g2)"/>
        <!-- 光子环 -->
        <circle cx="80" cy="80" r="46" fill="none" stroke="#a78bfa" stroke-width="4" opacity="0.6"/>
        <circle cx="80" cy="80" r="45" fill="none" stroke="#c4b5fd" stroke-width="3.5" opacity="0.85"/>
        <!-- 亮弧 -->
        <path d="M38,64 A45,45 0 0,0 122,96" fill="none" stroke="#ffffff" stroke-width="4" opacity="0.95" stroke-linecap="round"/>
        <!-- 黑洞 -->
        <circle cx="80" cy="80" r="42" fill="#000000"/>
        <circle cx="80" cy="80" r="40" fill="#010205"/>
        <!-- 四角粒子 -->
        <g transform="rotate(-35,30,40)">
          <rect x="26" y="36" width="8" height="5" fill="#ddd6fe" opacity="0.9" rx="1"/>
          <rect x="38" y="48" width="5" height="4" fill="#c4b5fd" opacity="0.7" rx="1"/>
        </g>
        <g transform="rotate(35,130,40)">
          <rect x="126" y="36" width="8" height="5" fill="#ddd6fe" opacity="0.9" rx="1"/>
          <rect x="114" y="48" width="5" height="4" fill="#c4b5fd" opacity="0.7" rx="1"/>
        </g>
        <g transform="rotate(35,30,120)">
          <rect x="26" y="116" width="8" height="5" fill="#c4b5fd" opacity="0.85" rx="1"/>
          <rect x="38" y="104" width="5" height="4" fill="#a78bfa" opacity="0.65" rx="1"/>
        </g>
        <g transform="rotate(-35,130,120)">
          <rect x="126" y="116" width="8" height="5" fill="#c4b5fd" opacity="0.8" rx="1"/>
          <rect x="114" y="104" width="5" height="4" fill="#a78bfa" opacity="0.6" rx="1"/>
        </g>
        <!-- 上下左右 -->
        <rect x="72" y="14" width="7" height="7" fill="#ddd6fe" opacity="0.85" rx="1.5"/>
        <rect x="78" y="136" width="7" height="7" fill="#c4b5fd" opacity="0.7" rx="1.5"/>
        <rect x="14" y="74" width="7" height="7" fill="#c4b5fd" opacity="0.75" rx="1.5"/>
        <rect x="138" y="74" width="7" height="7" fill="#c4b5fd" opacity="0.7" rx="1.5"/>
      </svg>
    </body></html>
  `);
  const fgBuf = await page.screenshot({ type: "png" });
  writeFileSync(join(fgDir, "ic_launcher_foreground.png"), fgBuf);
  console.log(`  foreground: ${join(fgDir, "ic_launcher_foreground.png")} (108x108)`);

  await browser.close();
  console.log("\nDone! Icons generated.");
}

main().catch((e) => { console.error(e); process.exit(1); });
