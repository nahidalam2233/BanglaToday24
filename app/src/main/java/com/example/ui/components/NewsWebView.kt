package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.NewsCategories
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit

private val webPreloadClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
}

private val brokenHostSet = setOf(
    "28.2bp.blogspot.com",
    "dnjs.cloudflare.com",
    "web.themebari.com"
)

private val brokenPreconnectRegex = Regex(
    """<link[^>]+(?:28\.2bp\.blogspot\.com|dnjs\.cloudflare\.com|web\.themebari\.com)[^>]*>""",
    RegexOption.IGNORE_CASE
)

// Match only standalone dnjs.cloudflare.com, NEVER inside cdnjs.cloudflare.com
private val brokenDnjsHostRegex = Regex("""(?<![a-zA-Z0-9-])dnjs\.cloudflare\.com""", RegexOption.IGNORE_CASE)
private val broken28BpHostRegex = Regex("""(?<![a-zA-Z0-9.-])28\.2bp\.blogspot\.com""", RegexOption.IGNORE_CASE)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NewsWebView(
    url: String,
    onWebViewCreated: (WebView) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onError: (hasError: Boolean, errorMsg: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lastRequestedUrl = remember { mutableStateOf(url) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            // Hardware layer acceleration + 90Hz-120Hz smooth touch scroll setup
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isScrollbarFadingEnabled = true
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_ALWAYS

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            val mobileUserAgent = settings.userAgentString
                .replace("; wv", "")
                .replace("Version/4.0 ", "")

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false

                cacheMode = WebSettings.LOAD_DEFAULT
                loadsImagesAutomatically = true
                blockNetworkImage = false

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    offscreenPreRaster = true
                }

                allowFileAccess = false
                allowContentAccess = true
                javaScriptCanOpenWindowsAutomatically = true
                mediaPlaybackRequiresUserGesture = false
                userAgentString = mobileUserAgent

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = false
                }

                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }

            webViewClient = object : WebViewClient() {
                private fun fetchHtml(reqUrl: String, cookie: String?): Pair<Int, String?> {
                    val okReqBuilder = Request.Builder()
                        .url(reqUrl)
                        .header("User-Agent", mobileUserAgent)
                    if (!cookie.isNullOrBlank()) {
                        okReqBuilder.header("Cookie", cookie)
                    }
                    webPreloadClient.newCall(okReqBuilder.build()).execute().use { resp ->
                        val contentType = resp.header("Content-Type") ?: ""
                        if (resp.code == 200 && contentType.contains("text/html", ignoreCase = true)) {
                            resp.headers("Set-Cookie").forEach { setCookie ->
                                cookieManager.setCookie(reqUrl, setCookie)
                            }
                            return resp.code to resp.body?.string()
                        }
                        return resp.code to null
                    }
                }

                private fun cleanPortalHtml(rawHtml: String): String {
                    return rawHtml
                        .replace(brokenPreconnectRegex, "")
                        .replace(broken28BpHostRegex, "2.bp.blogspot.com")
                        .replace(brokenDnjsHostRegex, "cdnjs.cloudflare.com")
                        .replace("href='www.facebook.com/", "href='https://www.facebook.com/")
                        .replace("href=\"www.facebook.com/", "href=\"https://www.facebook.com/")
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val targetUri = request?.url ?: return null
                    val host = (targetUri.host ?: "").lowercase()

                    // Block broken/mismatched-SSL third-party hosts so Chromium doesn't emit SSL errors
                    if (host in brokenHostSet) {
                        return WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }

                    // Clean portal HTML and ensure empty site-menu category aliases resolve to active labels
                    if (request.isForMainFrame &&
                        request.method.equals("GET", ignoreCase = true) &&
                        (host == "www.banglajanapad.com" || host == "banglajanapad.com")
                    ) {
                        try {
                            val reqUrl = targetUri.toString()
                            val cookie = cookieManager.getCookie(reqUrl)
                            var (_, rawHtml) = fetchHtml(reqUrl, cookie)

                            if (!rawHtml.isNullOrBlank()) {
                                val path = targetUri.path ?: ""
                                if (path.startsWith("/search/label/") &&
                                    (rawHtml.contains("no-blog-posts") || rawHtml.contains("query-error"))
                                ) {
                                    val labelName = Uri.decode(path.removePrefix("/search/label/").substringBefore("/"))
                                    val fallbackLabel = NewsCategories.emptyLabelFallbackMap[labelName]
                                    if (!fallbackLabel.isNullOrBlank()) {
                                        val fallbackUrl = "${NewsCategories.BASE_URL}/search/label/${Uri.encode(fallbackLabel)}"
                                        val (_, fallbackHtml) = fetchHtml(fallbackUrl, cookie)
                                        if (!fallbackHtml.isNullOrBlank()) {
                                            rawHtml = fallbackHtml
                                        }
                                    }
                                }

                                val cleanedHtml = cleanPortalHtml(rawHtml)
                                return WebResourceResponse(
                                    "text/html",
                                    "UTF-8",
                                    ByteArrayInputStream(cleanedHtml.toByteArray(Charsets.UTF_8))
                                )
                            }
                        } catch (_: Exception) {
                            // Fall back to WebView's default loader
                        }
                    }

                    return null
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val targetUri = request?.url ?: return false
                    val scheme = targetUri.scheme ?: ""

                    if (scheme == "http" || scheme == "https") {
                        val host = (targetUri.host ?: "").lowercase()
                        val isInAppHost = host.contains("banglajanapad.com") ||
                            host.contains("blogspot.com") ||
                            host.contains("blogger.com") ||
                            host.contains("accounts.google.com") ||
                            host.contains("myaccount.google.com") ||
                            host.contains("accounts.youtube.com") ||
                            host.contains("gstatic.com") ||
                            host.contains("googleusercontent.com")
                        if (isInAppHost) {
                            return false
                        } else {
                            return try {
                                val intent = Intent(Intent.ACTION_VIEW, targetUri)
                                context.startActivity(intent)
                                true
                            } catch (e: Exception) {
                                false
                            }
                        }
                    } else if (scheme in listOf("tel", "mailto", "sms", "whatsapp")) {
                        return try {
                            val intent = Intent(Intent.ACTION_VIEW, targetUri)
                            context.startActivity(intent)
                            true
                        } catch (e: Exception) {
                            true
                        }
                    }
                    return false
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    url?.let {
                        lastRequestedUrl.value = it
                        onUrlChanged(it)
                    }
                    onError(false, "")
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    url?.let {
                        lastRequestedUrl.value = it
                        onUrlChanged(it)
                    }
                    view?.title?.let { onTitleChanged(it) }

                    // Fix icon fonts (FontAwesome 6 + 4.7), side-menu social URLs, and 90-120Hz touch scroll CSS
                    view?.evaluateJavascript(
                        """
                        (function(){
                            var style = document.getElementById('bj-custom-style');
                            if (!style) {
                                style = document.createElement('style');
                                style.id = 'bj-custom-style';
                                style.innerHTML = [
                                    'html, body { -webkit-overflow-scrolling: touch; overscroll-behavior-y: contain; }',
                                    'img { content-visibility: auto; }',
                                    '.scroll, .scroll_01, .scroll_02, .footer-scroll, .footer-scroll_01, .ticker { border-top: 0.5px solid rgba(0,0,0,0.15) !important; border-bottom: 0.5px solid rgba(0,0,0,0.15) !important; box-shadow: none !important; }',
                                    '.fa-brands, .fab { font-family: "Font Awesome 6 Brands" !important; font-weight: 400 !important; font-style: normal !important; display: inline-block !important; }',
                                    '.fa-solid, .fas { font-family: "Font Awesome 6 Free" !important; font-weight: 900 !important; font-style: normal !important; display: inline-block !important; }',
                                    '.fa-regular, .far { font-family: "Font Awesome 6 Free" !important; font-weight: 400 !important; font-style: normal !important; display: inline-block !important; }',
                                    '.fa { font-family: "FontAwesome", "Font Awesome 6 Free", "Font Awesome 6 Brands" !important; font-style: normal !important; display: inline-block !important; }',
                                    '.mvn-social-box a { display: inline-flex !important; align-items: center !important; justify-content: center !important; vertical-align: middle !important; }',
                                    '.mvn-social-box a i, .social-links-left a i, .oib-apps a i { visibility: visible !important; opacity: 1 !important; }'
                                ].join(' ');
                                document.head.appendChild(style);
                            }
                            var links = document.querySelectorAll('.mvn-social-box a, .social-links-left a, .oib-apps a');
                            for (var i = 0; i < links.length; i++) {
                                var h = links[i].getAttribute('href') || '';
                                if (h.indexOf('www.') === 0) {
                                    links[i].setAttribute('href', 'https://' + h);
                                }
                            }
                        })();
                        """.trimIndent(),
                        null
                    )
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        val desc = error?.description?.toString() ?: "ইন্টারনেট সংযোগ বিচ্ছিন্ন"
                        onError(true, desc)
                    }
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?
                ) {
                    handler?.cancel()
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    super.onProgressChanged(view, newProgress)
                    onProgressChanged(newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    super.onReceivedTitle(view, title)
                    title?.let { onTitleChanged(it) }
                }
            }

            loadUrl(url)
        }
    }

    DisposableEffect(webView) {
        onWebViewCreated(webView)
        onDispose {
            webView.stopLoading()
        }
    }

    AndroidView(
        factory = { webView },
        update = { wv ->
            val currentWebUrl = wv.url ?: ""
            if (url.isNotBlank() &&
                !NewsCategories.matchesUrl(lastRequestedUrl.value, url) &&
                !NewsCategories.matchesUrl(currentWebUrl, url)
            ) {
                lastRequestedUrl.value = url
                wv.loadUrl(url)
            }
        },
        modifier = modifier.fillMaxSize()
    )
}
