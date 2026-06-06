package com.collapsar

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.graphics.Color

class SettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("collapsar", MODE_PRIVATE)
        val currentUrl = prefs.getString("backend", "http://192.168.0.104:3009") ?: ""

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x1a, 0x1a, 0x2e))
            setPadding(40, 60, 40, 40)
        }

        // 标题
        root.addView(TextView(this).apply {
            text = "⚙️ 设置"
            textSize = 22f
            setTextColor(Color.rgb(0xe2, 0xa0, 0x3f))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        })

        // 后端地址标签
        root.addView(TextView(this).apply {
            text = "后端服务地址"
            textSize = 13f
            setTextColor(Color.rgb(0xa0, 0xa0, 0xb0))
            setPadding(0, 0, 0, 6)
        })

        // 地址输入框
        val urlInput = EditText(this).apply {
            setText(currentUrl)
            textSize = 15f
            setTextColor(Color.rgb(0xc0, 0xc0, 0xd0))
            setBackgroundColor(Color.rgb(0x0d, 0x11, 0x17))
            setPadding(16, 14, 16, 14)
            hint = "http://192.168.x.x:3009"
            setHintTextColor(Color.rgb(0x55, 0x55, 0x55))
        }
        root.addView(urlInput)

        // 提示
        root.addView(TextView(this).apply {
            text = "通常是电脑的局域网 IP + 端口 3009\n确保电脑防火墙允许该端口"
            textSize = 11f
            setTextColor(Color.rgb(0x66, 0x66, 0x66))
            setPadding(0, 4, 0, 20)
        })

        // 保存按钮
        root.addView(Button(this).apply {
            text = "💾 保存"
            textSize = 15f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(0x7c, 0x3a, 0xed))
            setPadding(24, 14, 24, 14)
            setOnClickListener {
                val newUrl = urlInput.text.toString().trim().removeSuffix("/")
                if (newUrl.isNotBlank()) {
                    prefs.edit().putString("backend", newUrl).apply()
                    Toast.makeText(this@SettingsActivity, "已保存", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        })

        // 取消
        root.addView(Button(this).apply {
            text = "取消"
            textSize = 14f
            setTextColor(Color.rgb(0x88, 0x88, 0x88))
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(24, 14, 24, 14)
            setOnClickListener { finish() }
        })

        setContentView(root)
    }
}
