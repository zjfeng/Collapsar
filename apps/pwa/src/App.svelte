<script lang="ts">
  let url = $state("");
  let title = $state("");
  let status: "idle" | "saved" | "error" | "sending" = $state("idle");
  let file: File | null = $state(null);

  if (typeof window !== "undefined") {
    const params = new URLSearchParams(window.location.search);
    if (params.has("saved")) status = "saved";
    else if (params.has("error")) status = "error";
  }

  async function handleSubmit(e: Event) {
    e.preventDefault();
    status = "sending";

    try {
      // 图片上传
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

      // URL 收藏
      if (!url.trim()) return;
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

  function handleFileChange(e: Event) {
    const input = e.target as HTMLInputElement;
    if (input.files?.[0]) {
      file = input.files[0];
      url = "";
      title = "";
      handleSubmit(new Event("submit"));
    }
  }

  function clearFile() {
    file = null;
  }

  async function handlePaste() {
    try {
      const text = await navigator.clipboard.readText();
      if (text && /^https?:\/\//i.test(text.trim()) && !url && !file) {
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
      <p class="hint">粘贴链接或上传截图</p>

      <form onsubmit={handleSubmit} class="clip-form">
        <div class="input-group">
          <input
            type="url"
            bind:value={url}
            onfocus={handlePaste}
            placeholder="https://..."
            class="url-input"
            disabled={!!file}
          />
        </div>
        <div class="input-group">
          <input
            type="text"
            bind:value={title}
            placeholder="标题（可选）"
            class="title-input"
            disabled={!!file}
          />
        </div>

        {#if !file}
          <div class="actions">
            <button type="submit" disabled={!url.trim()} class="submit-btn">收藏链接</button>
            <label class="upload-btn">
              📷 上传截图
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
  .message {
    text-align: center;
    padding: 32px;
  }
  .icon {
    font-size: 48px;
    display: block;
    margin-bottom: 16px;
  }
  p { margin: 4px 0; font-size: 18px; }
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
  .input-group {
    width: 100%;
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
  .url-input:disabled,
  .title-input:disabled {
    opacity: 0.4;
  }
  .url-input::placeholder,
  .title-input::placeholder {
    color: #555;
  }
  .actions {
    display: flex;
    gap: 10px;
    margin-top: 4px;
  }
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
  .submit-btn:disabled {
    background: #333;
    color: #666;
    cursor: not-allowed;
  }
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
  .file-name {
    font-size: 13px;
    color: #4ade80;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .clear-btn {
    background: none;
    border: none;
    color: #f87171;
    font-size: 16px;
    cursor: pointer;
    padding: 4px 8px;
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
