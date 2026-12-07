package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NewsCategories
import com.example.data.preferences.AppPreferences
import com.example.fcm.NotificationHelper
import com.example.sync.CategorySyncManager
import com.example.sync.NewsAutoUpdateNotifier
import com.example.ui.components.OpeningSplashScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WebNewsScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay

enum class MainNavTab(
    val labelBn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    NEWS("সংবাদ", Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "nav_tab_news"),
    BOOKMARKS("সংরক্ষিত", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_tab_bookmarks"),
    NOTIFICATIONS("বিজ্ঞপ্তি", Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_tab_notifications"),
    SETTINGS("সেটিংস", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_tab_settings")
}

class MainActivity : ComponentActivity() {

    private val targetUrlState = mutableStateOf(NewsCategories.BASE_URL)
    private val navTokenState = mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableHighRefreshRate()
        enableEdgeToEdge()

        // 1. Setup real-time category sync & notification channel immediately
        CategorySyncManager.syncCategories(this, force = true)
        NotificationHelper.createNotificationChannel(this)

        // 2. Sync FCM token and subscribe to news topics
        NotificationHelper.syncFcmToken(this)
        NotificationHelper.subscribeTopic("all")
        NotificationHelper.subscribeTopic("breaking")
        NotificationHelper.subscribeTopic("news")

        // 3. Automated news check & periodic schedule
        NewsAutoUpdateNotifier.checkForNewPosts(this)
        NewsAutoUpdateNotifier.schedulePeriodicCheck(this)

        // 4. Process launch Intent (from notification or deep link)
        extractUrlFromIntent(intent, bumpToken = false)

        setContent {
            MyApplicationTheme {
                var showOpeningSplash by remember { mutableStateOf(true) }

                LaunchedEffect(Unit) {
                    delay(1150)
                    showOpeningSplash = false
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    MainAppScreen(
                        targetUrl = targetUrlState.value,
                        navigationToken = navTokenState.longValue,
                        onNavigateUrl = { url ->
                            targetUrlState.value = url
                            navTokenState.longValue += 1L
                        }
                    )

                    AnimatedVisibility(
                        visible = showOpeningSplash,
                        exit = fadeOut(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    ) {
                        OpeningSplashScreen(
                            onSkip = { showOpeningSplash = false }
                        )
                    }
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        enableHighRefreshRate()
    }

    override fun onResume() {
        super.onResume()
        enableHighRefreshRate()
        CategorySyncManager.syncCategories(this, force = false)
    }

    private fun enableHighRefreshRate() {
        try {
            window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
            val currentDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val activeMode = currentDisplay?.mode ?: return
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == activeMode.physicalWidth &&
                        it.physicalHeight == activeMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: currentDisplay.supportedModes.maxByOrNull { it.refreshRate }
                ?: return

            val attrs = window.attributes
            var changed = false
            if (bestMode.refreshRate > activeMode.refreshRate && attrs.preferredDisplayModeId != bestMode.modeId) {
                attrs.preferredDisplayModeId = bestMode.modeId
                changed = true
            }
            if (attrs.preferredRefreshRate != bestMode.refreshRate) {
                attrs.preferredRefreshRate = bestMode.refreshRate
                changed = true
            }
            if (changed) {
                window.attributes = attrs
            }
        } catch (_: Exception) {
            // Keep default display refresh rate if device restricts mode switching
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractUrlFromIntent(intent, bumpToken = true)
    }

    private fun extractUrlFromIntent(intent: Intent?, bumpToken: Boolean) {
        val extraUrl = intent?.getStringExtra(EXTRA_URL)
        val dataUri = intent?.data?.toString()
        val url = extraUrl ?: dataUri
        if (!url.isNullOrBlank()) {
            targetUrlState.value = url
            if (bumpToken) {
                navTokenState.longValue += 1L
            }
        }
    }

    companion object {
        const val EXTRA_URL = "extra_news_url"
    }
}

@Composable
fun MainAppScreen(
    targetUrl: String,
    navigationToken: Long,
    onNavigateUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val preferences = remember { AppPreferences.getInstance(context) }
    var currentTab by remember { mutableStateOf(MainNavTab.NEWS) }
    var clearCacheToken by remember { mutableLongStateOf(0L) }

    val bookmarks by preferences.bookmarks.collectAsStateWithLifecycle()
    val notifications by preferences.notifications.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            NotificationHelper.syncFcmToken(context)
            NewsAutoUpdateNotifier.checkForNewPosts(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!isGranted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Automatically switch to News tab whenever a new link/notification is opened
    LaunchedEffect(navigationToken) {
        if (navigationToken > 0L) {
            currentTab = MainNavTab.NEWS
        }
    }

    // Navigate back to NEWS tab if currently on a secondary tab
    BackHandler(enabled = currentTab != MainNavTab.NEWS) {
        currentTab = MainNavTab.NEWS
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            SlimBottomBar(
                currentTab = currentTab,
                onTabSelected = { currentTab = it },
                bookmarkCount = bookmarks.size,
                notificationCount = notifications.size,
                modifier = Modifier.testTag("bottom_nav_bar")
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Keep WebNewsScreen mounted across tab switches for instant 120Hz switching & preserved scroll/backstack
            WebNewsScreen(
                navigationUrl = targetUrl,
                navigationToken = navigationToken,
                clearCacheToken = clearCacheToken,
                isActiveTab = currentTab == MainNavTab.NEWS,
                onNavigateToBookmarks = { currentTab = MainNavTab.BOOKMARKS }
            )

            AnimatedVisibility(
                visible = currentTab != MainNavTab.NEWS,
                enter = fadeIn(tween(140, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120, easing = FastOutSlowInEasing))
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (currentTab) {
                        MainNavTab.BOOKMARKS -> {
                            BookmarksScreen(
                                onArticleClick = { url ->
                                    onNavigateUrl(url)
                                    currentTab = MainNavTab.NEWS
                                },
                                onNavigateHome = {
                                    onNavigateUrl(NewsCategories.BASE_URL)
                                    currentTab = MainNavTab.NEWS
                                }
                            )
                        }
                        MainNavTab.NOTIFICATIONS -> {
                            NotificationCenterScreen(
                                onOpenArticleUrl = { url ->
                                    onNavigateUrl(url)
                                    currentTab = MainNavTab.NEWS
                                }
                            )
                        }
                        MainNavTab.SETTINGS -> {
                            SettingsScreen(
                                onOpenUrl = { url ->
                                    onNavigateUrl(url)
                                    currentTab = MainNavTab.NEWS
                                },
                                onClearWebCache = {
                                    clearCacheToken += 1L
                                }
                            )
                        }
                        MainNavTab.NEWS -> Unit
                    }
                }
            }
        }
    }
}

@Composable
fun SlimBottomBar(
    currentTab: MainNavTab,
    onTabSelected: (MainNavTab) -> Unit,
    bookmarkCount: Int,
    notificationCount: Int,
    modifier: Modifier = Modifier
) {
    val brandRed = colorResource(R.color.news_primary)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(48.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                MainNavTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val tint = if (selected) brandRed else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onTabSelected(tab)
                            }
                            .padding(vertical = 2.dp)
                            .testTag(tab.testTag)
                    ) {
                        BadgedBox(
                            badge = {
                                if (tab == MainNavTab.BOOKMARKS && bookmarkCount > 0) {
                                    Badge(
                                        containerColor = brandRed,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = "$bookmarkCount",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                                        )
                                    }
                                } else if (tab == MainNavTab.NOTIFICATIONS && notificationCount > 0) {
                                    Badge(
                                        containerColor = brandRed,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = "$notificationCount",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.labelBn,
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = tab.labelBn,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
