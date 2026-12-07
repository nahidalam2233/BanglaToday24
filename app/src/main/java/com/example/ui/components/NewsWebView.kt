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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.model.NewsCategories
import com.example.sync.CategorySyncManager
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit

private val webPreloadClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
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

// CRITICAL: Strict negative lookbehinds so valid cdnjs.cloudflare.com stylesheets
// (FontAwesome 6.5, FontAwesome 4.7, LineAwesome, TailwindCSS) are NEVER removed!
private val brokenPreconnectRegex = Regex(
    """<link[^>]+(?:(?<![a-zA-Z0-9.-])28\.2bp\.blogspot\.com|(?<![a-zA-Z0-9-])dnjs\.cloudflare\.com|(?<![a-zA-Z0-9.-])web\.themebari\.com)[^>]*>""",
    RegexOption.IGNORE_CASE
)

private val brokenDnjsHostRegex = Regex("""(?<![a-zA-Z0-9-])dnjs\.cloudflare\.com""", RegexOption.IGNORE_CASE)
private val broken28BpHostRegex = Regex("""(?<![a-zA-Z0-9.-])28\.2bp\.blogspot\.com""", RegexOption.IGNORE_CASE)

private val htmlResponseHeaders = mapOf(
    "Content-Type" to "text/html; charset=UTF-8",
    "Cache-Control" to "no-cache"
)

private const val ENHANCE_PAGE_JS = """
(function(){
    var style = document.getElementById('bj-custom-style');
    if (!style) {
        style = document.createElement('style');
        style.id = 'bj-custom-style';
        style.innerHTML = [
            'html, body { -webkit-overflow-scrolling: touch; overscroll-behavior-y: contain; }',
            'img { content-visibility: auto; }',
            /* Remove heavy mobile blur filters that drop frames on 90-120Hz panels */
            '.top-bar { backdrop-filter: none !important; -webkit-backdrop-filter: none !important; transform: translateZ(0); will-change: transform; }',
            '#mvn-side-drawer { will-change: left, transform; backface-visibility: hidden; }',
            '.scroll, .scroll_01, .scroll_02, .footer-scroll, .footer-scroll_01, .ticker { border-top: 0.5px solid rgba(0,0,0,0.15) !important; border-bottom: 0.5px solid rgba(0,0,0,0.15) !important; box-shadow: none !important; }',
            /* Restore proper FontAwesome 6 + 4.7 font families without weight conflicts */
            '.fa-brands, .fab { font-family: "Font Awesome 6 Brands" !important; font-weight: 400 !important; font-style: normal !important; display: inline-flex !important; align-items: center; justify-content: center; line-height: 1 !important; }',
            '.fa-solid, .fas { font-family: "Font Awesome 6 Free" !important; font-weight: 900 !important; font-style: normal !important; display: inline-flex !important; align-items: center; justify-content: center; line-height: 1 !important; }',
            '.fa-regular, .far { font-family: "Font Awesome 6 Free" !important; font-weight: 400 !important; font-style: normal !important; display: inline-flex !important; align-items: center; justify-content: center; line-height: 1 !important; }',
            '.fa:not(.fa-brands):not(.fa-solid):not(.fa-regular) { font-family: "FontAwesome", "Font Awesome 6 Free", "Font Awesome 6 Brands" !important; font-weight: 400 !important; font-style: normal !important; display: inline-flex !important; align-items: center; justify-content: center; line-height: 1 !important; }',
            '.mvn-social-box { display: flex !important; align-items: center !important; justify-content: center !important; flex-wrap: wrap !important; gap: 8px !important; margin-top: 14px !important; }',
            '.mvn-social-box a { display: inline-flex !important; align-items: center !important; justify-content: center !important; width: 34px !important; height: 34px !important; border-radius: 50% !important; color: #fff !important; margin: 0 !important; line-height: 1 !important; text-decoration: none !important; }',
            '.mvn-social-box a.s-fb { background: #1877F2 !important; }',
            '.mvn-social-box a.s-tw { background: #0F1419 !important; }',
            '.mvn-social-box a.s-yt { background: #FF0000 !important; }',
            '.mvn-social-box a.s-pn { background: #E60023 !important; }',
            '.mvn-social-box a.s-ig { background: linear-gradient(45deg,#f09433,#e6683c,#dc2743,#cc2366,#bc1888) !important; }',
            '.oib-apps { display: flex !important; align-items: center !important; justify-content: center !important; flex-wrap: wrap !important; gap: 10px !important; }',
            '.oib-apps a { display: inline-flex !important; align-items: center !important; justify-content: center !important; color: #fff !important; text-decoration: none !important; }',
            '.mvn-social-box a i, .social-links-left a i, .oib-apps a i { visibility: visible !important; opacity: 1 !important; color: inherit !important; }',
            'i.bj-svg-icon:before, i.bj-svg-icon:after { content: none !important; display: none !important; }',
            'i.bj-svg-icon svg { width: 1em; height: 1em; fill: currentColor; display: block; flex-shrink: 0; }'
        ].join(' ');
        document.head.appendChild(style);
    }

    /* Fix relative social links missing https:// protocol */
    var links = document.querySelectorAll('.mvn-social-box a, .social-links-left a, .oib-apps a');
    for (var i = 0; i < links.length; i++) {
        var h = (links[i].getAttribute('href') || '').trim();
        if (h.indexOf('www.') === 0) {
            links[i].setAttribute('href', 'https://' + h);
        }
    }

    /* Fix broken mobile header logo link pointing to a raw truncated image URL */
    var mobLogo = document.querySelector('.mobile-header .logo-link');
    if (mobLogo) {
        var lh = mobLogo.getAttribute('href') || '';
        if (lh.indexOf('googleusercontent.com') !== -1) {
            mobLogo.setAttribute('href', '/');
        }
    }

    /* Bulletproof inline SVG paths for social & menu icons when webfont is slow/blocked */
    var SVG_MAP = {
        'facebook': '<path d="M22.675 0h-21.35C.597 0 0 .597 0 1.326v21.348C0 23.403.597 24 1.326 24H12.82v-9.294H9.692v-3.622h3.128V8.413c0-3.1 1.893-4.788 4.659-4.788 1.325 0 2.463.099 2.795.143v3.24l-1.918.001c-1.504 0-1.795.715-1.795 1.763v2.313h3.587l-.467 3.622h-3.12V24h6.116C23.403 24 24 23.403 24 22.674V1.326C24 .597 23.403 0 22.675 0z"/>',
        'facebook-f': '<path d="M15.12 5.32H17V2.14A26.11 26.11 0 0 0 14.26 2c-2.72 0-4.58 1.66-4.58 4.7v2.62H6.61v3.56h3.07V22h3.68v-9.12h3.06l.46-3.56h-3.52V7.05c0-1.05.29-1.73 1.76-1.73z"/>',
        'youtube': '<path d="M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.015 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z"/>',
        'twitter': '<path d="M18.244 2.25h3.308l-7.227 8.26 8.502 11.24H16.17l-5.214-6.817L4.99 21.75H1.68l7.73-8.835L1.254 2.25H8.08l4.713 6.231zm-1.161 17.52h1.833L7.084 4.126H5.117z"/>',
        'instagram': '<path d="M12 2.163c3.204 0 3.584.012 4.85.07 3.252.148 4.771 1.691 4.919 4.919.058 1.265.069 1.645.069 4.849 0 3.205-.012 3.584-.069 4.849-.149 3.225-1.664 4.771-4.919 4.919-1.266.058-1.644.07-4.85.07-3.204 0-3.584-.012-4.849-.07-3.26-.149-4.771-1.699-4.919-4.92-.058-1.265-.07-1.644-.07-4.849 0-3.204.013-3.583.07-4.849.149-3.227 1.664-4.771 4.919-4.919 1.266-.057 1.645-.069 4.849-.069zM12 0C8.741 0 8.333.014 7.053.072 2.695.272.273 2.69.073 7.052.014 8.333 0 8.741 0 12c0 3.259.014 3.668.072 4.948.2 4.358 2.618 6.78 6.98 6.98C8.333 23.986 8.741 24 12 24c3.259 0 3.668-.014 4.948-.072 4.354-.2 6.782-2.618 6.979-6.98.059-1.28.073-1.689.073-4.948 0-3.259-.014-3.667-.072-4.947-.196-4.354-2.617-6.78-6.979-6.98C15.668.014 15.259 0 12 0zm0 5.838a6.162 6.162 0 1 0 0 12.324 6.162 6.162 0 0 0 0-12.324zM12 16a4 4 0 1 1 0-8 4 4 0 0 1 0 8zm6.406-11.845a1.44 1.44 0 1 0 0 2.881 1.44 1.44 0 0 0 0-2.881z"/>',
        'linkedin': '<path d="M20.447 20.452h-3.554v-5.569c0-1.328-.027-3.037-1.852-3.037-1.853 0-2.136 1.445-2.136 2.939v5.667H9.351V9h3.414v1.561h.046c.477-.9 1.637-1.85 3.37-1.85 3.601 0 4.267 2.37 4.267 5.455v6.286zM5.337 7.433a2.062 2.062 0 0 1-2.063-2.065 2.064 2.064 0 1 1 2.063 2.065zm1.782 13.019H3.555V9h3.564v11.452zM22.225 0H1.771C.792 0 0 .774 0 1.729v20.542C0 23.227.792 24 1.771 24h20.451C23.2 24 24 23.227 24 22.271V1.729C24 .774 23.2 0 22.225 0z"/>',
        'pinterest': '<path d="M12.017 0C5.396 0 .029 5.367.029 11.987c0 5.079 3.158 9.417 7.618 11.162-.105-.949-.199-2.403.041-3.439.219-.937 1.406-5.957 1.406-5.957s-.359-.72-.359-1.781c0-1.663.967-2.911 2.168-2.911 1.024 0 1.518.769 1.518 1.688 0 1.029-.653 2.567-.992 3.992-.285 1.193.6 2.165 1.775 2.165 2.128 0 3.768-2.245 3.768-5.487 0-2.861-2.063-4.869-5.008-4.869-3.41 0-5.409 2.562-5.409 5.199 0 1.033.394 2.143.889 2.741.099.12.112.225.085.345-.09.375-.293 1.199-.334 1.363-.053.225-.172.271-.401.165-1.495-.69-2.433-2.878-2.433-4.646 0-3.776 2.748-7.252 7.92-7.252 4.158 0 7.392 2.967 7.392 6.923 0 4.135-2.607 7.462-6.233 7.462-1.214 0-2.354-.629-2.758-1.379l-.749 2.848c-.269 1.045-1.004 2.352-1.498 3.146 1.123.345 2.306.535 3.55.535 6.607 0 11.985-5.365 11.985-11.987C23.97 5.39 18.592.026 11.985.026L12.017 0z"/>',
        'whatsapp': '<path d="M12.031 6.172c-3.181 0-5.767 2.586-5.768 5.766-.001 1.298.38 2.27 1.019 3.287l-.582 2.128 2.182-.573c.978.58 1.911.928 3.145.929 3.178 0 5.767-2.587 5.768-5.766.001-3.187-2.575-5.77-5.764-5.771zm3.392 8.244c-.144.405-.837.774-1.17.824-.299.045-.677.063-1.092-.069-.252-.08-.575-.187-.988-.365-1.739-.751-2.874-2.502-2.961-2.617-.087-.116-.708-.94-.708-1.793s.448-1.273.607-1.446c.159-.173.346-.217.462-.217l.332.006c.106.005.249-.04.39.298.144.347.491 1.2.534 1.287.043.087.072.188.014.304-.058.116-.087.188-.173.289l-.26.304c-.087.086-.177.18-.076.354.101.174.449.741.964 1.201.662.591 1.221.774 1.394.86s.274.072.376-.043c.101-.116.433-.506.549-.68.116-.173.231-.145.39-.087s1.011.477 1.184.564.289.13.332.202c.045.072.045.419-.1.824zM12 0C5.373 0 0 5.373 0 12c0 2.126.555 4.2 1.606 6.028L0 24l6.15-1.613A11.944 11.944 0 0 0 12 24c6.627 0 12-5.373 12-12S18.627 0 12 0z"/>',
        'bars': '<path d="M3 6h18v2H3V6zm0 5h18v2H3v-2zm0 5h18v2H3v-2z"/>',
        'search': '<path d="M15.5 14h-.79l-.28-.27A6.471 6.471 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z"/>',
        'bookmark': '<path d="M17 3H7c-1.1 0-2 .9-2 2v16l7-3 7 3V5c0-1.1-.9-2-2-2zm0 15-5-2.18L7 18V5h10v13z"/>',
        'house': '<path d="M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"/>',
        'arrow-up': '<path d="M4 12l1.41 1.41L11 7.83V20h2V7.83l5.58 5.59L20 12l-8-8-8 8z"/>',
        'angle-double-right': '<path d="M6.41 6L5 7.41 9.58 12 5 16.59 6.41 18l6-6-6-6zm6 0L11 7.41 15.58 12 11 16.59 12.41 18l6-6-6-6z"/>',
        'times': '<path d="M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/>'
    };

    function pickSvgKey(el) {
        var c = ' ' + (el.className || '') + ' ';
        if (c.indexOf(' fa-square-facebook ') !== -1) return 'facebook';
        if (c.indexOf(' fa-facebook-f ') !== -1) return 'facebook-f';
        if (c.indexOf(' fa-facebook ') !== -1) return 'facebook-f';
        if (c.indexOf(' fa-square-youtube ') !== -1 || c.indexOf(' fa-youtube-play ') !== -1 || c.indexOf(' fa-youtube ') !== -1) return 'youtube';
        if (c.indexOf(' fa-square-x-twitter ') !== -1 || c.indexOf(' fa-x-twitter ') !== -1 || c.indexOf(' fa-twitter ') !== -1) return 'twitter';
        if (c.indexOf(' fa-instagram ') !== -1) return 'instagram';
        if (c.indexOf(' fa-linkedin ') !== -1 || c.indexOf(' fa-linkedin-in ') !== -1) return 'linkedin';
        if (c.indexOf(' fa-pinterest ') !== -1) return 'pinterest';
        if (c.indexOf(' fa-whatsapp ') !== -1) return 'whatsapp';
        if (c.indexOf(' fa-bars ') !== -1) return 'bars';
        if (c.indexOf(' fa-search ') !== -1 || c.indexOf(' fa-magnifying-glass ') !== -1) return 'search';
        if (c.indexOf(' fa-bookmark ') !== -1) return 'bookmark';
        if (c.indexOf(' fa-house ') !== -1 || c.indexOf(' fa-house-chimney ') !== -1) return 'house';
        if (c.indexOf(' fa-arrow-up ') !== -1) return 'arrow-up';
        if (c.indexOf(' fa-angle-double-right ') !== -1) return 'angle-double-right';
        if (c.indexOf(' fa-times ') !== -1 || c.indexOf(' fa-xmark ') !== -1) return 'times';
        return null;
    }

    function applySvgToElement(el, key) {
        if (!key || !SVG_MAP[key] || el.classList.contains('bj-svg-icon')) return;
        el.classList.add('bj-svg-icon');
        el.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true">' + SVG_MAP[key] + '</svg>';
    }

    /* Always render crisp instant SVGs inside social boxes so icons NEVER disappear on slow/blocked CDNs */
    function ensureSocialIcons() {
        var socialIcons = document.querySelectorAll('.mvn-social-box i, .social-links-left i, .oib-apps i');
        for (var j = 0; j < socialIcons.length; j++) {
            var k = pickSvgKey(socialIcons[j]);
            if (k) applySvgToElement(socialIcons[j], k);
        }
    }

    /* Fallback for remaining FA UI icons ONLY if the FontAwesome webfont failed to load */
    function ensureUiIconsFallback() {
        var fa6Loaded = false;
        var fa4Loaded = false;
        try {
            if (document.fonts && document.fonts.check) {
                fa6Loaded = document.fonts.check('900 16px "Font Awesome 6 Free"');
                fa4Loaded = document.fonts.check('400 16px "FontAwesome"');
            }
        } catch (e) {}
        if (fa6Loaded && fa4Loaded) return;

        var allIcons = document.querySelectorAll('i.fa, i.fas, i.far, i.fab, i.fa-solid, i.fa-regular, i.fa-brands');
        for (var m = 0; m < allIcons.length; m++) {
            var el = allIcons[m];
            var cs = ' ' + (el.className || '') + ' ';
            var isFa4 = cs.indexOf(' fa ') !== -1 && cs.indexOf(' fa-solid ') === -1 && cs.indexOf(' fa-brands ') === -1 && cs.indexOf(' fa-regular ') === -1;
            if ((isFa4 && !fa4Loaded) || (!isFa4 && !fa6Loaded)) {
                var key = pickSvgKey(el);
                if (key) applySvgToElement(el, key);
            }
        }
    }

    ensureSocialIcons();
    if (document.fonts && document.fonts.ready) {
        document.fonts.ready.then(function(){
            setTimeout(ensureUiIconsFallback, 250);
        });
    }
    setTimeout(ensureUiIconsFallback, 1600);
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NewsWebView(
    initialUrl: String,
    onWebViewCreated: (WebView) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onTitleChanged: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onScrollYChanged: (Int) -> Unit,
    onError: (hasError: Boolean, errorMsg: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val webView = remember {
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )

            // Full hardware acceleration & smooth 90Hz-120Hz touch/fling scrolling
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isScrollbarFadingEnabled = true
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_ALWAYS

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                setOnScrollChangeListener { _, _, scrollY, _, _ ->
                    onScrollYChanged(scrollY)
                }
            }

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

                private fun isEmptyBloggerListing(html: String): Boolean {
                    return html.contains("no-blog-posts") || html.contains("query-error")
                }

                private fun cleanPortalHtml(rawHtml: String): String {
                    return rawHtml
                        .replace(brokenPreconnectRegex, "")
                        .replace(broken28BpHostRegex, "2.bp.blogspot.com")
                        .replace(brokenDnjsHostRegex, "cdnjs.cloudflare.com")
                        .replace("href='www.facebook.com/", "href='https://www.facebook.com/")
                        .replace("href=\"www.facebook.com/", "href=\"https://www.facebook.com/")
                }

                private fun buildHtmlResponse(html: String): WebResourceResponse {
                    val bytes = html.toByteArray(Charsets.UTF_8)
                    return WebResourceResponse(
                        "text/html",
                        "UTF-8",
                        200,
                        "OK",
                        htmlResponseHeaders,
                        ByteArrayInputStream(bytes)
                    )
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
                            200,
                            "OK",
                            mapOf("Content-Type" to "text/plain"),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }

                    // Clean portal HTML and gracefully resolve empty/misspelled site-menu category links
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
                                if (path.startsWith("/search/label/") && isEmptyBloggerListing(rawHtml)) {
                                    val encodedSeg = path.removePrefix("/search/label/").substringBefore("/")
                                    val labelName = Uri.decode(encodedSeg).trim()

                                    // 1. Resolve via real-time active labels (handles Unicode য় vs য+় & curated aliases)
                                    val resolvedLabel = CategorySyncManager.resolveActiveLabel(labelName)
                                    if (!resolvedLabel.isNullOrBlank() && resolvedLabel != labelName) {
                                        val (_, resolvedHtml) = fetchHtml(
                                            NewsCategories.buildLabelUrl(resolvedLabel),
                                            cookie
                                        )
                                        if (!resolvedHtml.isNullOrBlank() && !isEmptyBloggerListing(resolvedHtml)) {
                                            rawHtml = resolvedHtml
                                        }
                                    }

                                    // 2. If still empty (e.g. a district link without exact label), try live site search
                                    if (isEmptyBloggerListing(rawHtml) && labelName.isNotBlank()) {
                                        val searchUrl = "${NewsCategories.BASE_URL}/search?q=${Uri.encode(labelName)}"
                                        val (_, searchHtml) = fetchHtml(searchUrl, cookie)
                                        if (!searchHtml.isNullOrBlank() && !isEmptyBloggerListing(searchHtml)) {
                                            rawHtml = searchHtml
                                        }
                                    }

                                    // 3. Final safety net: show latest country news instead of a dead 0-post screen
                                    if (isEmptyBloggerListing(rawHtml)) {
                                        val (_, latestHtml) = fetchHtml(
                                            NewsCategories.buildLabelUrl("সারাদেশ"),
                                            cookie
                                        )
                                        if (!latestHtml.isNullOrBlank() && !isEmptyBloggerListing(latestHtml)) {
                                            rawHtml = latestHtml
                                        }
                                    }
                                }

                                return buildHtmlResponse(cleanPortalHtml(rawHtml))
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
                    val scheme = (targetUri.scheme ?: "").lowercase()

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
                        }
                        return try {
                            val intent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            true
                        } catch (_: Exception) {
                            false
                        }
                    } else if (scheme in listOf("tel", "mailto", "sms", "whatsapp", "fb", "instagram", "twitter", "intent")) {
                        return try {
                            val intent = if (scheme == "intent") {
                                Intent.parseUri(targetUri.toString(), Intent.URI_INTENT_SCHEME)
                            } else {
                                Intent(Intent.ACTION_VIEW, targetUri)
                            }.apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            true
                        } catch (_: Exception) {
                            true
                        }
                    }
                    return false
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    onCanGoBackChanged(view?.canGoBack() == true)
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    url?.let { onUrlChanged(it) }
                    onCanGoBackChanged(view?.canGoBack() == true)
                    onError(false, "")
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    url?.let { onUrlChanged(it) }
                    view?.title?.let { onTitleChanged(it) }
                    onCanGoBackChanged(view?.canGoBack() == true)
                    view?.evaluateJavascript(ENHANCE_PAGE_JS, null)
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

            loadUrl(initialUrl)
        }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    webView.onResume()
                    webView.resumeTimers()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    webView.onPause()
                    webView.pauseTimers()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onWebViewCreated(webView)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webView.stopLoading()
            webView.onPause()
            webView.removeAllViews()
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier.fillMaxSize()
    )
}
