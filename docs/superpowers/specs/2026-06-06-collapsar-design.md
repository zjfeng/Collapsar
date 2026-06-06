# Collapsar 设计规格书

> 信息收集工具：从移动端快速分享内容到 Obsidian Vault

## 1. 项目概述

用户在手机、PC 或网页上遇到有价值的信息时，通过系统分享菜单将链接发送给 Collapsar，后端自动抓取网页正文、截取首屏截图，生成结构化 Markdown 写入 Obsidian Vault 的收件箱文件夹。

### 1.1 核心原则

- **零分类**：所有内容统一存入收件箱，不在入口侧做分类，用户在 Obsidian 内自行整理
- **无 AI**：纯粹抓取 + 保存，不对内容做摘要或标签生成
- **本地优先**：所有数据直接写入本地 Vault，不做云端中转
- **极简入口**：PWA 只做分享接收，无浏览/管理/配置 UI

### 1.2 不做的事

- 不开发原生移动 App（用 PWA Web Share Target）
- 不开发浏览器扩展（用户已有 Obsidian Clipper）
- 不上传图片到云端对象存储（截图存本地，方便 AI 读取）
- 不做内容分类、标签推荐等 AI 功能

---

## 2. 系统架构

```
[手机 App] ──分享──→ [PWA] ──POST /api/clip──→ [Collapsar 后端]
                                                      │
                                          ┌───────────┼───────────┐
                                          ▼                       ▼
                                   抓取正文 + 截图         生成 Markdown
                                   (Readability +         (含 frontmatter
                                    Puppeteer)              + Wiki 链接截图)
                                          │                       │
                                          └───────────┬───────────┘
                                                      ▼
                                              [Obsidian Vault]
                                               收件箱/
                                               ├── xxx.md
                                               └── assets/xxx.png
```

### 2.1 组件

| 组件 | 职责 | 技术 |
|------|------|------|
| **PWA** | 注册 Web Share Target，接收 URL 转发后端 | Svelte + Vite |
| **后端服务** | 接收 URL、抓取正文、截图、生成 Markdown、写入 Vault | Fastify + TypeScript |
| **Obsidian Vault** | 收件箱文件夹，所有内容以 Markdown 存储 | 本地文件系统 |

### 2.2 Monorepo 结构

```
collapsar/
├── apps/
│   ├── pwa/            # PWA (Svelte + Vite)
│   └── server/         # 后端 (Fastify + TypeScript)
├── packages/
│   ├── shared/         # 共享类型、工具函数
│   ├── extractor/      # 网页正文提取 (Mozilla Readability)
│   └── screenshotter/  # 截图模块 (Puppeteer)
├── config/
│   └── default.json    # 默认配置模板
└── package.json        # workspace root
```

---

## 3. API 设计

### 3.1 POST /api/clip

接收分享的 URL，异步处理抓取→截图→写入流程。

**请求体：**
```json
{
  "url": "https://example.com/deep-learning-guide",
  "title": "深度学习入门指南"
}
```

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| url | string | 是 | 要收藏的网页链接 |
| title | string | 否 | 网页标题，Web Share API 可传入 |

**响应：** `202 Accepted`
```json
{
  "status": "accepted"
}
```

后端收到后立即返回 202，PWA 不等待处理完成。

### 3.2 GET /api/health

健康检查。

**响应：** `200 OK`
```json
{
  "status": "ok",
  "vault": "connected"
}
```

---

## 4. 处理流程

```
POST /api/clip
  │
  ├─ 1. 验证 URL
  ├─ 2. Puppeteer 打开页面
  ├─ 3. 提取 HTML → Mozilla Readability → Markdown
  ├─ 4. 截取首屏 → PNG → 保存到 Vault assets/
  ├─ 5. 组装 Markdown（frontmatter + 截图 + 正文）
  └─ 6. 写入 Vault 收件箱文件夹
```

### 4.1 media 类型判断

| URL 特征 | media 值 |
|----------|----------|
| 默认（含 text/html 响应） | `article` |
| 直接图片链接（.png/.jpg/.gif/.webp 等） | `image` |
| 视频平台域名（youtube.com, bilibili.com 等） | `video` |

判断逻辑：先看 URL 后缀，再看域名匹配，默认 fallback 为 `article`。

---

## 5. 输出格式

### 5.1 Markdown 文件结构

```markdown
---
title: "深度学习入门指南"
type: ...
aliases: []
created: 2026-06-06T14:32:00+08:00
updated: 2026-06-06T14:32:00+08:00
sources: ["https://example.com/deep-learning-guide"]
tags: [clippings, example.com]
media: article
domain: example.com
screenshot: assets/2026-06-06T14-32-00.png
---

![[assets/2026-06-06T14-32-00.png]]

> 原文：[深度学习入门指南](https://example.com/deep-learning-guide)
> 收藏时间：2026-06-06 14:32

正文 Markdown 内容...
```

### 5.2 Frontmatter 字段约定

**用户已有字段（保持不动）：**

| 字段 | 来源 |
|------|------|
| `title` | 网页 `<title>` 或分享传入的 title |
| `type` | 用户自行维护，Collapsar 不写入 |
| `aliases` | 留空 `[]` |
| `created` | 收藏时间，ISO 8601 |
| `updated` | 初始等于 created |
| `sources` | 原始 URL 数组 |
| `tags` | `["clippings", "<domain>"]` |

**Collapsar 补充字段：**

| 字段 | 说明 | 枚举值 |
|------|------|--------|
| `media` | 内容媒体类型 | `article` \| `image` \| `video` |
| `domain` | 来源域名 | 从 URL 解析 |
| `screenshot` | 首屏截图路径 | Vault 内相对路径 |

### 5.3 文件命名

```
{ISO时间戳}-{标题前50字符(安全文件名)}.md
```

示例：`2026-06-06T14-32-00-深度学习入门指南.md`

以时间戳开头确保 Obsidian 默认文件名排序即按收藏时间排序。

### 5.4 Vault 目录结构

```
MyVault/
├── 收件箱/
│   ├── 2026-06-06T14-32-00-深度学习入门指南.md
│   ├── 2026-06-06T15-10-00-某篇博客文章.md
│   └── assets/
│       ├── 2026-06-06T14-32-00.png
│       └── 2026-06-06T15-10-00.png
└── ...
```

截图与 Markdown 文件名一一对应，通过 Obsidian Wiki 链接 `![[assets/xxx.png]]` 嵌入。

---

## 6. 配置

配置文件路径：`~/collapsar/config.json`

```json
{
  "vault": {
    "path": "C:/Users/xxx/Documents/Obsidian/MyVault",
    "inbox": "收件箱",
    "assets": "收件箱/assets"
  },
  "server": {
    "port": 3009
  }
}
```

| 字段 | 说明 |
|------|------|
| `vault.path` | Obsidian Vault 根目录的绝对路径 |
| `vault.inbox` | 收件箱文件夹名（相对于 Vault 根） |
| `vault.assets` | 截图存放文件夹（相对于 Vault 根） |
| `server.port` | 后端监听端口 |

后续云端部署时扩展配置段。

---

## 7. PWA 行为

- 注册为 Web Share Target，接收 `text/plain` 和 URL
- 无可见 UI（分享后直接跳转至空白确认页）
- Service Worker 仅用于注册 Share Target 和基础离线缓存
- 可添加到手机主屏幕，作为"App"图标存在

### 7.1 manifest.json 核心字段

```json
{
  "name": "Collapsar",
  "short_name": "Collapsar",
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

---

## 8. 错误处理

| 场景 | 处理方式 |
|------|----------|
| URL 无法访问 | 静默失败，不做重试 |
| 正文提取失败 | 仅保存链接 + 元信息，正文区写入 `> 无法提取正文` |
| 截图失败 | `screenshot` 字段留空，Markdown 中不含截图 |
| Vault 路径不存在 | 启动时校验并报错，拒绝启动 |
| Puppeteer 超时（>30s） | 放弃截图，正文能提取多少保存多少 |

---

## 9. 后续迭代方向

1. **云端中转**：后端部署到云服务器，搭配队列和数据库，实现离线暂存和跨设备同步
2. **七牛云集成**：需要时恢复，将截图上传到七牛云 CDN
3. **多 Vault 支持**：按规则将内容分发到不同收件箱文件夹
4. **Telegram Bot**：作为移动端的补充分享通道

---

## 10. 技术选型

| 层面 | 选择 | 原因 |
|------|------|------|
| 运行时 | Node.js 22+ | Puppeteer 原生支持 |
| 语言 | TypeScript strict | 全栈类型安全 |
| 后端框架 | Fastify | 轻量高性能，原生 TypeScript |
| PWA 框架 | Svelte + Vite | 编译后极小体积 |
| 包管理 | pnpm workspaces | Monorepo 原生支持 |
| 正文提取 | @mozilla/readability | 业界标准 |
| 截图 | Puppeteer | 无头 Chromium，截图质量最好 |
| Markdown 生成 | turndown | HTML → Markdown |
