<script lang="ts">
  let url = $state("");
  let title = $state("");
  let status: "idle" | "saved" | "error" | "sending" | "detected" = $state("idle");
  let file: File | null = $state(null);
  let detectedText = $state("");

  // 页面加载时自动检测剪贴板
  if (typeof window !== "undefined") {
    const params = new URLSearchParams(window.location.search);
    if (params.has("saved")) status = "saved";
    else if (params.has("error")) status = "error";
    else autoDetectClipboard();
  }

  async function autoDetectClipboard() {
    try {
      const text = await navigator.clipboard.readText();
      if (!text?.trim()) return;
      const extracted = extractUrl(text.trim());
      if (extracted) {
        url = extracted;
        detectedText = text.trim();
        status = "detected";
      }
    } catch {
      // 剪贴板权限未授予，等待用户手动操作
    }
  }

  function extractUrl(text: string): string | null {
    // 如果整段文本就是 URL
    if (/^https?:\/\//i.test(text)) return text;
    // 尝试从文本中提取第一个 URL
    const match = text.match(/https?:\/\/[^\s]+/);
    return match ? match[0] : null;
  }

  async function handleClip() {
    status = "sending";
    try {
      const res = await fetch("/api/clip", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ url: url.trim(), title: title || undefined }),
      });
      if (res.ok) {
        url = ""; title = ""; detectedText = "";
        status = "saved";
        setTimeout(() => (status = "idle"), 3000);
      } else {
        status = "error";
      }
    } catch {
      status = "error";
    }
  }

  async function handleSubmit(e: Event) {
    e.preventDefault();
    status = "sending";
    try {
      if (file) {
        const formData = new FormData();
        formData.append("file", file);
        const res = await fetch("/api/upload", { method: "POST", body: formData });
        if (res.ok) {
          file = null;
          status = "saved";
          setTimeout(() => (status = "idle"), 3000);
        } else {
          status = "error";
        }
        return;
      }
      if (!url.trim()) return;
      await handleClip();
    } catch {
      status = "error";
    }
  }

  function handleFileChange(e: Event) {
    const input = e.target as HTMLInputElement;
    if (input.files?.[0]) {
      file = input.files[0];
      url = ""; title = ""; detectedText = "";
      handleSubmit(new Event("submit"));
    }
  }

  function clearFile() { file = null; }

  async function pasteFromClipboard() {
    try {
      const text = await navigator.clipboard.readText();
      if (!text?.trim()) return;
      const extracted = extractUrl(text.trim());
      if (extracted) {
        url = extracted;
        detectedText = text.trim();
        status = "detected";
      }
    } catch {
      // 权限不足，手动输入
    }
  }

  function reset() {
    url = ""; title = ""; detectedText = "";
    status = "idle";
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
      <p>收藏失败</p>
      <button class="retry" onclick={reset}>重试</button>
    </div>
  {:else if status === "detected" && url}
    <!-- 剪贴板检测到链接，一键收藏 -->
    <div class="detected-view">
      <span class="icon">🔗</span>
      <h2>检测到链接</h2>
      <div class="url-preview">{new URL(url).hostname}</div>
      <p class="url-text">{url.length > 60 ? url.slice(0, 60) + "..." : url}</p>

      <input
        type="text"
        bind:value={title}
        placeholder="标题（可选）"
        class="title-input"
      />

      <div class="detected-actions">
        <button class="clip-btn" onclick={handleClip}>🚀 一键收藏</button>
        <button class="cancel-btn" onclick={reset}>取消</button>
      </div>
    </div>
  {:else}
    <!-- 手动输入模式 -->
    <div class="form-wrapper">
      <span class="icon">📥</span>
      <h2>Collapsar</h2>

      <button class="paste-btn" onclick={pasteFromClipboard}>
        📋 识别剪贴板链接
      </button>

      <div class="divider"><span>或手动输入</span></div>

      <form onsubmit={handleSubmit} class="clip-form">
        <input
          type="url"
          bind:value={url}
          placeholder="https://..."
          class="url-input"
          disabled={!!file}
        />
        <input
          type="text"
          bind:value={title}
          placeholder="标题（可选）"
          class="title-input"
          disabled={!!file}
        />

        {#if !file}
          <div class="actions">
            <button type="submit" disabled={!url.trim()} class="submit-btn">收藏链接</button>
            <label class="upload-btn">
              📷 截图
              <input type="file" accept="image/*" onchange={handleFileChange} hidden />
            </label>
          </div>
        {:else}
          <div class="file-preview">
            <span class="file-name">📄 {file.name}</span>
            <button type="button" class="clear-btn" onclick={clearFile}>✕</button>
          </div>
        {/if}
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
  .message { text-align: center; padding: 32px; }
  .icon { font-size: 48px; display: block; margin-bottom: 16px; }
  p { margin: 4px 0; font-size: 18px; }
  .saved p { color: #4ade80; }
  .error p { color: #f87171; }

  /* 检测到链接视图 */
  .detected-view {
    text-align: center;
    padding: 32px 24px;
    max-width: 360px;
    width: 100%;
  }
  .detected-view h2 {
    color: #4ade80;
    margin: 8px 0 4px;
    font-size: 20px;
  }
  .url-preview {
    margin: 12px 0 4px;
    padding: 8px 16px;
    background: #16213e;
    border-radius: 8px;
    color: #e2a03f;
    font-size: 14px;
    font-weight: 600;
  }
  .url-text {
    font-size: 12px;
    color: #a0a0b0;
    word-break: break-all;
    margin-bottom: 16px;
  }
  .title-input {
    width: 100%;
    padding: 12px 14px;
    border-radius: 8px;
    border: 1px solid #333;
    background: #0d1117;
    color: #c0c0d0;
    font-size: 15px;
    outline: none;
    box-sizing: border-box;
    margin-bottom: 16px;
  }
  .title-input:focus { border-color: #7c3aed; }
  .title-input::placeholder { color: #555; }
  .detected-actions {
    display: flex;
    gap: 10px;
  }
  .clip-btn {
    flex: 2;
    padding: 14px;
    border-radius: 8px;
    border: none;
    background: #7c3aed;
    color: white;
    font-size: 16px;
    font-weight: 600;
    cursor: pointer;
  }
  .cancel-btn {
    flex: 1;
    padding: 14px;
    border-radius: 8px;
    border: 1px solid #555;
    background: transparent;
    color: #888;
    font-size: 14px;
    cursor: pointer;
  }

  /* 手动输入 */
  .form-wrapper {
    text-align: center;
    padding: 24px;
    max-width: 360px;
    width: 100%;
  }
  .form-wrapper h2 { color: #e2a03f; margin: 8px 0 4px; font-size: 22px; }
  .paste-btn {
    width: 100%;
    padding: 14px;
    border-radius: 8px;
    border: 1px dashed #7c3aed;
    background: rgba(124, 58, 237, 0.1);
    color: #c4b5fd;
    font-size: 15px;
    cursor: pointer;
    margin-bottom: 16px;
    font-weight: 500;
  }
  .divider {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 16px;
    color: #555;
    font-size: 12px;
  }
  .divider::before, .divider::after {
    content: "";
    flex: 1;
    height: 1px;
    background: #333;
  }
  .clip-form { display: flex; flex-direction: column; gap: 10px; }
  .url-input {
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
  .url-input:focus { border-color: #7c3aed; }
  .url-input:disabled { opacity: 0.4; }
  .url-input::placeholder { color: #555; }
  .actions { display: flex; gap: 10px; margin-top: 4px; }
  .submit-btn {
    flex: 1;
    padding: 12px;
    border-radius: 8px;
    border: none;
    background: #7c3aed;
    color: white;
    font-size: 15px;
    font-weight: 600;
    cursor: pointer;
  }
  .submit-btn:disabled { background: #333; color: #666; cursor: not-allowed; }
  .upload-btn {
    flex: 1;
    padding: 12px;
    border-radius: 8px;
    border: 1px dashed #555;
    background: transparent;
    color: #a0a0b0;
    font-size: 14px;
    cursor: pointer;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 4px;
  }
  .file-preview {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 10px 14px;
    border-radius: 8px;
    background: #16213e;
    border: 1px solid #333;
  }
  .file-name { font-size: 13px; color: #4ade80; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .clear-btn { background: none; border: none; color: #f87171; font-size: 16px; cursor: pointer; padding: 4px 8px; }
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
