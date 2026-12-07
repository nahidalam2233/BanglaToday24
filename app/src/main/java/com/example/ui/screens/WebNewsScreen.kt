package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.NewsCategories
import com.example.data.preferences.AppPreferences
import com.example.sync.CategorySyncManager
import com.example.ui.components.CategoryBar
import com.example.ui.components.NewsTopAppBar
import com.example.ui.components.NewsWebView
import com.example.ui.components.OfflineErrorView
import com.example.util.rememberNetworkStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun WebNewsScreen(
    navigationUrl: String = NewsCategories.BASE_URL,
    navigationToken: Long = 0L,
    clearCacheToken: Long = 0L,
    isActiveTab: Boolean = true,
    onNavigateToBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val preferences = remember { AppPreferences.getInstance(context) }

    val isOnline by rememberNetworkStatus()
    var wasOffline by remember { mutableStateOf(false) }
    var showRestoredBanner by remember { mutableStateOf(false) }

    var currentUrl by remember { mutableStateOf(navigationUrl) }
    var pageTitle by remember { mutableStateOf("দৈনিক বাংলা জনপদ") }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }
    var scrollY by remember { mutableIntStateOf(0) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var handledNavToken by remember { mutableLongStateOf(navigationToken) }
    var handledClearCacheToken by remember { mutableLongStateOf(clearCacheToken) }

    val showScrollToTop by remember { derivedStateOf { scrollY > 450 } }

    val categories by CategorySyncManager.categories.collectAsStateWithLifecycle()
    val bookmarks by preferences.bookmarks.collectAsStateWithLifecycle()
    val isBookmarked = remember(bookmarks, currentUrl) {
        bookmarks.any { NewsCategories.matchesUrl(it.url, currentUrl) }
    }

    // Periodic real-time category sync while app is open (every 5 minutes)
    LaunchedEffect(Unit) {
        CategorySyncManager.syncCategories(context, force = false)
        while (isActive) {
            delay(5 * 60 * 1000L)
            if (isOnline) {
                CategorySyncManager.syncCategories(context, force = false)
            }
        }
    }

    // Handle external navigation requests (bookmarks, notifications, deep links, Blogger Sign in)
    LaunchedEffect(navigationToken, webViewInstance) {
        val wv = webViewInstance ?: return@LaunchedEffect
        if (navigationToken != handledNavToken && navigationUrl.isNotBlank()) {
            handledNavToken = navigationToken
            hasError = false
            errorMsg = ""
            currentUrl = navigationUrl
            isLoading = true
            progress = 18
            wv.loadUrl(navigationUrl)
        }
    }

    // Clear WebView HTTP cache when requested from Settings
    LaunchedEffect(clearCacheToken, webViewInstance) {
        val wv = webViewInstance ?: return@LaunchedEffect
        if (clearCacheToken != handledClearCacheToken) {
            handledClearCacheToken = clearCacheToken
            wv.clearCache(true)
        }
    }

    // React to network state changes: show banners and auto-retry/re-sync on reconnection
    LaunchedEffect(isOnline) {
        if (!isOnline) {
            wasOffline = true
            showRestoredBanner = false
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = "কোনো ইন্টারনেট সংযোগ নেই • অফলাইন মোডে আছেন",
                actionLabel = "ঠিক আছে",
                duration = SnackbarDuration.Short
            )
        } else {
            if (wasOffline) {
                wasOffline = false
                hasError = false
                errorMsg = ""
                showRestoredBanner = true

                // Re-sync live website categories & reload page on reconnect
                CategorySyncManager.syncCategories(context, force = true)
                webViewInstance?.let { wv ->
                    if (wv.url.isNullOrBlank()) {
                        wv.loadUrl(currentUrl)
                    } else {
                        wv.reload()
                    }
                }

                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = "ইন্টারনেট সংযোগ ফিরে এসেছে!",
                    duration = SnackbarDuration.Short
                )

                delay(3000)
                showRestoredBanner = false
            }
        }
    }

    // Reliable observable BackHandler ONLY when the News tab is active
    BackHandler(enabled = isActiveTab && canGoBack) {
        webViewInstance?.let { wv ->
            if (wv.canGoBack()) {
                wv.goBack()
            } else {
                canGoBack = false
            }
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                NewsTopAppBar(
                    title = pageTitle,
                    url = currentUrl,
                    progress = progress,
                    isLoading = isLoading,
                    isBookmarked = isBookmarked,
                    onBookmarkToggle = {
                        if (isBookmarked) {
                            preferences.removeBookmark(currentUrl)
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("সংবাদ সংরক্ষণ থেকে সরানো হয়েছে")
                            }
                        } else {
                            preferences.addBookmark(
                                title = if (pageTitle.isNotBlank()) pageTitle else "দৈনিক বাংলা জনপদ সংবাদ",
                                url = currentUrl
                            )
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar("সংবাদ সফলভাবে সংরক্ষিত হয়েছে!")
                            }
                        }
                    },
                    onShare = {
                        shareArticle(context, pageTitle, currentUrl)
                    },
                    onRefresh = {
                        hasError = false
                        errorMsg = ""
                        isLoading = true
                        progress = 20
                        CategorySyncManager.syncCategories(context, force = true)
                        val wv = webViewInstance
                        if (wv?.url.isNullOrBlank()) {
                            wv?.loadUrl(currentUrl)
                        } else {
                            wv?.reload()
                        }
                    },
                    onOpenExternal = {
                        openInBrowser(context, currentUrl)
                    }
                )

                CategoryBar(
                    categories = categories,
                    selectedCategoryUrl = currentUrl,
                    onCategorySelected = { category ->
                        hasError = false
                        errorMsg = ""
                        currentUrl = category.url
                        isLoading = true
                        progress = 20
                        scrollY = 0
                        webViewInstance?.loadUrl(category.url)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(
                visible = !isOnline,
                enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "কোনো ইন্টারনেট সংযোগ নেই • অফলাইন মোড",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showRestoredBanner,
                enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
            ) {
                Surface(
                    color = Color(0xFF00796B),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ইন্টারনেট সংযোগ ফিরে এসেছে",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                NewsWebView(
                    initialUrl = navigationUrl,
                    onWebViewCreated = { wv ->
                        webViewInstance = wv
                    },
                    onProgressChanged = { newProgress ->
                        progress = newProgress
                        isLoading = newProgress < 100
                    },
                    onTitleChanged = { title ->
                        if (title.isNotBlank()) {
                            pageTitle = title
                        }
                    },
                    onUrlChanged = { newUrl ->
                        currentUrl = newUrl
                    },
                    onCanGoBackChanged = { back ->
                        canGoBack = back
                    },
                    onScrollYChanged = { y ->
                        scrollY = y
                    },
                    onError = { err, msg ->
                        hasError = err
                        errorMsg = msg
                    }
                )

                if (hasError) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        OfflineErrorView(
                            errorMsg = errorMsg,
                            onRetry = {
                                if (isOnline) {
                                    hasError = false
                                    errorMsg = ""
                                    isLoading = true
                                    CategorySyncManager.syncCategories(context, force = true)
                                    val wv = webViewInstance
                                    if (wv?.url.isNullOrBlank()) {
                                        wv?.loadUrl(currentUrl)
                                    } else {
                                        wv?.reload()
                                    }
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("দয়া করে ইন্টারনেট সংযোগ চালু করুন")
                                    }
                                }
                            },
                            onOpenBookmarks = onNavigateToBookmarks,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Dynamic Floating Scroll-to-Top button — appears smoothly only after scrolling down
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToTop && !hasError,
                    enter = fadeIn(tween(160, easing = FastOutSlowInEasing)) + scaleIn(tween(160), initialScale = 0.85f),
                    exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.85f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 14.dp)
                ) {
                    FloatingActionButton(
                        onClick = {
                            webViewInstance?.evaluateJavascript(
                                "window.scrollTo({ top: 0, behavior: 'smooth' });",
                                null
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scroll_to_top_fab"),
                        containerColor = colorResource(R.color.news_primary).copy(alpha = 0.92f),
                        contentColor = Color.White
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "শীর্ষে যান",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun shareArticle(context: Context, title: String, url: String) {
    try {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n\nবিস্তারিত পড়ুন দৈনিক বাংলা জনপদ-এ:\n$url")
        }
        context.startActivity(Intent.createChooser(shareIntent, "সংবাদ শেয়ার করুন"))
    } catch (_: Exception) {
        // Fallback
    }
}

private fun openInBrowser(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        // Fallback
    }
}
