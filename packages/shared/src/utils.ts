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
    .replace(/^-+/, "")             // 去掉开头短横线
    .replace(/[.\s]+$/, "")         // 去掉末尾句点和空格
    .slice(0, 50)                   // 截断
    .replace(/-$/, "")              // 去掉末尾短横线
    || "untitled";                  // 空标题 fallback
}

/**
 * 获取时间戳（本地时区），用于文件名
 * 格式: YYYY-MM-DDTHH-mm-ss
 */
export function formatTimestampFile(): string {
  const now = new Date();
  const y = now.getFullYear();
  const mo = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  const hh = String(now.getHours()).padStart(2, "0");
  const mm = String(now.getMinutes()).padStart(2, "0");
  const ss = String(now.getSeconds()).padStart(2, "0");
  return `${y}-${mo}-${d}T${hh}-${mm}-${ss}`;
}

/**
 * 获取 ISO 8601 时间戳，用于 frontmatter
 */
export function formatTimestampISO(): string {
  const now = new Date();
  const y = now.getFullYear();
  const mo = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  const hh = String(now.getHours()).padStart(2, "0");
  const mm = String(now.getMinutes()).padStart(2, "0");
  const ss = String(now.getSeconds()).padStart(2, "0");
  const ms = String(now.getMilliseconds()).padStart(3, "0");
  const offset = -now.getTimezoneOffset();
  const sign = offset >= 0 ? "+" : "-";
  const oh = String(Math.floor(Math.abs(offset) / 60)).padStart(2, "0");
  const om = String(Math.abs(offset) % 60).padStart(2, "0");
  return `${y}-${mo}-${d}T${hh}:${mm}:${ss}.${ms}${sign}${oh}:${om}`;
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

    // 再检查是否是视频平台域名（后缀匹配，覆盖子域名）
    const hostname = url.hostname.replace(/^www\./, "");
    if (VIDEO_DOMAINS.has(hostname) ||
        hostname.endsWith(".youtube.com") ||
        hostname.endsWith(".bilibili.com") ||
        hostname.endsWith(".vimeo.com")) {
      return "video";
    }

    return "article";
  } catch {
    return "article";
  }
}
