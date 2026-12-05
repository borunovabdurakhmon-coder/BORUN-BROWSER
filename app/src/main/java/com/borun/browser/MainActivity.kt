package com.borun.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var progressBar: ProgressBar

    private val navy = Color.rgb(17, 30, 48)
    private val blue = Color.rgb(48, 112, 235)
    private val page = Color.rgb(246, 248, 252)
    private val ink = Color.rgb(30, 41, 59)
    private val prefs by lazy { getSharedPreferences("borun_browser", MODE_PRIVATE) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 16): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = navy
        window.navigationBarColor = Color.BLACK

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(page)
            setPadding(dp(16), dp(12), dp(16), 0)
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(10))
        }
        brandRow.addView(label("BORUN", 22f, navy, true))
        brandRow.addView(label(" BROWSER", 13f, blue, true))
        val spacer = View(this)
        brandRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        val avatar = TextView(this).apply {
            text = "B"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(blue, 50)
            setOnClickListener { showSettings() }
        }
        brandRow.addView(avatar, LinearLayout.LayoutParams(dp(42), dp(42)))
        root.addView(brandRow)

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.WHITE, 18)
            setPadding(dp(12), 0, dp(5), 0)
            elevation = dp(2).toFloat()
        }
        addressBar = EditText(this).apply {
            hint = "Поиск или адрес сайта"
            setSingleLine(true)
            textSize = 15f
            setTextColor(ink)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.TRANSPARENT)
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(dp(4), 0, dp(4), 0)
        }
        addressRow.addView(addressBar, LinearLayout.LayoutParams(0, dp(52), 1f))
        val goButton = Button(this).apply {
            text = "GO"
            textSize = 13f
            setTextColor(Color.WHITE)
            background = rounded(blue, 14)
            isAllCaps = false
            setOnClickListener { openAddress() }
        }
        addressRow.addView(goButton, LinearLayout.LayoutParams(dp(58), dp(42)))
        root.addView(addressRow)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(5))
        }
        fun addControl(parent: LinearLayout, title: String, action: () -> Unit) {
            val button = TextView(this).apply {
                text = title
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(ink)
                background = rounded(Color.WHITE, 13)
                setOnClickListener { action() }
            }
            val params = LinearLayout.LayoutParams(0, dp(42), 1f)
            params.marginEnd = dp(5)
            parent.addView(button, params)
        }
        addControl(controls, "‹ Назад") { if (webView.canGoBack()) webView.goBack() }
        addControl(controls, "Вперёд ›") { if (webView.canGoForward()) webView.goForward() }
        addControl(controls, "↻ Обновить") { webView.reload() }
        addControl(controls, "⌂ Домой") { showHome() }
        root.addView(controls)

        val extraControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        addControl(extraControls, "История") { showHistory() }
        addControl(extraControls, "Настройки") { showSettings() }
        root.addView(extraControls)

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(blue)
            visibility = View.GONE
        }
        root.addView(progressBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(3)
        ))

        webView = WebView(this)
        webView.setBackgroundColor(Color.WHITE)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = false
        webView.settings.allowContentAccess = false
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean = false

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != HOME_URL && !url.isNullOrBlank()) {
                    addressBar.setText(url)
                    addToHistory(url)
                }
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }
        root.addView(webView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        addressBar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH) {
                openAddress()
                true
            } else false
        }
        showHome()
    }

    private fun addToHistory(url: String) {
        val history = prefs.getString("history", "")!!
            .split("\n").filter { it.isNotBlank() }.toMutableList()
        if (history.lastOrNull() != url) history.add(url)
        prefs.edit().putString("history", history.takeLast(100).joinToString("\n")).apply()
    }

    private fun showHistory() {
        val history = prefs.getString("history", "")!!
            .split("\n").filter { it.isNotBlank() }.asReversed()
        if (history.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("История")
                .setMessage("Пока здесь нет посещённых страниц.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val items = history.map { android.net.Uri.parse(it).host ?: it }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("История просмотров")
            .setItems(items) { _, which ->
                val selectedUrl = history[which]
                addressBar.setText(selectedUrl)
                webView.loadUrl(selectedUrl)
            }
            .setNeutralButton("Очистить") { _, _ ->
                prefs.edit().remove("history").apply()
                AlertDialog.Builder(this)
                    .setMessage("История очищена.")
                    .setPositiveButton("OK", null)
                    .show()
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun showSettings() {
        val input = EditText(this).apply {
            setText(prefs.getString("account_name", "Пользователь BORUN"))
            hint = "Имя профиля"
            setSingleLine(true)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(label("Имя профиля", 13f, ink, true))
            addView(input)
            addView(label("Профиль хранится только на этом телефоне. Онлайн-вход пока не подключён.", 12f, Color.GRAY))
        }
        AlertDialog.Builder(this)
            .setTitle("Настройки аккаунта")
            .setView(container)
            .setPositiveButton("Сохранить") { _, _ ->
                val name = input.text.toString().trim().ifBlank { "Пользователь BORUN" }
                prefs.edit().putString("account_name", name).apply()
                AlertDialog.Builder(this)
                    .setMessage("Имя профиля сохранено: $name")
                    .setPositiveButton("OK", null)
                    .show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showHome() {
        addressBar.setText("")
        addressBar.hint = "Поиск или адрес сайта"
        webView.loadDataWithBaseURL(
            HOME_URL, HOME_HTML, "text/html", "UTF-8", null
        )
    }

    private fun openAddress() {
        val input = addressBar.text.toString().trim()
        if (input.isEmpty()) return
        val looksLikeAddress = input.contains(".") && !input.contains(" ")
        val url = when {
            input.startsWith("https://") || input.startsWith("http://") -> input
            looksLikeAddress -> "https://$input"
            else -> "https://www.google.com/search?q=" + android.net.Uri.encode(input)
        }
        addressBar.hint = "Загрузка…"
        webView.loadUrl(url)
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val HOME_URL = "https://borun.browser/"
        private const val HOME_HTML = """
            <!doctype html><html><head><meta name="viewport" content="width=device-width, initial-scale=1">
            <style>
            *{box-sizing:border-box}body{margin:0;padding:28px 20px;font-family:Arial,sans-serif;background:#f6f8fc;color:#1e293b}
            .wrap{max-width:620px;margin:12vh auto 0;text-align:center}.mark{font-size:38px;font-weight:800;letter-spacing:1px;color:#111e30}
            .mark span{color:#3070eb}.sub{color:#64748b;font-size:15px;margin:12px 0 30px}
            .hint{margin-top:32px;color:#94a3b8;font-size:13px}.chip{display:inline-block;margin:5px;padding:10px 15px;border-radius:20px;background:white;color:#334155;text-decoration:none;font-size:13px}
            </style></head><body><div class="wrap"><div class="mark">BORUN <span>BROWSER</span></div>
            <div class="sub">Простой и удобный браузер</div>
            <div class="hint">Введи запрос или адрес сайта в строку сверху</div>
            <div style="margin-top:24px"><a class="chip" href="https://www.google.com">Google</a>
            <a class="chip" href="https://www.wikipedia.org">Wikipedia</a>
            <a class="chip" href="https://www.youtube.com">YouTube</a>
            <a class="chip" href="https://www.wildberries.ru">Wildberries</a></div>
            </div></body></html>
        """
    }
}