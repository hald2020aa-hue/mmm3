package com.nn7.grabit

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import java.net.URLEncoder

/**
 * نافذة التنزيل السريع: تظهر فوق التطبيق المصدر (يوتيوب مثلًا) بخلفية شفافة دون فتح السرعة.
 * تُفتح من: مشاركة رابط، تحديد نص، اختصار «تنزيل الرابط المنسوخ»، أو بلاطة الإعدادات السريعة.
 */
class QuickActivity : ComponentActivity() {
    private lateinit var web: WebView

    inner class Bridge {
        @JavascriptInterface fun finish() { runOnUiThread { this@QuickActivity.finish() } }
        @JavascriptInterface fun toast(msg: String) {
            runOnUiThread { Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show() }
        }
        @JavascriptInterface fun clipboard(): String = try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this@QuickActivity)?.toString() ?: ""
        } catch (_: Exception) { "" }
        @JavascriptInterface fun copy(text: String) {
            runOnUiThread {
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("السرعة", text))
            }
        }
        @JavascriptInterface fun openBrowser(url: String) {}
        @JavascriptInterface fun openExternal(url: String) {
            runOnUiThread { try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (_: Exception) {} }
        }
    }

    private fun targetFor(urls: List<String>, paste: Boolean): String {
        val s = App.instance.server
        var target = "http://127.0.0.1:${s.listeningPort}/?token=${s.token}&quick=1"
        target += when {
            urls.size == 1 -> "&url=" + URLEncoder.encode(urls[0], "UTF-8")
            urls.size > 1 -> "&urls=" + URLEncoder.encode(urls.joinToString("\n"), "UTF-8")
            paste -> "&paste=1"
            else -> ""
        }
        return target
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val urls = ShareIntent.urls(intent)
        val paste = intent.action == ACTION_PASTE
        if (urls.isEmpty() && !paste) {
            Toast.makeText(applicationContext, "لم أجد رابطًا في النص المُشارَك", Toast.LENGTH_SHORT).show()
            return
        }
        if (::web.isInitialized) web.loadUrl(targetFor(urls, paste))
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val urls = ShareIntent.urls(intent)
        val paste = intent.action == ACTION_PASTE
        if (urls.isEmpty() && !paste) {
            Toast.makeText(applicationContext, "لم أجد رابطًا في النص المُشارَك", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            addJavascriptInterface(Bridge(), "GrabitNative")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: android.webkit.WebResourceRequest) = r.url.host != "127.0.0.1"
            }
        }
        setContentView(web)

        web.loadUrl(targetFor(urls, paste))

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { finish() }
        })
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            (web.parent as? android.view.ViewGroup)?.removeView(web)
            web.destroy()
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_PASTE = "com.nn7.grabit.PASTE"
    }
}
