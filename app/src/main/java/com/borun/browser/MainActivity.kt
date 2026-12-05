package com.borun.browser

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.SafeBrowsingResponse
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 0)
        }

        val addressRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        addressBar = EditText(this).apply {
            hint = "Введите адрес или поисковый запрос"
            singleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setText("https://www.google.com")
        }
        addressRow.addView(addressBar, LinearLayout.LayoutParams(0, 52, 1f))
        val goButton = Button(this).apply {
            text = "Перейти"
            setOnClickListener { openAddress() }
        }
        addressRow.addView(goButton)
        root.addView(addressRow)

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun addControl(label: String, action: () -> Unit) {
            controls.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, 48, 1f))
        }
        addControl("Назад") { if (webView.canGoBack()) webView.goBack() }
        addControl("Вперёд") { if (webView.canGoForward()) webView.goForward() }
        addControl("Обновить") { webView.reload() }
        addControl("Домой") { webView.loadUrl("https://www.google.com") }
        root.addView(controls)

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        root.addView(progressBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 4
        ))

        webView = WebView(this)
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
                addressBar.setText(url ?: "")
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
            if (actionId == EditorInfo.IME_ACTION_GO) {
                openAddress()
                true
            } else false
        }
        webView.loadUrl("https://www.google.com")
    }

    private fun openAddress() {
        var input = addressBar.text.toString().trim()
        if (input.isEmpty()) return
        val looksLikeAddress = input.contains(".") && !input.contains(" ")
        val url = when {
            input.startsWith("https://") || input.startsWith("http://") -> input
            looksLikeAddress -> "https://$input"
            else -> "https://www.google.com/search?q=" + android.net.Uri.encode(input)
        }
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
}
