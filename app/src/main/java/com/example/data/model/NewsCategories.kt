package com.example.data.model

import android.net.Uri
import java.text.Normalizer

object NewsCategories {
    const val BASE_URL = "https://www.banglajanapad.com"

    /**
     * Preferred editorial ordering of core categories when syncing live labels
     * from banglajanapad.com. Entries are matched via [canonicalBanglaKey] so
     * Unicode spelling variations (e.g. য় vs য+়) always map cleanly to the
     * exact live Blogger label.
     */
    val priorityOrderKeys: List<String> = listOf(
        "জাতীয়",
        "সারাদেশ",
        "সারা বাংলা",
        "রাজনীতি",
        "আন্তর্জাতিক",
        "অর্থনীতি",
        "খেলাধুলা",
        "বিনোদন",
        "তথ্য প্রযুক্তি",
        "অপরাধ",
        "স্থানীয় সংবাদ",
        "ময়মনসিংহ",
        "চট্টগ্রাম",
        "সুনামগঞ্জ",
        "স্বাস্থ্য",
        "শিক্ষা",
        "ইসলাম",
        "ধর্ম",
        "কৃষি",
        "সাহিত্য",
        "জনদুর্ভোগ",
        "লাইফস্টাইল / খাদ্য ও ঐতিহ্য",
        "আবহাওয়া",
        "নির্বাচন",
        "স্থানীয় সরকার নির্বাচন",
        "সারাবিশ্ব",
        "মাল্টিমিডিয়া",
        "উন্নয়ন"
    ).map { canonicalBanglaKey(it) }

    /**
     * Friendly compact display names for longer Blogger labels in the top chip bar.
     */
    private val displayLabelOverrides: Map<String, String> = mapOf(
        canonicalBanglaKey("লাইফস্টাইল / খাদ্য ও ঐতিহ্য") to "লাইফস্টাইল",
        canonicalBanglaKey("স্থানীয় সরকার নির্বাচন") to "স্থানীয় নির্বাচন",
        canonicalBanglaKey("সংবাদ / দুর্ঘটনা") to "দুর্ঘটনা",
        canonicalBanglaKey("মৃত্যু সংবাদ / দুর্ঘটনা") to "মৃত্যু সংবাদ",
        canonicalBanglaKey("অপরাধ দুর্নীতি") to "দুর্নীতি",
        canonicalBanglaKey("বিশেষ ব্যক্তিত্ব প্রতিবেদন") to "বিশেষ প্রতিবেদন"
    )

    /**
     * Verified default categories used immediately on first launch before the
     * first real-time sync completes or when offline with an empty cache.
     */
    val defaultList: List<NewsCategory> = listOf(
        NewsCategory("home", "হোম", BASE_URL),
        NewsCategory("national", "জাতীয়", buildLabelUrl("জাতীয়")),
        NewsCategory("country", "সারাদেশ", buildLabelUrl("সারাদেশ")),
        NewsCategory("sara_bangla", "সারা বাংলা", buildLabelUrl("সারা বাংলা")),
        NewsCategory("politics", "রাজনীতি", buildLabelUrl("রাজনীতি")),
        NewsCategory("international", "আন্তর্জাতিক", buildLabelUrl("আন্তর্জাতিক")),
        NewsCategory("economy", "অর্থনীতি", buildLabelUrl("অর্থনীতি")),
        NewsCategory("sports", "খেলাধুলা", buildLabelUrl("খেলাধুলা")),
        NewsCategory("entertainment", "বিনোদন", buildLabelUrl("বিনোদন")),
        NewsCategory("tech", "তথ্য প্রযুক্তি", buildLabelUrl("তথ্য প্রযুক্তি")),
        NewsCategory("crime", "অপরাধ", buildLabelUrl("অপরাধ")),
        NewsCategory("local", "স্থানীয় সংবাদ", buildLabelUrl("স্থানীয় সংবাদ")),
        NewsCategory("mymensingh", "ময়মনসিংহ", buildLabelUrl("ময়মনসিংহ")),
        NewsCategory("chattogram", "চট্টগ্রাম", buildLabelUrl("চট্টগ্রাম")),
        NewsCategory("sunamganj", "সুনামগঞ্জ", buildLabelUrl("সুনামগঞ্জ")),
        NewsCategory("health", "স্বাস্থ্য", buildLabelUrl("স্বাস্থ্য")),
        NewsCategory("education", "শিক্ষা", buildLabelUrl("শিক্ষা")),
        NewsCategory("islam", "ইসলাম", buildLabelUrl("ইসলাম")),
        NewsCategory("religion", "ধর্ম", buildLabelUrl("ধর্ম")),
        NewsCategory("agriculture", "কৃষি", buildLabelUrl("কৃষি")),
        NewsCategory("literature", "সাহিত্য", buildLabelUrl("সাহিত্য")),
        NewsCategory("public_suffering", "জনদুর্ভোগ", buildLabelUrl("জনদুর্ভোগ")),
        NewsCategory("lifestyle", "লাইফস্টাইল", buildLabelUrl("লাইফস্টাইল / খাদ্য ও ঐতিহ্য")),
        NewsCategory("weather", "আবহাওয়া", buildLabelUrl("আবহাওয়া")),
        NewsCategory("election", "নির্বাচন", buildLabelUrl("নির্বাচন")),
        NewsCategory("world", "সারাবিশ্ব", buildLabelUrl("সারাবিশ্ব")),
        NewsCategory("multimedia", "মাল্টিমিডিয়া", buildLabelUrl("মাল্টিমিডিয়া")),
        NewsCategory("development", "উন্নয়ন", buildLabelUrl("উন্নয়ন"))
    )

    // Backwards-compatible alias
    val list: List<NewsCategory> get() = defaultList

    /**
     * Fallback aliases used ONLY when a clicked website menu label currently returns 0 posts.
     */
    val emptyLabelFallbackMap: Map<String, String> = mapOf(
        canonicalBanglaKey("খেলা") to "খেলাধুলা",
        canonicalBanglaKey("কোপা") to "খেলাধুলা",
        canonicalBanglaKey("ময়মনসিংহ") to "ময়মনসিংহ",
        canonicalBanglaKey("বাণিজ্য") to "অর্থনীতি",
        canonicalBanglaKey("করপোরেট") to "অর্থনীতি",
        canonicalBanglaKey("ধর্ম ও জীবন") to "ইসলাম",
        canonicalBanglaKey("ইসলামী জীবন") to "ইসলাম",
        canonicalBanglaKey("দেশ") to "সারাদেশ",
        canonicalBanglaKey("স্বদেশ") to "সারাদেশ",
        canonicalBanglaKey("জীবনশৈলী") to "লাইফস্টাইল / খাদ্য ও ঐতিহ্য",
        canonicalBanglaKey("জীবন-যমন") to "লাইফস্টাইল / খাদ্য ও ঐতিহ্য",
        canonicalBanglaKey("ফ্যাশন") to "লাইফস্টাইল / খাদ্য ও ঐতিহ্য",
        canonicalBanglaKey("প্রযুক্তি") to "তথ্য প্রযুক্তি",
        canonicalBanglaKey("বিজ্ঞান-প্রযুক্তি") to "তথ্য প্রযুক্তি",
        canonicalBanglaKey("আইন আদালত") to "অপরাধ",
        canonicalBanglaKey("আদালত") to "অপরাধ",
        canonicalBanglaKey("ভিডিও") to "মাল্টিমিডিয়া",
        canonicalBanglaKey("ছবি") to "মাল্টিমিডিয়া",
        canonicalBanglaKey("শিল্প-সাহিত্য") to "সাহিত্য",
        canonicalBanglaKey("সংস্কৃতি") to "বিনোদন",
        canonicalBanglaKey("মুক্তমত") to "রাজনীতি",
        canonicalBanglaKey("চাকরি") to "শিক্ষা",
        canonicalBanglaKey("ক্যাম্পাস") to "শিক্ষা",
        canonicalBanglaKey("সম্পাদকের বাছাই") to "জাতীয়",
        canonicalBanglaKey("প্রবাসী সংবাদ") to "আন্তর্জাতিক",
        canonicalBanglaKey("ইতিহাস ও ঐতিহ্য") to "ঐতিহাসিক জেলা পরিচয়",
        canonicalBanglaKey("কৃতি ব্যক্তিত্ব") to "বিশেষ ব্যক্তিত্ব প্রতিবেদন",
        canonicalBanglaKey("নারীমঞ্চ") to "জাতীয়",
        canonicalBanglaKey("আমার আমি") to "বিনোদন",
        canonicalBanglaKey("গণমাধ্যম") to "জাতীয়",
        canonicalBanglaKey("মুক্তিযুদ্ধ") to "জাতীয়",
        canonicalBanglaKey("মুক্তিযোদ্ধ") to "জাতীয়",
        canonicalBanglaKey("ই-পেপার") to "সংবাদ"
    )

    fun buildLabelUrl(label: String): String {
        val encoded = try {
            java.net.URLEncoder.encode(label.trim(), "UTF-8").replace("+", "%20")
        } catch (_: Exception) {
            Uri.encode(label.trim())
        }
        return "$BASE_URL/search/label/$encoded"
    }

    fun displayNameForLabel(label: String): String {
        val trimmed = label.trim()
        return displayLabelOverrides[canonicalBanglaKey(trimmed)] ?: trimmed
    }

    /**
     * Normalizes Bengali composed/decomposed characters (য়/য+়, ড়/ড+়, ঢ়/ঢ+়),
     * extra whitespace, and casing so visually identical labels compare equal.
     */
    fun canonicalBanglaKey(input: String): String {
        val nfc = try {
            Normalizer.normalize(input, Normalizer.Form.NFC)
        } catch (_: Exception) {
            input
        }
        return nfc
            .replace("\u09AF\u09BC", "\u09DF") // য + ় -> য়
            .replace("\u09A1\u09BC", "\u09DC") // ড + ় -> ড়
            .replace("\u09A2\u09BC", "\u09DD") // ঢ + ় -> ঢ়
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }

    /**
     * Stricter space-removed key to detect duplicates like "তথ্য প্রযুক্তি" vs "তথ্যপ্রযুক্তি"
     * or "সারা বাংলা" vs "সারাবাংলা".
     */
    fun compactBanglaKey(input: String): String {
        return canonicalBanglaKey(input).replace(" ", "")
    }

    fun normalizeUrl(url: String): String {
        val noQuery = url.substringBefore("?").substringBefore("#").trimEnd('/')
        val decoded = try {
            Uri.decode(noQuery)
        } catch (_: Exception) {
            noQuery
        }
        return canonicalBanglaKey(decoded)
            .replace("http://", "https://")
            .replace("://banglajanapad.com", "://www.banglajanapad.com")
    }

    fun matchesUrl(u1: String, u2: String): Boolean {
        if (u1.isBlank() || u2.isBlank()) return false
        return normalizeUrl(u1) == normalizeUrl(u2)
    }

    fun fallbackLabelFor(labelName: String): String? {
        return emptyLabelFallbackMap[canonicalBanglaKey(labelName)]
    }
}
