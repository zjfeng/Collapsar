import type { FastifyInstance, FastifyPluginOptions } from "fastify";
import type { CollapsarConfig } from "@collapsar/shared";

interface ClipRouteOptions extends FastifyPluginOptions {
  config: CollapsarConfig;
}

export async function clipRoute(
  _app: FastifyInstance,
  _opts: ClipRouteOptions,
): Promise<void> {
  // Will be implemented in Task 8
}
