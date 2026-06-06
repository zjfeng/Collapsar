package com.collapsar

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.TextView
import android.view.Gravity
import android.graphics.Color
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class ShareReceiver : Activity() {

    // TODO: 修改为你的实际后端地址
    private val BACKEND_BASE = "http://192.168.0.104:3009"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 透明背景，显示确认文字
        val tv = TextView(this).apply {
            text = "📥 正在收藏..."
            textSize = 18f
            setTextColor(Color.parseColor("#c0c0d0"))
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#cc1a1a2e"))
        }
        setContentView(tv)

        when (intent?.action) {
            Intent.ACTION_SEND -> handleShare(intent)
            Intent.ACTION_SEND_MULTIPLE -> handleShare(intent)
            else -> {
                // 从桌面图标启动，显示就绪后自动关闭
                tv.text = "📥\nCollapsar 已就绪\n\n分享链接或图片时\n选择 Collapsar 即可"
                Handler(Looper.getMainLooper()).postDelayed({ finish() }, 2000)
            }
        }
    }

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
                if (imageUri != null) {
                    uploadImage(imageUri)
                } else if (!text.isNullOrBlank()) {
                    sendUrl(text, title)
                } else {
                    showResult(false)
                    return@thread
                }
                showResult(true)
            } catch (e: Exception) {
                showResult(false)
            }
        }
    }

    private fun sendUrl(text: String, title: String?) {
        val payload = buildString {
            append("{")
            append("\"url\":\"${text.replace("\"", "\\\"")}\"")
            if (!title.isNullOrBlank()) {
                append(",\"title\":\"${title.replace("\"", "\\\"")}\"")
            }
            append("}")
        }

        val conn = URL("$BACKEND_BASE/api/clip").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.write(payload.toByteArray())
        conn.responseCode // trigger request
        conn.disconnect()
    }

    private fun uploadImage(uri: Uri) {
        val input: InputStream = contentResolver.openInputStream(uri) ?: throw Exception("无法读取图片")
        val bytes = input.use { it.readBytes() }
        val filename = getFileName(uri)

        val boundary = "CollapsarBoundary${System.currentTimeMillis()}"
        val conn = URL("$BACKEND_BASE/api/upload").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        conn.doOutput = true

        conn.outputStream.use { out ->
            out.write("--$boundary\r\n".toByteArray())
            out.write("Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\n".toByteArray())
            out.write("Content-Type: image/png\r\n\r\n".toByteArray())
            out.write(bytes)
            out.write("\r\n--$boundary--\r\n".toByteArray())
        }
        conn.responseCode
        conn.disconnect()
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

    private fun showResult(success: Boolean) {
        Handler(Looper.getMainLooper()).post {
            val tv = findViewById<TextView>(android.R.id.content)
            if (tv != null) {
                if (success) {
                    tv.text = "✅\n已收藏到 Obsidian"
                } else {
                    tv.text = "❌\n收藏失败"
                }
            }
            Handler(Looper.getMainLooper()).postDelayed({
                finish()
            }, 2000)
        }
    }
}
