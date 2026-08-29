package com.collapsar

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlin.concurrent.thread

class ShareReceiver : Activity() {

    private val CURRENT_VERSION = 16
    private var backendBase = "http://192.168.0.104:3009"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backendBase = loadBackendUrl()

        try {
            val action = intent?.action
            if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE) {
                showMinimal("📥 暂存中...")
                handleShare(intent)
            } else {
                // 检查剪贴板是否有链接
                val clipUrl = getClipboardUrl()
                if (clipUrl != null) {
                    showClipDetected(clipUrl)
                } else {
                    showMainScreen()
                }
                checkForUpdate()
            }
        } catch (e: Exception) {
            setContentView(TextView(this).apply {
                text = "❌ 出错\n${e.javaClass.simpleName}\n${e.message ?: ""}"
                textSize = 14f
                setTextColor(Color.rgb(0xf8, 0x71, 0x71))
                gravity = Gravity.CENTER
                setBackgroundColor(Color.rgb(0x1a, 0x1a, 0x2e))
                setPadding(40, 40, 40, 40)
            })
        }
    }

    // ==================== 主界面 ====================

    private var serverOnline = false

    private fun showMainScreen() {
        val count = getQueueSize()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x0d, 0x0d, 0x1a))
            setPadding(0, 0, 0, 0)
        }

        // === 顶部标题栏 ===
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(0x12, 0x12, 0x24))
            setPadding(0, 48, 0, 20)
        }
        header.addView(TextView(this).apply {
            text = "🕳️"
            textSize = 40f; gravity = Gravity.CENTER
        })
        header.addView(TextView(this).apply {
            text = "Collapsar"
            textSize = 20f
            setTextColor(Color.rgb(0xe2, 0xa0, 0x3f))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        })
        header.addView(TextView(this).apply {
            text = "信息坍缩 · 价值奇点"
            textSize = 12f
            setTextColor(Color.rgb(0x7c, 0x3a, 0xed))
            gravity = Gravity.CENTER
            setPadding(0, 2, 0, 8)
        })
        // 服务状态行
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val dot = TextView(this).apply {
            text = "⚫"
            textSize = 10f
            setPadding(0, 0, 6, 0)
        }
        statusRow.addView(dot)
        statusRow.addView(TextView(this).apply {
            text = backendBase
            textSize = 10f
            setTextColor(Color.rgb(0x55, 0x55, 0x55))
        })
        header.addView(statusRow)
        root.addView(header)

        // 后台 ping 服务
        thread {
            serverOnline = try {
                val conn = URL("$backendBase/api/health").openConnection() as HttpURLConnection
                conn.connectTimeout = 2000; conn.readTimeout = 2000
                val ok = conn.responseCode == 200
                conn.disconnect(); ok
            } catch (_: Exception) { false }
            runOnUiThread {
                dot.text = if (serverOnline) "🟢" else "🔴"
            }
        }

        // === 内容区域 ===
        if (count > 0) {
            val actionBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(24, 20, 24, 12)
                setBackgroundColor(Color.rgb(0x12, 0x12, 0x24))
            }
            actionBar.addView(TextView(this).apply {
                text = "📦 待推送 · $count 条"
                textSize = 15f
                setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            actionBar.addView(TextView(this).apply {
                text = "全部推送 ▶"
                textSize = 13f
                setTextColor(Color.rgb(0xc4, 0xb5, 0xfd))
                setPadding(16, 8, 8, 8)
                setOnClickListener { pushAllItems() }
            })
            root.addView(actionBar)

            // 队列列表
            val scroll = ScrollView(this)
            val list = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 8, 16, 8)
                setBackgroundColor(Color.rgb(0x0d, 0x0d, 0x1a))
            }
            val items = getQueue()
            for (i in 0 until items.length()) {
                list.addView(makeQueueItem(items.getJSONObject(i), i))
            }
            scroll.addView(list)
            root.addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        } else {
            // 空状态
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.rgb(0x0d, 0x0d, 0x1a))
                setPadding(40, 60, 40, 60)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            empty.addView(TextView(this).apply {
                text = "📥"
                textSize = 48f; gravity = Gravity.CENTER
            })
            empty.addView(TextView(this).apply {
                text = "队列为空"
                textSize = 18f
                setTextColor(Color.rgb(0x88, 0x88, 0x88))
                gravity = Gravity.CENTER
                setPadding(0, 16, 0, 8)
            })
            empty.addView(TextView(this).apply {
                text = "在任意 App 中分享链接或图片\n选择 Collapsar 即可收藏"
                textSize = 13f
                setTextColor(Color.rgb(0x55, 0x55, 0x55))
                gravity = Gravity.CENTER
            })
            root.addView(empty)
        }

        // === 底部栏 ===
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(0x12, 0x12, 0x24))
            setPadding(0, 12, 0, 20)
        }
        footer.addView(TextView(this).apply {
            text = "⚙️"
            textSize = 18f
            setTextColor(Color.rgb(0x88, 0x88, 0x88))
            setPadding(24, 10, 16, 10)
            setOnClickListener { showSettingsDialog() }
        })
        footer.addView(TextView(this).apply {
            text = "📝 笔记"
            textSize = 14f
            setTextColor(Color.rgb(0xc4, 0xb5, 0xfd))
            setPadding(16, 10, 24, 10)
            setOnClickListener { showNoteDialog() }
        })
        footer.addView(TextView(this).apply {
            text = "关闭"
            textSize = 14f
            setTextColor(Color.rgb(0x66, 0x66, 0x66))
            setPadding(24, 10, 24, 10)
            setOnClickListener { finish() }
        })
        root.addView(footer)

        setContentView(root)
    }

    private fun makeQueueItem(item: JSONObject, index: Int): View {
        val itemType = item.optString("type", "url")
        val itemText = item.optString("text", "")
        val itemTitle = item.optString("title", "")
        val ts = item.optLong("timestamp", 0L)

        val isImg = itemType == "image"
        val emoji = if (isImg) "📷" else "🔗"
        val typeLabel = if (isImg) "图片" else "链接"
        val label = if (itemTitle.isNotBlank()) itemTitle.take(30) else itemText.take(40).ifBlank { "$typeLabel" }

        // 格式化时间
        val timeStr = if (ts > 0) {
            val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
            sdf.format(java.util.Date(ts))
        } else ""

        // 卡片容器
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x18, 0x18, 0x2a))
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 10
            }
            // 圆角模拟用上下边距 + background
        }

        // 类型标签行
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 12, 16, 0)
        }
        topRow.addView(TextView(this).apply {
            this.text = emoji
            this.textSize = 18f
            setPadding(0, 0, 10, 0)
        })
        topRow.addView(TextView(this).apply {
            this.text = typeLabel
            this.textSize = 11f
            setTextColor(if (isImg) Color.rgb(0xa7, 0x8b, 0xfa) else Color.rgb(0x7c, 0x3a, 0xed))
            setPadding(4, 2, 10, 2)
            setBackgroundColor(if (isImg) Color.argb(0x30, 0xa7, 0x8b, 0xfa) else Color.argb(0x30, 0x7c, 0x3a, 0xed))
        })
        if (timeStr.isNotBlank()) {
            topRow.addView(TextView(this).apply {
                this.text = timeStr
                this.textSize = 10f
                setTextColor(Color.rgb(0x55, 0x55, 0x55))
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                gravity = Gravity.END
            })
        }
        card.addView(topRow)

        // 内容行
        val contentRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 8, 8, 14)
        }
        val textView = TextView(this).apply {
            this.text = label
            this.textSize = 14f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        contentRow.addView(textView)

        // 删除按钮
        contentRow.addView(TextView(this).apply {
            this.text = "删除"
            this.textSize = 12f
            setTextColor(Color.rgb(0x88, 0x44, 0x44))
            setPadding(16, 6, 8, 6)
            setOnClickListener {
                removeFromQueue(index)
                showMainScreen()
            }
        })

        card.addView(contentRow)

        // 分割线
        card.addView(View(this).apply {
            setBackgroundColor(Color.rgb(0x20, 0x20, 0x35))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1)
        })

        return card
    }

    // ==================== 分享处理 ====================

    private fun handleShare(intent: Intent) {
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        val title = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val imageUri: Uri? = if (intent.clipData != null) {
            intent.clipData!!.getItemAt(0).uri
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

        // 提取纯 URL
        val cleanUrl = extractUrl(text ?: "")
        val itemTitle = title ?: ""

        thread {
            var sent = false
            try {
                sent = if (imageUri != null) tryUpload(imageUri)
                        else if (cleanUrl != null) trySendUrl(cleanUrl, itemTitle).first
                        else false
            } catch (_: Exception) {}

            if (sent) {
                if (cleanUrl != null) markClipped(cleanUrl)
                showMinimalResult("✅\n已收藏到 Obsidian")
            } else {
                // 存队列
                val item = JSONObject().apply {
                    put("type", if (imageUri != null) "image" else "url")
                    put("text", cleanUrl ?: text ?: "")
                    put("title", itemTitle)
                    put("timestamp", System.currentTimeMillis())
                    if (imageUri != null) {
                        put("imagePath", saveImageLocally(imageUri) ?: "")
                    }
                }
                addToQueue(item)
                showMinimalResult("📦\n已暂存 (${getQueueSize()} 条)")
            }
        }
    }

    private fun pushAllItems() {
        val items = getQueue()
        if (items.length() == 0) return

        showMinimal("⏳ 推送中 (0/${items.length()})...")

        thread {
            var success = 0
            var lastError = ""
            val failed = JSONArray()
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val result = try {
                    when (item.getString("type")) {
                        "url" -> {
                            val raw = item.getString("text")
                            val u = extractUrl(raw) ?: raw
                            if (isDuplicate(u)) {
                                Pair(true, "已收藏")  // 去重，跳过
                            } else {
                                val r = trySendUrl(u, item.optString("title"))
                                if (r.first) markClipped(u)
                                r
                            }
                        }
                        "image" -> tryUploadStored(item.getString("imagePath"))
                        else -> Pair(false, "未知类型")
                    }
                } catch (e: Exception) { Pair(false, e.message ?: "异常") }

                if (result.first) {
                    success++
                } else {
                    lastError = result.second
                    failed.put(item)
                }
                val p = i + 1
                runOnUiThread {
                    setContentView(TextView(this).apply {
                        text = "⏳ 推送中 ($p/${items.length()})\n成功 $success / 失败 ${p - success}"
                        textSize = 15f
                        setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                        gravity = Gravity.CENTER
                        setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
                    })
                }
            }
            saveQueue(failed)
            val total = items.length()
            runOnUiThread {
                setContentView(TextView(this).apply {
                    text = if (failed.length() == 0)
                        "✅ 全部成功 ($total 条)"
                    else
                        "⚠️ $success / $total 成功\n${failed.length()} 条失败已保留\n\n${lastError.take(60)}"
                    textSize = 15f
                    setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                    gravity = Gravity.CENTER
                    setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
                })
                Handler(Looper.getMainLooper()).postDelayed({ showMainScreen() }, 3000)
            }
        }
    }

    // ==================== 网络 ====================

    private fun trySendUrl(text: String, title: String?): Pair<Boolean, String> {
        return try {
            val payload = JSONObject().apply {
                put("url", text)
                if (!title.isNullOrBlank()) put("title", title)
            }.toString()
            val conn = (URL("$backendBase/api/clip").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
                connectTimeout = 5000; readTimeout = 5000
                outputStream.write(payload.toByteArray())
            }
            val ok = conn.responseCode in 200..299
            val msg = if (ok) "" else "HTTP ${conn.responseCode}"
            conn.disconnect()
            Pair(ok, msg)
        } catch (_: ConnectException) { Pair(false, "无法连接服务器 $backendBase") }
        catch (_: SocketTimeoutException) { Pair(false, "连接超时") }
        catch (e: Exception) { Pair(false, e.message ?: "网络错误") }
    }

    private fun tryUpload(uri: Uri): Boolean {
        return try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            doUpload(bytes, getFileName(uri)).first
        } catch (_: Exception) { false }
    }

    private fun tryUploadStored(imagePath: String): Pair<Boolean, String> {
        if (imagePath.isBlank()) return Pair(false, "图片路径为空")
        return try {
            val file = File(filesDir, imagePath)
            if (!file.exists()) return Pair(false, "图片文件不存在")
            val (ok, msg) = doUpload(file.readBytes(), imagePath)
            if (ok) file.delete()
            Pair(ok, msg)
        } catch (e: Exception) { Pair(false, e.message ?: "上传异常") }
    }

    private fun doUpload(bytes: ByteArray, filename: String): Pair<Boolean, String> {
        return try {
            val boundary = "Collapsar${System.currentTimeMillis()}"
            val conn = (URL("$backendBase/api/upload").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                doOutput = true
                connectTimeout = 5000; readTimeout = 10000
            }
            conn.outputStream.use { out ->
                out.write("--$boundary\r\n".toByteArray())
                out.write("Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\n".toByteArray())
                out.write("Content-Type: image/png\r\n\r\n".toByteArray())
                out.write(bytes)
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val ok = conn.responseCode in 200..299
            val msg = if (ok) "" else "HTTP ${conn.responseCode}"
            conn.disconnect()
            Pair(ok, msg)
        } catch (e: Exception) { Pair(false, e.message ?: "上传失败") }
    }

    // ==================== 本地存储 ====================

    private fun saveImageLocally(uri: Uri): String? {
        return try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val name = "img_${System.currentTimeMillis()}.png"
            File(filesDir, name).writeBytes(bytes); name
        } catch (_: Exception) { null }
    }

    private fun getFileName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && i >= 0) return c.getString(i) ?: "screenshot.png"
        }
        return "screenshot.png"
    }

    // ==================== 队列持久化 ====================

    private fun addToQueue(item: JSONObject) {
        val q = getQueue(); q.put(item); saveQueue(q)
    }

    private fun removeFromQueue(index: Int) {
        val q = getQueue()
        val nq = JSONArray()
        for (i in 0 until q.length()) {
            if (i != index) nq.put(q.getJSONObject(i))
        }
        saveQueue(nq)
    }

    private fun getQueue(): JSONArray {
        val json = getSharedPreferences("collapsar", MODE_PRIVATE)
            .getString("queue", "[]") ?: "[]"
        return try { JSONArray(json) } catch (_: Exception) { JSONArray() }
    }

    private fun saveQueue(q: JSONArray) {
        getSharedPreferences("collapsar", MODE_PRIVATE)
            .edit().putString("queue", q.toString()).apply()
    }

    private fun getQueueSize(): Int = getQueue().length()

    private fun loadBackendUrl(): String {
        return getSharedPreferences("collapsar", MODE_PRIVATE)
            .getString("backend", "http://192.168.0.104:3009") ?: "http://192.168.0.104:3009"
    }

    // ==================== 设置 ====================

    private fun showSettingsDialog() {
        val input = EditText(this).apply {
            setText(backendBase)
            textSize = 14f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            setBackgroundColor(Color.rgb(0x0d, 0x0d, 0x1a))
            setPadding(20, 16, 20, 16)
        }
        AlertDialog.Builder(this)
            .setTitle("⚙️ 服务器地址")
            .setMessage("当前: $backendBase")
            .setView(input)
            .setPositiveButton("保存") { _, _ ->
                val newUrl = input.text.toString().trim().trimEnd('/')
                if (newUrl.isNotBlank()) {
                    saveBackendUrl(newUrl)
                    backendBase = newUrl
                    showMainScreen() // 刷新界面以显示新地址
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun saveBackendUrl(url: String) {
        getSharedPreferences("collapsar", MODE_PRIVATE)
            .edit().putString("backend", url).apply()
    }

    // ==================== 快速笔记 ====================

    private fun showNoteDialog() {
        val input = EditText(this).apply {
            hint = "写点什么..."
            setHintTextColor(Color.rgb(0x55, 0x55, 0x55))
            textSize = 15f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            setBackgroundColor(Color.rgb(0x0d, 0x0d, 0x1a))
            setPadding(20, 16, 20, 16)
            minLines = 3
            gravity = Gravity.TOP
        }
        AlertDialog.Builder(this)
            .setTitle("📝 快速笔记")
            .setView(input)
            .setPositiveButton("保存") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotBlank()) {
                    thread {
                        try {
                            val payload = JSONObject().apply { put("text", text) }.toString()
                            val conn = URL("$backendBase/api/note").openConnection() as HttpURLConnection
                            conn.requestMethod = "POST"
                            conn.setRequestProperty("Content-Type", "application/json")
                            conn.doOutput = true
                            conn.connectTimeout = 5000; conn.readTimeout = 5000
                            conn.outputStream.write(payload.toByteArray())
                            val ok = conn.responseCode in 200..299
                            conn.disconnect()
                            runOnUiThread {
                                Toast.makeText(this, if (ok) "已保存" else "保存失败", Toast.LENGTH_SHORT).show()
                            }
                        } catch (_: Exception) {
                            runOnUiThread {
                                Toast.makeText(this, "网络错误，请稍后重试", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    // ==================== 去重 ====================

    private fun isDuplicate(url: String): Boolean {
        val set = getClippedUrls()
        return set.contains(url) || set.contains(url.removeSuffix("/"))
    }

    private fun markClipped(url: String) {
        val set = getClippedUrls().toMutableSet()
        set.add(url)
        set.add(url.removeSuffix("/"))
        getSharedPreferences("collapsar", MODE_PRIVATE)
            .edit().putStringSet("clipped_urls", set).apply()
    }

    private fun getClippedUrls(): Set<String> {
        return getSharedPreferences("collapsar", MODE_PRIVATE)
            .getStringSet("clipped_urls", emptySet()) ?: emptySet()
    }

    // ==================== 剪贴板检测 ====================

    private fun extractUrl(text: String): String? {
        if (text.startsWith("http://") || text.startsWith("https://")) return text
        val match = Regex("https?://[^\\s]+").find(text)
        return match?.value
    }

    private fun getClipboardUrl(): String? {
        return try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            val clip = cm.primaryClip ?: return null
            if (clip.itemCount == 0) return null
            val text = clip.getItemAt(0).text?.toString()?.trim() ?: return null
            // 提取 URL
            if (text.startsWith("http://") || text.startsWith("https://")) return text
            val match = Regex("https?://[^\\s]+").find(text)
            match?.value
        } catch (_: Exception) { null }
    }

    private fun showClipDetected(clipUrl: String) {
        val host = try { java.net.URI(clipUrl).host } catch (_: Exception) { clipUrl }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(0x0d, 0x0d, 0x1a))
            setPadding(0, 0, 0, 0)
        }

        // 标题
        root.addView(TextView(this).apply {
            text = "🔗"
            textSize = 48f; gravity = Gravity.CENTER
            setPadding(0, 80, 0, 0)
        })
        root.addView(TextView(this).apply {
            text = "检测到链接"
            textSize = 20f
            setTextColor(Color.rgb(0x4a, 0xde, 0x80))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 4)
        })

        // 来源域名
        root.addView(TextView(this).apply {
            text = host
            textSize = 16f
            setTextColor(Color.rgb(0xe2, 0xa0, 0x3f))
            gravity = Gravity.CENTER
            setPadding(24, 16, 24, 4)
            setBackgroundColor(Color.rgb(0x18, 0x18, 0x2a))
        })

        // URL 预览
        root.addView(TextView(this).apply {
            text = if (clipUrl.length > 50) clipUrl.take(50) + "..." else clipUrl
            textSize = 12f
            setTextColor(Color.rgb(0x88, 0x88, 0x88))
            gravity = Gravity.CENTER
            setPadding(24, 4, 24, 20)
        })

        // 标题输入
        val titleInput = EditText(this).apply {
            hint = "标题（可选）"
            setHintTextColor(Color.rgb(0x55, 0x55, 0x55))
            textSize = 14f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            setBackgroundColor(Color.rgb(0x12, 0x12, 0x24))
            setPadding(16, 12, 16, 12)
            layoutParams = LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.8).toInt(),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(titleInput)

        // 按钮
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 0)
        }
        btnRow.addView(TextView(this).apply {
            text = "🚀 一键收藏"
            textSize = 16f; setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(0x7c, 0x3a, 0xed))
            setPadding(32, 14, 32, 14)
            setOnClickListener {
                thread {
                    try {
                        val payload = org.json.JSONObject().apply {
                            put("url", clipUrl)
                            val t = titleInput.text.toString().trim()
                            if (t.isNotBlank()) put("title", t)
                        }.toString()
                        val conn = java.net.URL("$backendBase/api/clip").openConnection() as java.net.HttpURLConnection
                        conn.requestMethod = "POST"
                        conn.setRequestProperty("Content-Type", "application/json")
                        conn.doOutput = true
                        conn.connectTimeout = 5000; conn.readTimeout = 5000
                        conn.outputStream.write(payload.toByteArray())
                        val ok = conn.responseCode in 200..299
                        conn.disconnect()
                        if (ok) markClipped(clipUrl)
                        runOnUiThread {
                            if (ok) showMinimalResult("✅\n已收藏到 Obsidian")
                            else showMinimalResult("❌\n收藏失败")
                        }
                    } catch (_: Exception) {
                        runOnUiThread { showMinimalResult("❌\n网络错误") }
                    }
                }
            }
        })
        btnRow.addView(TextView(this).apply {
            text = "  查看队列"
            textSize = 14f
            setTextColor(Color.rgb(0x88, 0x88, 0x88))
            setPadding(20, 8, 8, 8)
            setOnClickListener { showMainScreen() }
        })
        root.addView(btnRow)

        // 刷新按钮
        root.addView(TextView(this).apply {
            text = "重新检测剪贴板"
            textSize = 12f
            setTextColor(Color.rgb(0x55, 0x55, 0x55))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
            setOnClickListener {
                val url = getClipboardUrl()
                if (url != null) showClipDetected(url)
                else showMainScreen()
            }
        })

        setContentView(root)
    }

    // ==================== UI 辅助 ====================

    private fun showMinimal(msg: String) {
        setContentView(TextView(this).apply {
            text = msg; textSize = 18f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
        })
    }

    private fun showMinimalResult(msg: String) {
        runOnUiThread {
            setContentView(TextView(this).apply {
                text = msg; textSize = 18f
                setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
            })
            Handler(Looper.getMainLooper()).postDelayed({ finish() }, 2000)
        }
    }

    // ==================== 在线更新 ====================

    private fun checkForUpdate() {
        thread {
            try {
                val conn = URL("$backendBase/api/update").openConnection() as HttpURLConnection
                conn.connectTimeout = 3000; conn.readTimeout = 3000
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val json = JSONObject(body)
                val serverVersion = json.getInt("versionCode")
                val versionName = json.optString("versionName", "")

                if (serverVersion > CURRENT_VERSION) {
                    runOnUiThread {
                        AlertDialog.Builder(this@ShareReceiver)
                            .setTitle("发现新版本")
                            .setMessage("v$versionName 可用，是否下载更新？")
                            .setPositiveButton("下载") { _, _ -> downloadUpdate(json) }
                            .setNegativeButton("稍后", null)
                            .show()
                    }
                }
            } catch (_: Exception) {
                // 网络不通，静默跳过
            }
        }
    }

    private fun downloadUpdate(json: JSONObject) {
        val url = json.optString("apkUrl", "")
        if (url.isBlank()) return

        val fullUrl = if (url.startsWith("http")) url else "$backendBase$url"
        val apkFile = File(externalCacheDir, "collapsar-update.apk")

        val tv = TextView(this).apply {
            text = "⬇️\n下载中..."
            textSize = 18f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
        }
        setContentView(tv)

        thread {
            try {
                val conn = URL(fullUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 5000; conn.readTimeout = 30000
                val input = conn.inputStream
                val output = FileOutputStream(apkFile)
                val buffer = ByteArray(8192)
                var bytes: Int; var total = 0
                while (input.read(buffer).also { bytes = it } != -1) {
                    output.write(buffer, 0, bytes)
                    total += bytes
                }
                output.close(); input.close(); conn.disconnect()

                // 触发安装
                val apkUri = FileProvider.getUriForFile(
                    this, "${packageName}.fileprovider", apkFile
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
            } catch (e: Exception) {
                runOnUiThread {
                    setContentView(TextView(this).apply {
                        text = "❌\n下载失败\n${e.message?.take(40)}"
                        textSize = 14f
                        setTextColor(Color.rgb(0xf8, 0x71, 0x71))
                        gravity = Gravity.CENTER
                        setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
                    })
                    Handler(Looper.getMainLooper()).postDelayed({ showMainScreen() }, 2500)
                }
            }
        }
    }
}
