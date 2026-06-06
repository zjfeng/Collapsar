package com.collapsar

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlin.concurrent.thread

class ShareReceiver : Activity() {

    // TODO: 修改为你的实际后端地址
    private val BACKEND_BASE = "http://192.168.0.104:3009"
    private val PREFS_NAME = "collapsar_queue"
    private val KEY_QUEUE = "pending_items"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val action = intent?.action
            if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE) {
                showMinimal("📥 暂存中...")
                handleShare(intent)
            } else {
                showQueueManager()
            }
        } catch (e: Exception) {
            // 崩溃时显示错误信息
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

    // ==================== 分享接收 ====================

    private fun handleShare(intent: Intent) {
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        val title = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val imageUri: Uri? = if (intent.clipData != null) {
            intent.clipData!!.getItemAt(0).uri
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

        thread {
            try {
                // 先尝试直接发送
                var sent = false
                if (imageUri != null) {
                    sent = tryUpload(imageUri)
                } else if (!text.isNullOrBlank()) {
                    sent = trySendUrl(text, title)
                }

                if (sent) {
                    showMinimalResult("✅\n已收藏到 Obsidian", true)
                } else {
                    // 暂存到本地队列
                    val item = JSONObject().apply {
                        put("type", if (imageUri != null) "image" else "url")
                        put("text", text ?: "")
                        put("title", title ?: "")
                        put("timestamp", System.currentTimeMillis())
                        if (imageUri != null) {
                            val savedPath = saveImageLocally(imageUri)
                            put("imagePath", savedPath ?: "")
                        }
                    }
                    addToQueue(item)
                    showMinimalResult("📦\n已暂存\n(${getQueueSize()} 条待推送)", true)
                }
            } catch (e: Exception) {
                showMinimalResult("❌\n失败", false)
            }
        }
    }

    // ==================== 队列管理界面 ====================

    private fun showQueueManager() {
        val count = getQueueSize()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x1a, 0x1a, 0x2e))
            setPadding(40, 60, 40, 40)
            gravity = Gravity.CENTER
        }

        val icon = TextView(this).apply {
            text = if (count > 0) "📦" else "📥"
            textSize = 48f
            gravity = Gravity.CENTER
        }
        root.addView(icon)

        val title = TextView(this).apply {
            text = if (count > 0) "$count 条待推送" else "Collapsar"
            textSize = 22f
            setTextColor(Color.rgb(0xe2, 0xa0, 0x3f))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 8)
        }
        root.addView(title)

        val hint = TextView(this).apply {
            text = if (count > 0) "点击下方按钮推送到 Obsidian" else "分享链接或图片时选择 Collapsar\n内容会暂存并在此推送"
            textSize = 14f
            setTextColor(Color.rgb(0xa0, 0xa0, 0xb0))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        root.addView(hint)

        if (count > 0) {
            val pushBtn = Button(this).apply {
                text = "🚀 推送全部到 Obsidian"
                textSize = 16f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(0x7c, 0x3a, 0xed))
                setPadding(24, 16, 24, 16)
                setOnClickListener { pushAll() }
            }
            root.addView(pushBtn)

            // 队列详情
            val detail = TextView(this).apply {
                textSize = 12f
                setTextColor(Color.rgb(0x66, 0x66, 0x66))
                gravity = Gravity.CENTER
                setPadding(0, 16, 0, 0)
                text = buildQueuePreview()
            }
            root.addView(detail)
        }

        // 关闭按钮
        val closeBtn = Button(this).apply {
            text = "关闭"
            textSize = 14f
            setTextColor(Color.rgb(0x88, 0x88, 0x88))
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(24, 16, 24, 16)
            setOnClickListener { finish() }
        }
        root.addView(closeBtn)

        setContentView(root)
    }

    private fun pushAll() {
        val items = getQueue()
        if (items.length() == 0) return

        // 更新 UI
        setContentView(TextView(this).apply {
            text = "⏳\n推送中 (0/${items.length()})"
            textSize = 18f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
        })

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
                } catch (e: Exception) {
                    false
                }

                if (ok) success++ else failed.put(item)

                val progress = i + 1
                runOnUiThread {
                    setContentView(TextView(this).apply {
                        text = "⏳\n推送中 ($progress/${items.length()})"
                        textSize = 18f
                        setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                        gravity = Gravity.CENTER
                        setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
                    })
                }
            }

            // 更新队列
            saveQueue(failed)

            runOnUiThread {
                setContentView(TextView(this).apply {
                    text = if (failed.length() == 0)
                        "✅\n全部推送成功 ($success 条)"
                    else
                        "⚠️\n成功 $success / ${items.length()}\n${failed.length()} 条失败，已保留"
                    textSize = 16f
                    setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                    gravity = Gravity.CENTER
                    setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
                })
                Handler(Looper.getMainLooper()).postDelayed({
                    showQueueManager()
                }, 2500)
            }
        }
    }

    // ==================== 网络发送 ====================

    private fun trySendUrl(text: String, title: String?): Boolean {
        return try {
            val payload = JSONObject().apply {
                put("url", text)
                if (!title.isNullOrBlank()) put("title", title)
            }.toString()

            val conn = (URL("$BACKEND_BASE/api/clip").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
                connectTimeout = 5000
                readTimeout = 5000
                outputStream.write(payload.toByteArray())
            }
            val ok = conn.responseCode in 200..299
            conn.disconnect()
            ok
        } catch (e: ConnectException) { false
        } catch (e: SocketTimeoutException) { false
        } catch (e: Exception) { false }
    }

    private fun tryUpload(uri: Uri): Boolean {
        return try {
            val input: InputStream = contentResolver.openInputStream(uri) ?: return false
            val bytes = input.use { it.readBytes() }
            doUpload(bytes, getFileName(uri))
        } catch (e: Exception) {
            false
        }
    }

    private fun tryUploadStored(imagePath: String): Boolean {
        return try {
            val file = File(filesDir, imagePath)
            if (!file.exists()) return false
            val bytes = file.readBytes()
            val ok = doUpload(bytes, file.name)
            if (ok) file.delete()
            ok
        } catch (e: Exception) {
            false
        }
    }

    private fun doUpload(bytes: ByteArray, filename: String): Boolean {
        val boundary = "Collapsar${System.currentTimeMillis()}"
        val conn = (URL("$BACKEND_BASE/api/upload").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            doOutput = true
            connectTimeout = 5000
            readTimeout = 10000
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
            val input = contentResolver.openInputStream(uri) ?: return null
            val bytes = input.use { it.readBytes() }
            val filename = "img_${System.currentTimeMillis()}.png"
            File(filesDir, filename).writeBytes(bytes)
            filename
        } catch (e: Exception) {
            null
        }
    }

    private fun getFileName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) {
                return cursor.getString(index) ?: "screenshot.png"
            }
        }
        return "screenshot.png"
    }

    // ==================== 队列管理 ====================

    private fun addToQueue(item: JSONObject) {
        val queue = getQueue()
        queue.put(item)
        saveQueue(queue)
    }

    private fun getQueue(): JSONArray {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val json = prefs.getString(KEY_QUEUE, "[]") ?: "[]"
        return try { JSONArray(json) } catch (e: Exception) { JSONArray() }
    }

    private fun saveQueue(queue: JSONArray) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit().putString(KEY_QUEUE, queue.toString()).apply()
    }

    private fun getQueueSize(): Int = getQueue().length()

    private fun buildQueuePreview(): String {
        val items = getQueue()
        if (items.length() == 0) return ""
        val sb = StringBuilder()
        for (i in 0 until minOf(items.length(), 5)) {
            val item = items.getJSONObject(i)
            val text = item.optString("text", "").take(40)
            val type = if (item.getString("type") == "image") "📷" else "🔗"
            sb.append("$type $text\n")
        }
        if (items.length() > 5) sb.append("... 还有 ${items.length() - 5} 条")
        return sb.toString()
    }

    // ==================== UI 辅助 ====================

    private fun showMinimal(msg: String) {
        setContentView(TextView(this).apply {
            text = msg
            textSize = 18f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
        })
    }

    private fun showMinimalResult(msg: String, autoClose: Boolean) {
        runOnUiThread {
            setContentView(TextView(this).apply {
                text = msg
                textSize = 18f
                setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(0xcc, 0x1a, 0x1a, 0x2e))
            })
            if (autoClose) {
                Handler(Looper.getMainLooper()).postDelayed({ finish() }, 2000)
            }
        }
    }
}
