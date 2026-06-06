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
  if (!config.vault) {
    throw new Error("config.vault 是必填项");
  }
  if (!config.vault.path) {
    throw new Error("config.vault.path 是必填项");
  }
  if (!config.vault.inbox) {
    throw new Error("config.vault.inbox 是必填项");
  }
  if (!config.vault.assets) {
    throw new Error("config.vault.assets 是必填项");
  }
  if (!config.server) {
    throw new Error("config.server 是必填项");
  }
  if (!config.server.port || config.server.port < 1) {
    throw new Error("config.server.port 必须是有效端口号");
  }
}
