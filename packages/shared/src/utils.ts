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
