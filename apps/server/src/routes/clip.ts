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

    // 自动补全协议
    let normalizedUrl = url.trim();
    if (!/^https?:\/\//i.test(normalizedUrl)) {
      normalizedUrl = `https://${normalizedUrl}`;
    }

    // 验证 URL 格式
    try {
      new URL(normalizedUrl);
    } catch {
      return reply.status(400).send({
        status: "error",
        message: "url 格式无效",
      });
    }

    // 异步处理，不阻塞响应
    runPipeline({ url: normalizedUrl, title }, config).catch((err) => {
      app.log.error({ err, url: normalizedUrl }, "Clip pipeline failed");
    });

    return reply.status(202).send({ status: "accepted" });
  });
}
