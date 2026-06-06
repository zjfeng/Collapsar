# Collapsar Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a PWA + backend service that receives shared URLs from mobile devices, extracts full article text and screenshots, and writes structured Markdown into an Obsidian Vault inbox folder.

**Architecture:** Monorepo with pnpm workspaces. `apps/pwa` (Svelte + Vite Web Share Target) forwards URLs to `apps/server` (Fastify). The server orchestrates `packages/extractor` (Readability) and `packages/screenshotter` (Puppeteer), then writes Markdown via `packages/shared` types and utilities. All output lands in a local Obsidian Vault folder.

**Tech Stack:** TypeScript strict, Node.js 22+, Fastify, Svelte 5 + Vite, Puppeteer, Mozilla Readability, turndown, pnpm workspaces

---

### File Structure Map

```
collapsar/
├── package.json                    # workspace root
├── pnpm-workspace.yaml
├── tsconfig.base.json
├── .gitignore
├── config/default.json             # default config template
├── packages/
│   ├── shared/
│   │   ├── package.json
│   │   ├── tsconfig.json
│   │   └── src/
│   │       ├── index.ts            # barrel export
│   │       ├── types.ts            # ClipRequest, ClipResult, Config, Frontmatter, MediaType
│   │       ├── config.ts           # loadConfig(path), validateConfig(config)
│   │       └── utils.ts            # sanitizeFilename, parseDomain, detectMediaType, formatTimestamp
│   ├── extractor/
│   │   ├── package.json
│   │   ├── tsconfig.json
│   │   └── src/
│   │       └── index.ts            # extractContent(url) → { title, markdown }
│   └── screenshotter/
│       ├── package.json
│       ├── tsconfig.json
│       └── src/
│           └── index.ts            # takeScreenshot(url, outputPath) → string | null
├── apps/
│   ├── server/
│   │   ├── package.json
│   │   ├── tsconfig.json
│   │   └── src/
│   │       ├── index.ts            # Fastify entry, config loading, error handling
│   │       ├── routes/
│   │       │   ├── clip.ts         # POST /api/clip handler
│   │       │   └── health.ts       # GET /api/health handler
│   │       ├── services/
│   │       │   ├── pipeline.ts     # clipPipeline(url, title?, config) → result
│   │       │   └── writer.ts       # buildMarkdown(frontmatter, content, screenshot) → string
│   │       │                       # writeToVault(markdown, filename, config) → void
│   │       └── __tests__/
│   │           ├── clip.test.ts
│   │           ├── pipeline.test.ts
│   │           └── writer.test.ts
│   └── pwa/
│       ├── package.json
│       ├── tsconfig.json
│       ├── svelte.config.js
│       ├── vite.config.ts
│       ├── index.html
│       ├── public/
│       │   ├── manifest.json
│       │   └── sw.js
│       └── src/
│           ├── main.ts
│           └── App.svelte
```

---

### Task 1: Initialize Monorepo Root

**Files:**
- Create: `package.json`
- Create: `pnpm-workspace.yaml`
- Create: `tsconfig.base.json`
- Create: `.gitignore`
- Create: `config/default.json`

- [ ] **Step 1: Create workspace root package.json**

```json
{
  "name": "collapsar",
  "private": true,
  "scripts": {
    "dev:server": "pnpm --filter @collapsar/server dev",
    "dev:pwa": "pnpm --filter @collapsar/pwa dev",
    "build": "pnpm -r build",
    "test": "pnpm -r test",
    "typecheck": "pnpm -r typecheck"
  }
}
```

- [ ] **Step 2: Create pnpm-workspace.yaml**

```yaml
packages:
  - "apps/*"
  - "packages/*"
```

- [ ] **Step 3: Create tsconfig.base.json**

```json
{
  "compilerOptions": {
    "target": "ES2022",
    "module": "NodeNext",
    "moduleResolution": "NodeNext",
    "strict": true,
    "esModuleInterop": true,
    "skipLibCheck": true,
    "forceConsistentCasingInFileNames": true,
    "declaration": true,
    "declarationMap": true,
    "sourceMap": true,
    "outDir": "dist"
  }
}
```

- [ ] **Step 4: Create .gitignore**

```
node_modules/
dist/
.superpowers/
*.tsbuildinfo
```

- [ ] **Step 5: Create default config template**

```json
{
  "vault": {
    "path": "~/Documents/Obsidian/MyVault",
    "inbox": "收件箱",
    "assets": "收件箱/assets"
  },
  "server": {
    "port": 3009
  }
}
```

- [ ] **Step 6: Initialize git and commit**

```bash
git init
git add -A
git commit -m "chore: initialize monorepo scaffold"
```

---

### Task 2: Create Shared Package

**Files:**
- Create: `packages/shared/package.json`
- Create: `packages/shared/tsconfig.json`
- Create: `packages/shared/src/types.ts`
- Create: `packages/shared/src/config.ts`
- Create: `packages/shared/src/utils.ts`
- Create: `packages/shared/src/index.ts`

- [ ] **Step 1: Create packages/shared/package.json**

```json
{
  "name": "@collapsar/shared",
  "version": "0.1.0",
  "private": true,
  "type": "module",
  "main": "./src/index.ts",
  "types": "./src/index.ts",
  "scripts": {
    "typecheck": "tsc --noEmit",
    "test": "node --import tsx --test src/**/*.test.ts"
  },
  "devDependencies": {
    "tsx": "^4.19.0",
    "typescript": "^5.7.0"
  }
}
```

- [ ] **Step 2: Create packages/shared/tsconfig.json**

```json
{
  "extends": "../../tsconfig.base.json",
  "compilerOptions": {
    "outDir": "dist"
  },
  "include": ["src"]
}
```

- [ ] **Step 3: Create types.ts**

```typescript
export type MediaType = "article" | "image" | "video";

export interface ClipRequest {
  url: string;
  title?: string;
}

export interface ClipResult {
  status: "accepted";
  filename: string;
}

export interface VaultConfig {
  path: string;
  inbox: string;
  assets: string;
}

export interface ServerConfig {
  port: number;
}

export interface CollapsarConfig {
  vault: VaultConfig;
  server: ServerConfig;
}

export interface Frontmatter {
  title: string;
  type: string;
  aliases: string[];
  created: string;
  updated: string;
  sources: string[];
  tags: string[];
  // Collapsar 补充字段
  media: MediaType;
  domain: string;
  screenshot: string | null;
}
```

- [ ] **Step 4: Create config.ts**

```typescript
import { readFileSync, existsSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";
import type { CollapsarConfig } from "./types.js";

export function loadConfig(configPath?: string): CollapsarConfig {
  const path =
    configPath ?? join(homedir(), "collapsar", "config.json");

  if (!existsSync(path)) {
    throw new Error(`配置文件不存在: ${path}`);
  }

  const raw = JSON.parse(readFileSync(path, "utf-8")) as CollapsarConfig;
  validateConfig(raw);
  return raw;
}

export function validateConfig(config: CollapsarConfig): void {
  if (!config.vault?.path) {
    throw new Error("config.vault.path 是必填项");
  }
  if (!config.vault?.inbox) {
    throw new Error("config.vault.inbox 是必填项");
  }
  if (!config.vault?.assets) {
    throw new Error("config.vault.assets 是必填项");
  }
  if (!config.server?.port || config.server.port < 1) {
    throw new Error("config.server.port 必须是有效端口号");
  }
}
```

- [ ] **Step 5: Create utils.ts**

```typescript
import type { MediaType } from "./types.js";

/** 图片文件扩展名列表 */
const IMAGE_EXTENSIONS = new Set([
  ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg", ".bmp", ".ico", ".avif",
]);

/** 视频平台域名列表 */
const VIDEO_DOMAINS = new Set([
  "youtube.com", "www.youtube.com", "youtu.be",
  "bilibili.com", "www.bilibili.com",
  "vimeo.com", "www.vimeo.com",
]);

/**
 * 将标题转为安全文件名，截断到 50 字符
 */
export function sanitizeFilename(title: string): string {
  return title
    .replace(/[<>:"/\\|?*]/g, "")   // 去掉非法字符
    .replace(/\s+/g, "-")           // 空格转短横线
    .replace(/-+/g, "-")            // 合并连续短横线
    .replace(/^\.+/, "")            // 去掉开头句点
    .slice(0, 50)                   // 截断
    .replace(/-$/, "")              // 去掉末尾短横线
    || "untitled";                  // 空标题 fallback
}

/**
 * 获取 ISO 时间戳（本地时区），用于文件名
 */
export function formatTimestampFile(): string {
  return new Date().toISOString().replace(/:/g, "-").replace(/\..+/, "");
}

/**
 * 获取 ISO 8601 时间戳，用于 frontmatter
 */
export function formatTimestampISO(): string {
  const now = new Date();
  const offset = -now.getTimezoneOffset();
  const sign = offset >= 0 ? "+" : "-";
  const hours = String(Math.floor(Math.abs(offset) / 60)).padStart(2, "0");
  const minutes = String(Math.abs(offset) % 60).padStart(2, "0");
  const iso = now.toISOString().replace("Z", "");
  return `${iso}${sign}${hours}:${minutes}`;
}

/**
 * 从 URL 中提取域名
 */
export function parseDomain(urlString: string): string {
  try {
    const url = new URL(urlString);
    return url.hostname.replace(/^www\./, "");
  } catch {
    return "unknown";
  }
}

/**
 * 根据 URL 判断媒体类型
 */
export function detectMediaType(urlString: string): MediaType {
  try {
    const url = new URL(urlString);
    const pathname = url.pathname.toLowerCase();

    // 先检查是否是直接图片链接
    const ext = pathname.slice(pathname.lastIndexOf("."));
    if (IMAGE_EXTENSIONS.has(ext)) {
      return "image";
    }

    // 再检查是否是视频平台域名
    if (VIDEO_DOMAINS.has(url.hostname.replace(/^www\./, ""))) {
      return "video";
    }

    return "article";
  } catch {
    return "article";
  }
}
```

- [ ] **Step 6: Create index.ts (barrel export)**

```typescript
export * from "./types.js";
export * from "./config.js";
export * from "./utils.js";
```

- [ ] **Step 7: Install dependencies and verify typecheck**

Run: `pnpm install`
Run: `pnpm --filter @collapsar/shared typecheck`
Expected: No errors.

- [ ] **Step 8: Commit**

```bash
git add packages/shared/
pnpm-lock.yaml
git commit -m "feat(shared): add types, config loader, and utilities"
```

---

### Task 3: Create Extractor Package

**Files:**
- Create: `packages/extractor/package.json`
- Create: `packages/extractor/tsconfig.json`
- Create: `packages/extractor/src/index.ts`

- [ ] **Step 1: Create packages/extractor/package.json**

```json
{
  "name": "@collapsar/extractor",
  "version": "0.1.0",
  "private": true,
  "type": "module",
  "main": "./src/index.ts",
  "types": "./src/index.ts",
  "scripts": {
    "typecheck": "tsc --noEmit",
    "test": "node --import tsx --test src/**/*.test.ts"
  },
  "dependencies": {
    "@collapsar/shared": "workspace:*",
    "@mozilla/readability": "^0.5.0",
    "jsdom": "^25.0.0",
    "turndown": "^7.2.0"
  },
  "devDependencies": {
    "@types/jsdom": "^21.1.0",
    "@types/turndown": "^5.0.5",
    "tsx": "^4.19.0",
    "typescript": "^5.7.0"
  }
}
```

- [ ] **Step 2: Create packages/extractor/tsconfig.json**

```json
{
  "extends": "../../tsconfig.base.json",
  "compilerOptions": {
    "outDir": "dist"
  },
  "include": ["src"]
}
```

- [ ] **Step 3: Create src/index.ts**

```typescript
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
 * 从 URL 抓取并提取正文内容
 * 需要调用方传入已获取的 HTML 字符串（由 screenshotter 的 Puppeteer 提供）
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
 * 尝试从 HTML 中提取页面标题
 */
export function extractTitle(html: string): string | null {
  const dom = new JSDOM(html);
  const title = dom.window.document.title;
  return title || null;
}
```

- [ ] **Step 4: Install dependencies and verify typecheck**

Run: `pnpm install`
Run: `pnpm --filter @collapsar/extractor typecheck`
Expected: No errors.

- [ ] **Step 5: Commit**

```bash
git add packages/extractor/ pnpm-lock.yaml
git commit -m "feat(extractor): add content extraction with Readability and turndown"
```

---

### Task 4: Create Screenshotter Package

**Files:**
- Create: `packages/screenshotter/package.json`
- Create: `packages/screenshotter/tsconfig.json`
- Create: `packages/screenshotter/src/index.ts`

- [ ] **Step 1: Create packages/screenshotter/package.json**

```json
{
  "name": "@collapsar/screenshotter",
  "version": "0.1.0",
  "private": true,
  "type": "module",
  "main": "./src/index.ts",
  "types": "./src/index.ts",
  "scripts": {
    "typecheck": "tsc --noEmit",
    "test": "node --import tsx --test src/**/*.test.ts"
  },
  "dependencies": {
    "puppeteer": "^24.0.0"
  },
  "devDependencies": {
    "tsx": "^4.19.0",
    "typescript": "^5.7.0"
  }
}
```

- [ ] **Step 2: Create packages/screenshotter/tsconfig.json**

```json
{
  "extends": "../../tsconfig.base.json",
  "compilerOptions": {
    "outDir": "dist"
  },
  "include": ["src"]
}
```

- [ ] **Step 3: Create src/index.ts**

```typescript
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
```

- [ ] **Step 4: Install dependencies and verify typecheck**

Run: `pnpm install`
Run: `pnpm --filter @collapsar/screenshotter typecheck`
Expected: No errors.

- [ ] **Step 5: Commit**

```bash
git add packages/screenshotter/ pnpm-lock.yaml
git commit -m "feat(screenshotter): add puppeteer-based page fetch and screenshot"
```

---

### Task 5: Create Server App Skeleton

**Files:**
- Create: `apps/server/package.json`
- Create: `apps/server/tsconfig.json`
- Create: `apps/server/src/index.ts`
- Create: `apps/server/src/routes/health.ts`

- [ ] **Step 1: Create apps/server/package.json**

```json
{
  "name": "@collapsar/server",
  "version": "0.1.0",
  "private": true,
  "type": "module",
  "main": "./src/index.ts",
  "scripts": {
    "dev": "tsx watch src/index.ts",
    "start": "node --import tsx src/index.ts",
    "typecheck": "tsc --noEmit",
    "test": "node --import tsx --test src/**/*.test.ts"
  },
  "dependencies": {
    "@collapsar/extractor": "workspace:*",
    "@collapsar/screenshotter": "workspace:*",
    "@collapsar/shared": "workspace:*",
    "fastify": "^5.0.0"
  },
  "devDependencies": {
    "@types/node": "^22.0.0",
    "tsx": "^4.19.0",
    "typescript": "^5.7.0"
  }
}
```

- [ ] **Step 2: Create apps/server/tsconfig.json**

```json
{
  "extends": "../../tsconfig.base.json",
  "compilerOptions": {
    "outDir": "dist"
  },
  "include": ["src"]
}
```

- [ ] **Step 3: Create src/index.ts (server entry)**

```typescript
import Fastify from "fastify";
import { loadConfig } from "@collapsar/shared";
import { closeBrowser } from "@collapsar/screenshotter";
import { healthRoute } from "./routes/health.js";
import { clipRoute } from "./routes/clip.js";

const config = loadConfig();

const app = Fastify({
  logger: true,
});

// 注册路由
await app.register(healthRoute);
await app.register(clipRoute, { config });

// 优雅退出
process.on("SIGINT", async () => {
  await closeBrowser();
  await app.close();
  process.exit(0);
});

process.on("SIGTERM", async () => {
  await closeBrowser();
  await app.close();
  process.exit(0);
});

try {
  await app.listen({ port: config.server.port, host: "0.0.0.0" });
  console.log(`Collapsar server running on http://localhost:${config.server.port}`);
} catch (err) {
  app.log.error(err);
  await closeBrowser();
  process.exit(1);
}
```

- [ ] **Step 4: Create src/routes/health.ts**

```typescript
import type { FastifyInstance } from "fastify";
import { existsSync } from "node:fs";
import { loadConfig } from "@collapsar/shared";

export async function healthRoute(app: FastifyInstance): Promise<void> {
  app.get("/api/health", async (_request, _reply) => {
    let vaultStatus = "disconnected";
    try {
      const config = loadConfig();
      vaultStatus = existsSync(config.vault.path) ? "connected" : "disconnected";
    } catch {
      vaultStatus = "no config";
    }

    return { status: "ok", vault: vaultStatus };
  });
}
```

- [ ] **Step 5: Install dependencies and verify typecheck**

Run: `pnpm install`
Run: `pnpm --filter @collapsar/server typecheck`
Expected: No errors.

- [ ] **Step 6: Commit**

```bash
git add apps/server/ pnpm-lock.yaml
git commit -m "feat(server): add fastify skeleton with health endpoint"
```

---

### Task 6: Implement Writer Service

**Files:**
- Create: `apps/server/src/services/writer.ts`

- [ ] **Step 1: Create writer service with all Markdown generation and file writing logic**

```typescript
import { writeFileSync, mkdirSync, existsSync } from "node:fs";
import { join, dirname } from "node:path";
import type { CollapsarConfig, Frontmatter, MediaType } from "@collapsar/shared";
import {
  sanitizeFilename,
  formatTimestampFile,
  formatTimestampISO,
  parseDomain,
} from "@collapsar/shared";

/**
 * 生成文件名（不含扩展名）
 */
function buildFilename(timestampFile: string, title: string): string {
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
 */
export function getScreenshotRelPath(
  timestampFile: string,
  config: CollapsarConfig,
): string {
  // assets 配置是相对于 vault 根目录的，如 "收件箱/assets"
  // 我们需要的相对路径是从收件箱目录到截图文件
  const assetsConfig = config.vault.assets; // e.g. "收件箱/assets"
  // 获取 assets 相对于 inbox 的最后一段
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

export { buildFilename };
```

- [ ] **Step 2: Verify typecheck**

Run: `pnpm --filter @collapsar/server typecheck`
Expected: No errors.

- [ ] **Step 3: Commit**

```bash
git add apps/server/src/services/
git commit -m "feat(server): add writer service for markdown generation and vault writing"
```

---

### Task 7: Implement Pipeline Service

**Files:**
- Create: `apps/server/src/services/pipeline.ts`

- [ ] **Step 1: Create pipeline that orchestrates fetch → extract → screenshot → write**

```typescript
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
```

- [ ] **Step 2: Verify typecheck**

Run: `pnpm --filter @collapsar/server typecheck`
Expected: No errors.

- [ ] **Step 3: Commit**

```bash
git add apps/server/src/services/pipeline.ts
git commit -m "feat(server): add clip pipeline orchestration"
```

---

### Task 8: Implement POST /api/clip Route

**Files:**
- Create: `apps/server/src/routes/clip.ts`

- [ ] **Step 1: Create clip route with async processing**

```typescript
import type { FastifyInstance, FastifyPluginOptions } from "fastify";
import type { CollapsarConfig, ClipRequest } from "@collapsar/shared";
import { runPipeline } from "../services/pipeline.js";

interface ClipRouteOptions extends FastifyPluginOptions {
  config: CollapsarConfig;
}

export async function clipRoute(
  app: FastifyInstance,
  opts: ClipRouteOptions,
): Promise<void> {
  const { config } = opts;

  app.post<{ Body: ClipRequest }>("/api/clip", async (request, reply) => {
    const { url, title } = request.body;

    // 基本验证
    if (!url || typeof url !== "string") {
      return reply.status(400).send({
        status: "error",
        message: "url 是必填项",
      });
    }

    try {
      new URL(url);
    } catch {
      return reply.status(400).send({
        status: "error",
        message: "url 格式无效",
      });
    }

    // 异步处理，不阻塞响应
    runPipeline({ url, title }, config).catch((err) => {
      app.log.error({ err, url }, "Clip pipeline failed");
    });

    return reply.status(202).send({ status: "accepted" });
  });
}
```

- [ ] **Step 2: Verify typecheck**

Run: `pnpm --filter @collapsar/server typecheck`
Expected: No errors.

- [ ] **Step 3: Commit**

```bash
git add apps/server/src/routes/clip.ts
git commit -m "feat(server): add POST /api/clip endpoint"
```

---

### Task 9: Create PWA App

**Files:**
- Create: `apps/pwa/package.json`
- Create: `apps/pwa/tsconfig.json`
- Create: `apps/pwa/svelte.config.js`
- Create: `apps/pwa/vite.config.ts`
- Create: `apps/pwa/index.html`
- Create: `apps/pwa/public/manifest.json`
- Create: `apps/pwa/public/sw.js`
- Create: `apps/pwa/src/main.ts`
- Create: `apps/pwa/src/App.svelte`

- [ ] **Step 1: Create apps/pwa/package.json**

```json
{
  "name": "@collapsar/pwa",
  "version": "0.1.0",
  "private": true,
  "type": "module",
  "scripts": {
    "dev": "vite dev",
    "build": "vite build",
    "preview": "vite preview",
    "typecheck": "svelte-check --tsconfig ./tsconfig.json"
  },
  "devDependencies": {
    "@sveltejs/vite-plugin-svelte": "^5.0.0",
    "svelte": "^5.0.0",
    "svelte-check": "^4.0.0",
    "typescript": "^5.7.0",
    "vite": "^6.0.0"
  }
}
```

- [ ] **Step 2: Create apps/pwa/tsconfig.json**

```json
{
  "extends": "../../tsconfig.base.json",
  "compilerOptions": {
    "outDir": "dist",
    "types": ["svelte"]
  },
  "include": ["src"]
}
```

- [ ] **Step 3: Create apps/pwa/svelte.config.js**

```javascript
import { vitePreprocess } from "@sveltejs/vite-plugin-svelte";

export default {
  preprocess: vitePreprocess(),
};
```

- [ ] **Step 4: Create apps/pwa/vite.config.ts**

```typescript
import { defineConfig } from "vite";
import { svelte } from "@sveltejs/vite-plugin-svelte";

export default defineConfig({
  plugins: [svelte()],
  server: {
    port: 5173,
    proxy: {
      "/api": {
        target: "http://localhost:3009",
        changeOrigin: true,
      },
    },
  },
});
```

- [ ] **Step 5: Create apps/pwa/index.html**

```html
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <meta name="theme-color" content="#1a1a2e" />
  <link rel="manifest" href="/manifest.json" />
  <title>Collapsar</title>
</head>
<body>
  <div id="app"></div>
  <script type="module" src="/src/main.ts"></script>
</body>
</html>
```

- [ ] **Step 6: Create apps/pwa/public/manifest.json**

```json
{
  "name": "Collapsar",
  "short_name": "Collapsar",
  "description": "收藏到 Obsidian",
  "start_url": "/",
  "display": "standalone",
  "theme_color": "#1a1a2e",
  "background_color": "#1a1a2e",
  "icons": [
    {
      "src": "data:image/svg+xml,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100'><text y='.9em' font-size='90'>📥</text></svg>",
      "sizes": "any",
      "type": "image/svg+xml"
    }
  ],
  "share_target": {
    "action": "/api/clip",
    "method": "POST",
    "enctype": "application/x-www-form-urlencoded",
    "params": {
      "title": "title",
      "text": "text",
      "url": "url"
    }
  }
}
```

- [ ] **Step 7: Create apps/pwa/public/sw.js**

```javascript
self.addEventListener("install", () => {
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(self.clients.claim());
});

// 接收 share_target 的 POST 请求，转发为 JSON 到后端
self.addEventListener("fetch", (event) => {
  const url = new URL(event.request.url);

  if (url.pathname === "/api/clip" && event.request.method === "POST") {
    event.respondWith(
      (async () => {
        try {
          const formData = await event.request.formData();
          const sharedUrl = formData.get("url") || formData.get("text") || "";
          const sharedTitle = formData.get("title") || "";

          const response = await fetch("/api/clip", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              url: String(sharedUrl),
              title: String(sharedTitle),
            }),
          });

          // 处理后重定向到确认页
          if (response.ok) {
            return Response.redirect("/?saved=1", 303);
          }
          return Response.redirect("/?error=1", 303);
        } catch {
          return Response.redirect("/?error=1", 303);
        }
      })(),
    );
  }
});
```

- [ ] **Step 8: Create apps/pwa/src/main.ts**

```typescript
import { mount } from "svelte";
import App from "./App.svelte";

const app = mount(App, {
  target: document.getElementById("app")!,
});

export default app;
```

- [ ] **Step 9: Create apps/pwa/src/App.svelte**

```svelte
<script lang="ts">
  let status: "idle" | "saved" | "error" = $state("idle");

  // 检查 URL 参数确定状态
  if (typeof window !== "undefined") {
    const params = new URLSearchParams(window.location.search);
    if (params.has("saved")) {
      status = "saved";
    } else if (params.has("error")) {
      status = "error";
    }
  }
</script>

<div class="container">
  {#if status === "saved"}
    <div class="message saved">
      <span class="icon">✅</span>
      <p>已收藏到 Obsidian</p>
    </div>
  {:else if status === "error"}
    <div class="message error">
      <span class="icon">❌</span>
      <p>收藏失败，请稍后重试</p>
    </div>
  {:else}
    <div class="message idle">
      <span class="icon">📥</span>
      <p>Collapsar 就绪</p>
      <p class="hint">通过系统分享菜单将链接发送给我</p>
    </div>
  {/if}
</div>

<style>
  .container {
    display: flex;
    align-items: center;
    justify-content: center;
    min-height: 100dvh;
    background: #1a1a2e;
    color: #c0c0d0;
    font-family: system-ui, sans-serif;
  }
  .message {
    text-align: center;
    padding: 32px;
  }
  .icon {
    font-size: 48px;
    display: block;
    margin-bottom: 16px;
  }
  p {
    margin: 4px 0;
    font-size: 18px;
  }
  .hint {
    font-size: 13px;
    color: #a0a0b0;
    margin-top: 12px;
  }
  .saved p {
    color: #4ade80;
  }
  .error p {
    color: #f87171;
  }
</style>
```

- [ ] **Step 10: Install dependencies and verify typecheck**

Run: `pnpm install`
Run: `pnpm --filter @collapsar/pwa typecheck`
Expected: No errors.

- [ ] **Step 11: Build PWA to verify no build errors**

Run: `pnpm --filter @collapsar/pwa build`
Expected: Build succeeds, output in `apps/pwa/dist/`.

- [ ] **Step 12: Commit**

```bash
git add apps/pwa/ pnpm-lock.yaml
git commit -m "feat(pwa): add svelte pwa with web share target"
```

---

### Task 10: Integration — End-to-End Wiring and Error Handling

**Files:**
- Modify: `apps/server/src/index.ts` (verify graceful shutdown)
- Modify: `apps/server/src/services/pipeline.ts` (edge case handling)

- [ ] **Step 1: Add vault existence check to server startup**

In `apps/server/src/index.ts`, verify the vault path exists on startup. Read the file first, then add:

```typescript
import { existsSync } from "node:fs";

// After loading config, before starting server:
if (!existsSync(config.vault.path)) {
  console.error(`Vault 路径不存在: ${config.vault.path}`);
  process.exit(1);
}

// Also ensure inbox and assets directories exist
import { mkdirSync } from "node:fs";
import { join } from "node:path";
const inboxPath = join(config.vault.path, config.vault.inbox);
const assetsPath = join(config.vault.path, config.vault.assets);
if (!existsSync(inboxPath)) mkdirSync(inboxPath, { recursive: true });
if (!existsSync(assetsPath)) mkdirSync(assetsPath, { recursive: true });
```

- [ ] **Step 2: Add input validation edge case for URLs without protocol**

In `apps/server/src/routes/clip.ts`, the existing `new URL(url)` will throw for URLs without protocol. Add a pre-check:

```typescript
let normalizedUrl = url.trim();
if (!/^https?:\/\//i.test(normalizedUrl)) {
  normalizedUrl = `https://${normalizedUrl}`;
}

// Then validate with new URL(normalizedUrl)
try {
  new URL(normalizedUrl);
} catch {
  return reply.status(400).send({
    status: "error",
    message: "url 格式无效",
  });
}

// Use normalizedUrl in pipeline
runPipeline({ url: normalizedUrl, title }, config).catch(...)
```

- [ ] **Step 3: Handle Puppeteer page crash in screenshotter**

In `packages/screenshotter/src/index.ts`, wrap the `fetchPage` and `takeScreenshot` with page crash handling:

```typescript
// In fetchPage, after page.goto, add:
page.on("error", () => {
  // Swallow page crash — handled by catch block
});

// In takeScreenshot, same pattern
page.on("error", () => {});
```

- [ ] **Step 4: Add server-level error handler for unexpected crashes**

In `apps/server/src/index.ts`:

```typescript
app.setErrorHandler((error, _request, reply) => {
  app.log.error(error);
  reply.status(500).send({
    status: "error",
    message: "内部服务器错误",
  });
});
```

- [ ] **Step 5: Verify typecheck across all packages**

Run: `pnpm typecheck`
Expected: No errors across all packages.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "feat: add integration wiring, error handling, and edge cases"
```

---

### Task 11: Manual Verification Checklist

**No code changes in this task. This is a verification run.**

- [ ] **Step 1: Start the server**

Run: `pnpm dev:server`
Expected: Server starts on port 3009, validates vault path.

- [ ] **Step 2: Test health endpoint**

Run: `curl http://localhost:3009/api/health`
Expected: `{"status":"ok","vault":"connected"}`

- [ ] **Step 3: Test clip endpoint with a real URL**

Run: `curl -X POST http://localhost:3009/api/clip -H "Content-Type: application/json" -d '{"url":"https://example.com"}'`
Expected: `{"status":"accepted"}` (202)

- [ ] **Step 4: Verify Markdown was created in Vault**

Check `{vaultPath}/收件箱/` for a new `.md` file with:
- Frontmatter with all fields
- `![[assets/xxx.png]]` wiki link
- Quote block with original link and timestamp
- Extracted content (or "无法提取正文" fallback)

- [ ] **Step 5: Verify screenshot was created**

Check `{vaultPath}/收件箱/assets/` for a corresponding `.png` file.

- [ ] **Step 6: Test invalid URL**

Run: `curl -X POST http://localhost:3009/api/clip -H "Content-Type: application/json" -d '{"url":"not-a-url"}'`
Expected: `{"status":"error","message":"url 格式无效"}` (400)

- [ ] **Step 7: Test missing url field**

Run: `curl -X POST http://localhost:3009/api/clip -H "Content-Type: application/json" -d '{}'`
Expected: `{"status":"error","message":"url 是必填项"}` (400)

- [ ] **Step 8: Start PWA dev server**

Run: `pnpm dev:pwa`
Expected: PWA starts on port 5173, proxy to backend.

- [ ] **Step 9: Verify PWA manifest is served**

Run: `curl http://localhost:5173/manifest.json`
Expected: JSON with `share_target` configuration.

- [ ] **Step 10: Test on mobile device**

1. Ensure phone and dev machine are on same network
2. Open `http://{LAN_IP}:5173` on phone browser
3. Add to home screen (optional)
4. From any app (Safari, Twitter, etc.), share a link → select Collapsar
5. Verify the URL appears as Markdown in Obsidian Vault

- [ ] **Step 11: Final commit (if any fixes from verification)**

```bash
git add -A
git commit -m "chore: verification fixes"
```

---

## Self-Review Checklist

Before handing off this plan for execution:

- [ ] **Spec coverage**: Each spec requirement mapped:
  - §1.1 Core principles → all tasks follow zero-classification, no-AI, local-first, minimal-entry
  - §2 Architecture → Task 1 (scaffold) establishes exact monorepo structure
  - §3 API → Task 5 (health) + Task 8 (clip) implement both endpoints
  - §4 Processing flow → Task 7 (pipeline) implements exact 6-step flow
  - §4.1 Media detection → Task 2 utils.ts `detectMediaType()` with spec-matching rules
  - §5.1-5.4 Output format → Task 6 (writer) generates matching frontmatter and file naming
  - §6 Config → Task 2 config.ts loads from `~/collapsar/config.json`
  - §7 PWA → Task 9 PWA with manifest, share_target, service worker
  - §8 Error handling → Task 10 covers all five error scenarios from spec

- [ ] **Placeholder scan**: No TBD, TODO, or vague instructions. All code is concrete.

- [ ] **Type consistency**: `ClipRequest`, `Frontmatter`, `CollapsarConfig`, `MediaType` are defined in Task 2 shared/types.ts and used consistently across Tasks 3-8. `PipelineInput`, `PipelineOutput`, `FetchResult`, `ExtractedContent` are defined locally where used. Function names are consistent across all tasks.
