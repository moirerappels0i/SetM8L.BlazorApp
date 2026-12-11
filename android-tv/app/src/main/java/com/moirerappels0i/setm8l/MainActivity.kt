package com.moirerappels0i.setm8l

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.WebViewAssetLoader

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )

        webView = WebView(this)
        setContentView(webView)

        val assetLoader = WebViewAssetLoader.Builder()
            .setDomain("appassets.androidplatform.net")
            .addPathHandler("/") { path ->
                val cleanPath = if (path.isEmpty() || path == "/") "index.html" else path.trimStart('/')
                try {
                    val stream = assets.open(cleanPath)
                    val mime = getMimeType(cleanPath)
                    val enc = if (mime.startsWith("text/") || mime == "application/javascript" || mime == "application/json") "UTF-8" else null
                    WebResourceResponse(mime, enc, stream)
                } catch (e: Exception) {
                    if (!cleanPath.contains(".")) {
                        try {
                            WebResourceResponse("text/html", "UTF-8", assets.open("index.html"))
                        } catch (_: Exception) { null }
                    } else null
                }
            }
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                injectTvDpadSupport(view)
            }
        }

        webView.loadUrl("https://appassets.androidplatform.net/index.html")
    }

    private fun getMimeType(path: String): String = when {
        path.endsWith(".html") -> "text/html"
        path.endsWith(".js") || path.endsWith(".mjs") -> "application/javascript"
        path.endsWith(".css") -> "text/css"
        path.endsWith(".wasm") -> "application/wasm"
        path.endsWith(".json") -> "application/json"
        path.endsWith(".svg") -> "image/svg+xml"
        path.endsWith(".png") -> "image/png"
        path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
        path.endsWith(".ico") -> "image/x-icon"
        path.endsWith(".woff2") -> "font/woff2"
        path.endsWith(".woff") -> "font/woff"
        else -> "application/octet-stream"
    }

    private fun injectTvDpadSupport(view: WebView) {
        val js = """
            (function() {
                if (window.__tvDpadInitialized) return;
                window.__tvDpadInitialized = true;

                const style = document.createElement('style');
                style.textContent = `
                    *:focus {
                        outline: 4px solid #FFD54F !important;
                        outline-offset: 3px !important;
                    }
                `;
                document.head.appendChild(style);

                const selector = 'button, a, input, select, [role="button"], .card, [tabindex]';

                function makeFocusable() {
                    document.querySelectorAll(selector).forEach(el => {
                        if (!el.hasAttribute('tabindex') && el.offsetParent !== null) {
                            el.setAttribute('tabindex', '0');
                        }
                    });
                }

                makeFocusable();
                new MutationObserver(makeFocusable).observe(document.body, { childList: true, subtree: true });

                document.addEventListener('keydown', function(e) {
                    const dirs = { ArrowUp: [0,-1], ArrowDown: [0,1], ArrowLeft: [-1,0], ArrowRight: [1,0] };
                    if (e.key === 'Enter' && document.activeElement) {
                        if (document.activeElement.tagName !== 'INPUT' && document.activeElement.tagName !== 'TEXTAREA') {
                            document.activeElement.click();
                            e.preventDefault();
                        }
                        return;
                    }
                    const dir = dirs[e.key];
                    if (!dir) return;

                    const items = Array.from(document.querySelectorAll(selector)).filter(el => {
                        const r = el.getBoundingClientRect();
                        return r.width > 0 && r.height > 0 && el.offsetParent !== null;
                    });
                    if (!items.length) return;

                    const cur = document.activeElement && document.activeElement !== document.body
                        ? document.activeElement
                        : null;
                    if (!cur) {
                        items[0].focus();
                        e.preventDefault();
                        return;
                    }

                    const cr = cur.getBoundingClientRect();
                    const cx = cr.left + cr.width / 2;
                    const cy = cr.top + cr.height / 2;

                    let best = null;
                    let bestScore = Infinity;

                    for (const el of items) {
                        if (el === cur) continue;
                        const r = el.getBoundingClientRect();
                        const ex = r.left + r.width / 2;
                        const ey = r.top + r.height / 2;
                        const dx = ex - cx;
                        const dy = ey - cy;

                        if (dir[0] > 0 && dx <= 5) continue;
                        if (dir[0] < 0 && dx >= -5) continue;
                        if (dir[1] > 0 && dy <= 5) continue;
                        if (dir[1] < 0 && dy >= -5) continue;

                        const primary = dir[0] !== 0 ? Math.abs(dx) : Math.abs(dy);
                        const secondary = dir[0] !== 0 ? Math.abs(dy) : Math.abs(dx);
                        const score = primary + secondary * 2.5;
                        if (score < bestScore) {
                            bestScore = score;
                            best = el;
                        }
                    }

                    if (best) {
                        best.focus();
                        best.scrollIntoView({ block: 'nearest', inline: 'nearest' });
                        e.preventDefault();
                    }
                });
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}