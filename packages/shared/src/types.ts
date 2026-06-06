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
