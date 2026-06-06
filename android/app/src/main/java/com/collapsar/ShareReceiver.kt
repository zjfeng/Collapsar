package com.collapsar

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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

    private val CURRENT_VERSION = 3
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
                showMainScreen()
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

    private fun showMainScreen() {
        val count = getQueueSize()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x1a, 0x1a, 0x2e))
            setPadding(40, 60, 40, 40)
        }

        // 滚动区域
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        // 图标
        val icon = TextView(this).apply {
            text = "🕳️"
            textSize = 56f; gravity = Gravity.CENTER
        }; content.addView(icon)

        // 标题
        content.addView(TextView(this).apply {
            text = "Collapsar"
            textSize = 24f
            setTextColor(Color.rgb(0xe2, 0xa0, 0x3f))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 4)
        })

        content.addView(TextView(this).apply {
            text = "信息坍缩 · 收入 Obsidian"
            textSize = 13f
            setTextColor(Color.rgb(0xa0, 0xa0, 0xb0))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        })

        // 服务状态
        content.addView(TextView(this).apply {
            text = "后端: $backendBase"
            textSize = 11f
            setTextColor(Color.rgb(0x66, 0x66, 0x66))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 20)
        })

        // 队列统计
        if (count > 0) {
            content.addView(TextView(this).apply {
                text = "📦 $count 条待推送"
                textSize = 18f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 12)
            })

            // 推送全部按钮
            content.addView(makeButton("🚀 推送全部", Color.rgb(0x7c, 0x3a, 0xed)) {
                pushAllItems()
            })

            // 队列列表
            val items = getQueue()
            for (i in 0 until items.length()) {
                content.addView(makeQueueItem(items.getJSONObject(i), i))
            }

            content.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 16)
            })
        } else {
            content.addView(TextView(this).apply {
                text = "队列为空\n分享链接或图片时选择 Collapsar"
                textSize = 14f
                setTextColor(Color.rgb(0x88, 0x88, 0x88))
                gravity = Gravity.CENTER
                setPadding(0, 20, 0, 20)
            })
        }

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // 底部按钮栏
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 0)
        }
        bar.addView(makeButton("✕ 关闭", Color.TRANSPARENT) { finish() })
        root.addView(bar)

        setContentView(root)
    }

    private fun makeQueueItem(item: JSONObject, index: Int): View {
        val itemType = item.optString("type", "url")
        val itemText = item.optString("text", "").take(50)
        val itemTitle = item.optString("title", "")
        val emoji = if (itemType == "image") "📷" else "🔗"
        val label = if (itemTitle.isNotBlank()) itemTitle.take(30) else itemText.ifBlank { "$emoji 无内容" }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.rgb(0x22, 0x22, 0x38))
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 6 }
        }

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(TextView(this).apply {
            this.text = "$emoji $label"
            this.textSize = 13f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
        })
        if (itemText.isNotBlank() && itemText != label) {
            info.addView(TextView(this).apply {
                this.text = itemText.take(60)
                this.textSize = 11f
                setTextColor(Color.rgb(0x88, 0x88, 0x88))
            })
        }

        row.addView(info)

        // 删除按钮
        row.addView(TextView(this).apply {
            this.text = "✕"
            this.textSize = 18f
            setTextColor(Color.rgb(0xf8, 0x71, 0x71))
            setPadding(20, 8, 8, 8)
            setOnClickListener {
                removeFromQueue(index)
                showMainScreen()
            }
        })

        return row
    }

    private fun makeButton(label: String, bgColor: Int, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label; textSize = 14f
            setTextColor(if (bgColor == Color.TRANSPARENT) Color.rgb(0x88, 0x88, 0x88) else Color.WHITE)
            setBackgroundColor(bgColor)
            setPadding(20, 12, 20, 12)
            setOnClickListener { onClick() }
        }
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

        thread {
            var sent = false
            try {
                sent = if (imageUri != null) tryUpload(imageUri)
                        else if (!text.isNullOrBlank()) trySendUrl(text, title)
                        else false
            } catch (_: Exception) {}

            if (sent) {
                showMinimalResult("✅\n已收藏到 Obsidian")
            } else {
                // 存队列
                val item = JSONObject().apply {
                    put("type", if (imageUri != null) "image" else "url")
                    put("text", text ?: "")
                    put("title", title ?: "")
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
            val failed = JSONArray()
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val ok = try {
                    when (item.getString("type")) {
                        "url" -> trySendUrl(item.getString("text"), item.optString("title"))
                        "image" -> tryUploadStored(item.getString("imagePath"))
                        else -> false
                    }
                } catch (_: Exception) { false }

                if (ok) success++ else failed.put(item)
                val p = i + 1
                runOnUiThread {
                    setContentView(TextView(this).apply {
                        text = "⏳ 推送中 ($p/${items.length()})\n\n成功 $success"
                        textSize = 16f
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
                        "✅ 全部成功 ($total 条)" else "⚠️ $success / $total 成功\n${failed.length()} 条失败已保留"
                    textSize = 16f
                    setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                    gravity = Gravity.CENTER
                    setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
                })
                Handler(Looper.getMainLooper()).postDelayed({ showMainScreen() }, 2500)
            }
        }
    }

    // ==================== 网络 ====================

    private fun trySendUrl(text: String, title: String?): Boolean {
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
            conn.disconnect(); ok
        } catch (_: ConnectException) { false
        } catch (_: SocketTimeoutException) { false
        } catch (_: Exception) { false }
    }

    private fun tryUpload(uri: Uri): Boolean {
        return try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            doUpload(bytes, getFileName(uri))
        } catch (_: Exception) { false }
    }

    private fun tryUploadStored(imagePath: String): Boolean {
        if (imagePath.isBlank()) return false
        return try {
            val file = File(filesDir, imagePath)
            if (!file.exists()) return false
            val ok = doUpload(file.readBytes(), imagePath)
            if (ok) file.delete(); ok
        } catch (_: Exception) { false }
    }

    private fun doUpload(bytes: ByteArray, filename: String): Boolean {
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
        conn.disconnect()
        return ok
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
