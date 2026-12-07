package com.borun.browser

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var root: LinearLayout
    private lateinit var addressRow: LinearLayout
    private val prefs by lazy { getSharedPreferences("borun_browser", MODE_PRIVATE) }
    private val navy = Color.rgb(17, 30, 48)
    private val blue = Color.rgb(48, 112, 235)
    private val ink = Color.rgb(30, 41, 59)
    private val light = Color.rgb(246, 248, 252)
    private val dark = Color.rgb(20, 27, 39)
    private val isDark get() = prefs.getBoolean("dark_mode", false)
    private val tabs = mutableListOf(HOME_URL)
    private var activeTab = 0

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int = 16) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    private val textColor get() = if (isDark) Color.WHITE else ink
    private val surfaceColor get() = if (isDark) Color.rgb(37, 47, 64) else Color.WHITE

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersiveMode()
        buildScreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
    }

    private fun buildScreen() {
        window.statusBarColor = if (isDark) dark else navy
        window.navigationBarColor = Color.BLACK
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(if (isDark) dark else light)
            setPadding(dp(16), dp(12), dp(16), 0)
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(10))
        }
        brandRow.addView(label("BORUN", 22f, textColor, true))
        brandRow.addView(label(" BROWSER", 13f, blue, true))
        brandRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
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

        addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(surfaceColor, 18)
            setPadding(dp(12), 0, dp(5), 0)
            elevation = dp(2).toFloat()
        }
        addressBar = EditText(this).apply {
            hint = "Поиск или адрес сайта"
            setSingleLine(true)
            textSize = 15f
            setTextColor(textColor)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.TRANSPARENT)
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(dp(4), 0, dp(4), 0)
        }
        addressRow.addView(addressBar, LinearLayout.LayoutParams(0, dp(52), 1f))
        addressRow.addView(smallButton("GO", true) { openAddress() }, LinearLayout.LayoutParams(dp(58), dp(42)))
        root.addView(addressRow)

        val row1 = newButtonRow()
        addControl(row1, "‹ Назад") { if (webView.canGoBack()) webView.goBack() }
        addControl(row1, "Вперёд ›") { if (webView.canGoForward()) webView.goForward() }
        addControl(row1, "↻ Обновить") { webView.reload() }
        addControl(row1, "⌂ Домой") { showHome() }
        root.addView(row1)

        val row2 = newButtonRow()
        addControl(row2, "История") { showHistory() }
        addControl(row2, "Избранное") { showBookmarks() }
        addControl(row2, "Вкладки ${tabs.size}") { showTabs() }
        addControl(row2, "Загрузки") { showDownloads() }
        root.addView(row2)

        val row3 = newButtonRow()
        addControl(row3, "Настройки") { showSettings() }
        addControl(row3, "BORUN AI") { openAi() }
        root.addView(row3)

        val row4 = newButtonRow()
        addControl(row4, "YouTube") { openYouTube() }
        addControl(row4, "TikTok") { openSocial("https://www.tiktok.com/") }
        addControl(row4, "VK Видео") { openSocial("https://vk.com/video") }
        root.addView(row4)

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(blue)
            visibility = View.GONE
        }
        root.addView(progressBar, LinearLayout.LayoutParams(-1, dp(3)))

        webView = WebView(this).apply {
            setBackgroundColor(if (isDark) dark else Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mediaPlaybackRequiresUserGesture = false
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = false
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!url.isNullOrBlank()) {
                        tabs[activeTab] = url
                        if (url != HOME_URL) {
                            addressBar.setText(url)
                            addToHistory(url)
                        }
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressBar.progress = newProgress
                    progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                }
            }
            setDownloadListener(DownloadListener { url, _, _, mimeType, _ ->
                try {
                    val request = DownloadManager.Request(Uri.parse(url))
                        .setMimeType(mimeType)
                        .addRequestHeader("User-Agent", settings.userAgentString)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                            "BORUN_" + (Uri.parse(url).lastPathSegment ?: "download").replace(Regex("[^A-Za-z0-9._-]"), "_"))
                    (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                    Toast.makeText(this@MainActivity, "Загрузка началась", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Не удалось начать загрузку", Toast.LENGTH_SHORT).show()
                }
            })
        }
        root.addView(webView, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        addressBar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH) {
                openAddress()
                true
            } else false
        }
        loadCurrentTab()
    }

    private fun newButtonRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(0, dp(8), 0, dp(2))
    }

    private fun smallButton(title: String, primary: Boolean = false, action: () -> Unit) =
        TextView(this).apply {
            text = title
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(if (primary) Color.WHITE else textColor)
            background = rounded(if (primary) blue else surfaceColor, 13)
            setOnClickListener { action() }
        }

    private fun addControl(parent: LinearLayout, title: String, action: () -> Unit) {
        val params = LinearLayout.LayoutParams(0, dp(40), 1f)
        params.marginEnd = dp(5)
        parent.addView(smallButton(title, action = action), params)
    }

    private fun openAddress() {
        val input = addressBar.text.toString().trim()
        if (input.isEmpty()) return
        val url = when {
            input.startsWith("https://") || input.startsWith("http://") -> input
            input.contains(".") && !input.contains(" ") -> "https://$input"
            else -> "https://www.google.com/search?q=" + Uri.encode(input)
        }
        webView.loadUrl(url)
    }

    private fun showHome() {
        addressBar.setText("")
        addressBar.hint = "Поиск или адрес сайта"
        webView.loadDataWithBaseURL(HOME_URL, homeHtml(), "text/html", "UTF-8", null)
    }

    private fun homeHtml() = """
        <!doctype html><html><head><meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
        *{box-sizing:border-box}body{margin:0;padding:28px 20px;font-family:Arial,sans-serif;background:${if (isDark) "#141b27" else "#f6f8fc"};color:${if (isDark) "#ffffff" else "#1e293b"}}
        .wrap{max-width:620px;margin:9vh auto 0;text-align:center}.mark{font-size:38px;font-weight:800;letter-spacing:1px;color:${if (isDark) "#ffffff" else "#111e30"}}
        .mark span{color:#3070eb}.sub{color:#94a3b8;font-size:15px;margin:12px 0 30px}
        .hint{margin-top:32px;color:#94a3b8;font-size:13px}.chip{display:inline-block;margin:5px;padding:11px 15px;border-radius:20px;background:${if (isDark) "#252f40" else "#ffffff"};color:${if (isDark) "#ffffff" else "#334155"};text-decoration:none;font-size:13px}
        </style></head><body><div class="wrap"><div class="mark">BORUN <span>BROWSER</span></div>
        <div class="sub">Простой и удобный браузер</div><div class="hint">Введи запрос или адрес сайта в строку сверху</div>
        <div style="margin-top:24px"><a class="chip" href="https://www.google.com">Google</a>
        <a class="chip" href="https://www.wikipedia.org">Wikipedia</a><a class="chip" href="https://www.youtube.com">YouTube</a>
        <a class="chip" href="https://www.wildberries.ru">Wildberries</a><a class="chip" href="https://www.tiktok.com/">TikTok</a><a class="chip" href="https://vk.com/video">VK Видео</a><a class="chip" href="https://gemini.google.com">BORUN AI</a></div>
        </div></body></html>
    """

    private fun addToHistory(url: String) {
        val history = prefs.getString("history", "")!!.split("\n").filter { it.isNotBlank() }.toMutableList()
        if (history.lastOrNull() != url) history.add(url)
        prefs.edit().putString("history", history.takeLast(100).joinToString("\n")).apply()
    }

    private fun showHistory() {
        val items = prefs.getString("history", "")!!.split("\n").filter { it.isNotBlank() }.asReversed()
        showUrlList("История просмотров", items, true)
    }

    private fun showBookmarks() {
        val items = prefs.getString("bookmarks", "")!!.split("\n").filter { it.isNotBlank() }
        val builder = AlertDialog.Builder(this).setTitle("Избранное")
        if (items.isEmpty()) builder.setMessage("Пока нет сохранённых сайтов.")
        else builder.setItems(items.map { Uri.parse(it).host ?: it }.toTypedArray()) { _, which ->
            webView.loadUrl(items[which])
        }
        builder.setPositiveButton("Закрыть", null)
            .setNeutralButton("Добавить текущий сайт") { _, _ ->
                val url = webView.url
                if (!url.isNullOrBlank() && url != HOME_URL) {
                    prefs.edit().putString("bookmarks", (items + url).distinct().takeLast(100).joinToString("\n")).apply()
                    Toast.makeText(this, "Сайт добавлен в избранное", Toast.LENGTH_SHORT).show()
                }
            }.show()
    }

    private fun showUrlList(title: String, urls: List<String>, allowClear: Boolean) {
        val builder = AlertDialog.Builder(this).setTitle(title)
        if (urls.isEmpty()) builder.setMessage("Список пока пуст.")
        else builder.setItems(urls.map { Uri.parse(it).host ?: it }.toTypedArray()) { _, which ->
            webView.loadUrl(urls[which])
        }
        builder.setNegativeButton("Закрыть", null)
        if (allowClear && urls.isNotEmpty()) builder.setNeutralButton("Очистить") { _, _ ->
            prefs.edit().remove("history").apply()
            Toast.makeText(this, "История очищена", Toast.LENGTH_SHORT).show()
        }
        builder.show()
    }

    private fun showTabs() {
        val names = tabs.mapIndexed { index, url ->
            (if (index == activeTab) "✓ " else "") + (Uri.parse(url).host ?: "Новая вкладка")
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Вкладки (${tabs.size})")
            .setItems(names) { _, which -> activeTab = which; loadCurrentTab() }
            .setPositiveButton("Новая вкладка") { _, _ ->
                tabs.add(HOME_URL)
                activeTab = tabs.lastIndex
                loadCurrentTab()
            }
            .setNegativeButton("Закрыть", null)
            .setNeutralButton("Закрыть текущую") { _, _ ->
                if (tabs.size > 1) {
                    tabs.removeAt(activeTab)
                    activeTab = (activeTab - 1).coerceAtLeast(0)
                    loadCurrentTab()
                } else { tabs[0] = HOME_URL; showHome() }
            }.show()
    }

    private fun loadCurrentTab() {
        val url = tabs[activeTab]
        if (url == HOME_URL) showHome() else {
            addressBar.setText(url)
            webView.loadUrl(url)
        }
    }

    private fun showDownloads() {
        try {
            startActivity(android.content.Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        } catch (_: Exception) {
            Toast.makeText(this, "Открой папку Downloads на телефоне", Toast.LENGTH_LONG).show()
        }
    }

    private fun openYouTube() {
        addressBar.setText("https://www.youtube.com/")
        webView.loadUrl("https://www.youtube.com/")
    }

    private fun openSocial(url: String) {
        addressBar.setText(url)
        webView.loadUrl(url)
    }

    private fun openAi() {
        AlertDialog.Builder(this).setTitle("BORUN AI")
            .setMessage("Откроется Gemini от Google. Для некоторых функций может потребоваться вход в аккаунт Google.")
            .setPositiveButton("Открыть") { _, _ -> webView.loadUrl("https://gemini.google.com") }
            .setNegativeButton("Отмена", null).show()
    }

    private fun showSettings() {
        val input = EditText(this).apply {
            setText(prefs.getString("account_name", "Пользователь BORUN"))
            hint = "Имя профиля"
            setSingleLine(true)
        }
        val options = arrayOf("Сохранить имя", if (isDark) "Включить светлую тему" else "Включить тёмную тему")
        AlertDialog.Builder(this).setTitle("Настройки аккаунта")
            .setMessage("Имя профиля хранится только на этом телефоне. Онлайн-регистрация не подключена.")
            .setView(input)
            .setItems(options) { _, which ->
                if (which == 0) {
                    val name = input.text.toString().trim().ifBlank { "Пользователь BORUN" }
                    prefs.edit().putString("account_name", name).apply()
                    Toast.makeText(this, "Имя сохранено: $name", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.edit().putBoolean("dark_mode", !isDark).apply()
                    recreate()
                }
            }.setNegativeButton("Закрыть", null).show()
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    companion object { private const val HOME_URL = "https://borun.browser/" }
}