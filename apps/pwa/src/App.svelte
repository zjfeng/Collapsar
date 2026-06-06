<script lang="ts">
  let url = $state("");
  let title = $state("");
  let status: "idle" | "saved" | "error" | "sending" = $state("idle");

  if (typeof window !== "undefined") {
    const params = new URLSearchParams(window.location.search);
    if (params.has("saved")) status = "saved";
    else if (params.has("error")) status = "error";
  }

  async function handleSubmit(e: Event) {
    e.preventDefault();
    if (!url.trim()) return;

    status = "sending";
    try {
      const res = await fetch("/api/clip", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ url: url.trim(), title: title.trim() || undefined }),
      });
      if (res.ok) {
        url = "";
        title = "";
        status = "saved";
        setTimeout(() => (status = "idle"), 3000);
      } else {
        status = "error";
      }
    } catch {
      status = "error";
    }
  }

  async function handlePaste() {
    try {
      const text = await navigator.clipboard.readText();
      if (text && /^https?:\/\//i.test(text.trim()) && !url) {
        url = text.trim();
      }
    } catch {
      // clipboard not available
    }
  }
</script>

<div class="container">
  {#if status === "sending"}
    <div class="message">
      <span class="icon">⏳</span>
      <p>正在收藏...</p>
    </div>
  {:else if status === "saved"}
    <div class="message saved">
      <span class="icon">✅</span>
      <p>已收藏到 Obsidian</p>
    </div>
  {:else if status === "error"}
    <div class="message error">
      <span class="icon">❌</span>
      <p>收藏失败，请稍后重试</p>
      <button class="retry" onclick={() => (status = "idle")}>重试</button>
    </div>
  {:else}
    <div class="form-wrapper">
      <span class="icon">📥</span>
      <h2>Collapsar</h2>
      <p class="hint">粘贴链接，收藏到 Obsidian</p>

      <form onsubmit={handleSubmit} class="clip-form">
        <input
          type="url"
          bind:value={url}
          onfocus={handlePaste}
          placeholder="https://..."
          class="url-input"
          autofocus
        />
        <input
          type="text"
          bind:value={title}
          placeholder="标题（可选）"
          class="title-input"
        />
        <button type="submit" disabled={!url.trim()} class="submit-btn">
          收藏
        </button>
      </form>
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
  .saved p { color: #4ade80; }
  .error p { color: #f87171; }

  .form-wrapper {
    text-align: center;
    padding: 24px;
    max-width: 360px;
    width: 100%;
  }
  .form-wrapper h2 {
    color: #e2a03f;
    margin: 8px 0 4px;
    font-size: 22px;
  }
  .hint {
    font-size: 13px;
    color: #a0a0b0;
    margin: 0 0 20px;
  }
  .clip-form {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .url-input,
  .title-input {
    padding: 12px 14px;
    border-radius: 8px;
    border: 1px solid #333;
    background: #0d1117;
    color: #c0c0d0;
    font-size: 15px;
    outline: none;
    width: 100%;
    box-sizing: border-box;
  }
  .url-input:focus,
  .title-input:focus {
    border-color: #7c3aed;
  }
  .url-input::placeholder,
  .title-input::placeholder {
    color: #555;
  }
  .submit-btn {
    padding: 12px;
    border-radius: 8px;
    border: none;
    background: #7c3aed;
    color: white;
    font-size: 16px;
    font-weight: 600;
    cursor: pointer;
  }
  .submit-btn:disabled {
    background: #333;
    color: #666;
    cursor: not-allowed;
  }
  .retry {
    margin-top: 12px;
    padding: 8px 20px;
    border-radius: 6px;
    border: 1px solid #555;
    background: transparent;
    color: #c0c0d0;
    font-size: 14px;
    cursor: pointer;
  }
</style>
