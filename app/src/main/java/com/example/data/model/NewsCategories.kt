package com.example.data.model

import android.net.Uri

object NewsCategories {
    const val BASE_URL = "https://www.banglajanapad.com"

    val list = listOf(
        NewsCategory("home", "হোম", BASE_URL),
        NewsCategory("national", "জাতীয়", "$BASE_URL/search/label/%E0%A6%9C%E0%A6%BE%E0%A6%A4%E0%A7%80%E0%A6%AF%E0%A6%BC"),
        NewsCategory("country", "সারাদেশ", "$BASE_URL/search/label/%E0%A6%B8%E0%A6%BE%E0%A6%B0%E0%A6%BE%E0%A6%A6%E0%A7%87%E0%A6%B6"),
        NewsCategory("politics", "রাজনীতি", "$BASE_URL/search/label/%E0%A6%B0%E0%A6%BE%E0%A6%9C%E0%A6%A8%E0%A7%80%E0%A6%A4%E0%A6%BF"),
        NewsCategory("international", "আন্তর্জাতিক", "$BASE_URL/search/label/%E0%A6%86%E0%A6%A8%E0%A7%8D%E0%A6%A4%E0%A6%B0%E0%A7%8D%E0%A6%9C%E0%A6%BE%E0%A6%A4%E0%A6%BF%E0%A6%95"),
        NewsCategory("economy", "অর্থনীতি", "$BASE_URL/search/label/%E0%A6%85%E0%A6%B0%E0%A7%8D%E0%A6%A5%E0%A6%A8%E0%A7%80%E0%A6%A4%E0%A6%BF"),
        NewsCategory("sports", "খেলাধুলা", "$BASE_URL/search/label/%E0%A6%96%E0%A7%87%E0%A6%B2%E0%A6%BE%E0%A6%A7%E0%A7%81%E0%A6%B2%E0%A6%BE"),
        NewsCategory("entertainment", "বিনোদন", "$BASE_URL/search/label/%E0%A6%AC%E0%A6%BF%E0%A6%A8%E0%A7%8B%E0%A6%A6%E0%A6%A8"),
        NewsCategory("tech", "তথ্য প্রযুক্তি", "$BASE_URL/search/label/%E0%A6%A4%E0%A6%A5%E0%A7%8D%E0%A6%AF%20%E0%A6%AA%E0%A7%8D%E0%A6%B0%E0%A6%AF%E0%A7%81%E0%A6%95%E0%A7%8D%E0%A6%A4%E0%A6%BF"),
        NewsCategory("crime", "অপরাধ", "$BASE_URL/search/label/%E0%A6%85%E0%A6%AA%E0%A6%B0%E0%A6%BE%E0%A6%A7"),
        NewsCategory("local", "স্থানীয় সংবাদ", "$BASE_URL/search/label/%E0%A6%B8%E0%A7%8D%E0%A6%A5%E0%A6%BE%E0%A6%A8%E0%A7%80%E0%A7%9F%20%E0%A6%B8%E0%A6%82%E0%A6%AC%E0%A6%BE%E0%A6%A6"),
        NewsCategory("mymensingh", "ময়মনসিংহ", "$BASE_URL/search/label/%E0%A6%AE%E0%A7%9F%E0%A6%AE%E0%A6%A8%E0%A6%B8%E0%A6%BF%E0%A6%82%E0%A6%B9"),
        NewsCategory("chattogram", "চট্টগ্রাম", "$BASE_URL/search/label/%E0%A6%9A%E0%A6%9F%E0%A7%8D%E0%A6%9F%E0%A6%97%E0%A7%8D%E0%A6%B0%E0%A6%BE%E0%A6%AE"),
        NewsCategory("health", "স্বাস্থ্য", "$BASE_URL/search/label/%E0%A6%B8%E0%A7%8D%E0%A6%AC%E0%A6%BE%E0%A6%B8%E0%A7%8D%E0%A6%A5%E0%A7%8D%E0%A6%AF"),
        NewsCategory("education", "শিক্ষা", "$BASE_URL/search/label/%E0%A6%B6%E0%A6%BF%E0%A6%95%E0%A7%8D%E0%A6%B7%E0%A6%BE"),
        NewsCategory("islam", "ইসলাম", "$BASE_URL/search/label/%E0%A6%87%E0%A6%B8%E0%A6%B2%E0%A6%BE%E0%A6%AE"),
        NewsCategory("religion", "ধর্ম", "$BASE_URL/search/label/%E0%A6%A7%E0%A6%B0%E0%A7%8D%E0%A6%AE"),
        NewsCategory("agriculture", "কৃষি", "$BASE_URL/search/label/%E0%A6%95%E0%A7%83%E0%A6%B7%E0%A6%BF"),
        NewsCategory("public_suffering", "জনদুর্ভোগ", "$BASE_URL/search/label/%E0%A6%9C%E0%A6%A8%E0%A6%A6%E0%A7%81%E0%A6%B0%E0%A7%8D%E0%A6%AD%E0%A7%8B%E0%A6%97"),
        NewsCategory("lifestyle", "লাইফস্টাইল", "$BASE_URL/search/label/%E0%A6%B2%E0%A6%BE%E0%A6%87%E0%A6%AB%E0%A6%B8%E0%A7%8D%E0%A6%9F%E0%A6%BE%E0%A6%87%E0%A6%B2%20%2F%20%E0%A6%96%E0%A6%BE%E0%A6%A6%E0%A7%8D%E0%A6%AF%20%E0%A6%93%20%E0%A6%90%E0%A6%A4%E0%A6%BF%E0%A6%B9%E0%A7%8D%E0%A6%AF"),
        NewsCategory("weather", "আবহাওয়া", "$BASE_URL/search/label/%E0%A6%86%E0%A6%AC%E0%A6%B9%E0%A6%BE%E0%A6%93%E0%A7%9F%E0%A6%BE"),
        NewsCategory("election", "নির্বাচন", "$BASE_URL/search/label/%E0%A6%A8%E0%A6%BF%E0%A6%B0%E0%A7%8D%E0%A6%AC%E0%A6%BE%E0%A6%9A%E0%A6%A8"),
        NewsCategory("world", "সারাবিশ্ব", "$BASE_URL/search/label/%E0%A6%B8%E0%A6%BE%E0%A6%B0%E0%A6%BE%E0%A6%AC%E0%A6%BF%E0%A6%B6%E0%A7%8D%E0%A6%AC"),
        NewsCategory("multimedia", "মাল্টিমিডিয়া", "$BASE_URL/search/label/%E0%A6%AE%E0%A6%BE%E0%A6%B2%E0%A7%8D%E0%A6%9F%E0%A6%BF%E0%A6%AE%E0%A6%BF%E0%A6%A1%E0%A6%BF%E0%A6%AF%E0%A6%BC%E0%A6%BE"),
        NewsCategory("development", "উন্নয়ন", "$BASE_URL/search/label/%E0%A6%89%E0%A6%A8%E0%A7%8D%E0%A6%A8%E0%A7%9F%E0%A6%A8")
    )

    // Fallback map when a site-menu link hits a Blogger label that currently has 0 posts
    val emptyLabelFallbackMap: Map<String, String> = mapOf(
        "খেলা" to "খেলাধুলা",
        "ময়মনসিংহ" to "ময়মনসিংহ",
        "বাণিজ্য" to "অর্থনীতি",
        "ধর্ম ও জীবন" to "ইসলাম",
        "দেশ" to "সারাদেশ",
        "স্বদেশ" to "সারাদেশ",
        "সারা বাংলা" to "সারাদেশ",
        "জীবনশৈলী" to "লাইফস্টাইল / খাদ্য ও ঐতিহ্য",
        "জীবন-যমন" to "লাইফস্টাইল / খাদ্য ও ঐতিহ্য",
        "প্রযুক্তি" to "তথ্য প্রযুক্তি",
        "বিজ্ঞান-প্রযুক্তি" to "তথ্য প্রযুক্তি",
        "আইন আদালত" to "অপরাধ",
        "আদালত" to "অপরাধ",
        "ভিডিও" to "মাল্টিমিডিয়া",
        "সাহিত্য" to "বিনোদন",
        "শিল্প-সাহিত্য" to "বিনোদন",
        "মুক্তমত" to "রাজনীতি",
        "চাকরি" to "শিক্ষা",
        "ক্যাম্পাস" to "শিক্ষা",
        "ঢাকা" to "জাতীয়",
        "সম্পাদকের বাছাই" to "জাতীয়",
        "ইসলামী জীবন" to "ইসলাম",
        "কোপা" to "খেলাধুলা"
    )

    fun normalizeUrl(url: String): String {
        val noQuery = url.substringBefore("?").substringBefore("#").trimEnd('/')
        return try {
            Uri.decode(noQuery).lowercase()
        } catch (_: Exception) {
            noQuery.lowercase()
        }
    }

    fun matchesUrl(categoryUrl: String, currentUrl: String): Boolean {
        return normalizeUrl(categoryUrl) == normalizeUrl(currentUrl)
    }
}
