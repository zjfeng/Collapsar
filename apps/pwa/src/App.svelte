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
