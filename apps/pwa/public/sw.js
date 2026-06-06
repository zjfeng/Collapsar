self.addEventListener("install", () => {
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(self.clients.claim());
});

// 接收 share_target 的 POST 请求，转发为 JSON 到后端
self.addEventListener("fetch", (event) => {
  const url = new URL(event.request.url);

  if (url.pathname === "/api/clip" && event.request.method === "POST") {
    event.respondWith(
      (async () => {
        try {
          const formData = await event.request.formData();
          const sharedUrl = formData.get("url") || formData.get("text") || "";
          const sharedTitle = formData.get("title") || "";

          const response = await fetch("/api/clip", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              url: String(sharedUrl),
              title: String(sharedTitle),
            }),
          });

          // 处理后重定向到确认页
          if (response.ok) {
            return Response.redirect("/?saved=1", 303);
          }
          return Response.redirect("/?error=1", 303);
        } catch {
          return Response.redirect("/?error=1", 303);
        }
      })(),
    );
  }
});
