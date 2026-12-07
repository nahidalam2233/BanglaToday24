===================================================================
Dainik Bangla Janapad (দৈনিক বাংলা জনপদ) - Release APK v1.0.6
===================================================================

[Updates in v1.0.6]:
1. Fixed Social Media & Menu Icons (Critical Fix):
   - Fixed regex bug that inadvertently stripped valid cdnjs.cloudflare.com stylesheets
     (FontAwesome 6.5.0, FontAwesome 4.7.0, LineAwesome 1.3.0, TailwindCSS).
   - Added instant inline SVG icons for Facebook, YouTube, X/Twitter, Instagram,
     LinkedIn, Pinterest, and automatic webfont fallback for UI/menu icons so icons
     load 100% reliably even on slow or restricted mobile networks.
   - Fixed relative Facebook URL in side drawer and broken mobile header logo link.

2. Real-Time Category Sync with banglajanapad.com:
   - Added CategorySyncManager to dynamically sync active Blogger labels directly from
     https://www.banglajanapad.com/feeds/posts/summary?alt=json&max-results=0 (~6 KB).
   - Auto-syncs on app launch, resume, refresh, reconnect, and every 5 minutes with
     offline JSON cache, Bengali Unicode normalization (য়/য+়), and deduplication.
   - Added 3-tier smart fallback for empty site-menu links (live label match -> curated alias
     -> live Blogger keyword search -> latest news).

3. Ultra-Smooth 90Hz - 120Hz Experience & Bug Fixes:
   - Kept WebView mounted across bottom-tab switches (zero reload & preserved scroll/backstack).
   - Reinforced 90Hz-120Hz preferredDisplayModeId & preferredRefreshRate on launch/attach/resume.
   - Removed heavy mobile backdrop-filter blur from fixed header & enabled GPU compositing.
   - Added smooth animated loading progress bar, GPU splash animation, and dynamic Scroll-to-Top FAB.
   - Fixed stale BackHandler state, deep-link/notification navigation while on News tab,
     WebView lifecycle pause/resume/destroy, and normalized bookmark URL matching.

[APK Details]:
- App Name: Bangla Janapad (দৈনিক বাংলা জনপদ)
- Package Name: com.nahidalam.banglatoday24
- Version Code: 7
- Version Name: 1.0.6
- Signature Schemes: Verified APK Signature Scheme v2 & v3 (Release)
===================================================================
