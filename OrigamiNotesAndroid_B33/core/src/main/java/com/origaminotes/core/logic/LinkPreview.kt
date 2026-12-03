package com.origaminotes.core.logic

/** What a web page says about itself for a link card: its title and its preview picture. */
data class LinkPreview(val title: String, val imageUrl: String?)

object LinkPreviews {

    /**
     * Reads [html] of the page at [pageUrl]: Open Graph first (`og:title`, `og:image`), then the
     * Twitter card, then `<title>`. A relative picture address is resolved against [pageUrl].
     */
    fun parse(html: String, pageUrl: String): LinkPreview {
        val title = meta(html, "og:title") ?: meta(html, "twitter:title")
            ?: Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1)
        val image = meta(html, "og:image") ?: meta(html, "og:image:url") ?: meta(html, "twitter:image")
        return LinkPreview(
            title = title?.let(::clean).orEmpty(),
            imageUrl = image?.let { resolve(clean(it), pageUrl) }
        )
    }

    /** The host, without `www.`: what a card shows until (or instead of) the page's title. */
    fun hostOf(url: String): String =
        url.substringAfter("://").substringBefore('/').substringBefore('?').removePrefix("www.")

    /** `<meta property|name="key" content="…">`, attributes in either order. */
    private fun meta(html: String, key: String): String? {
        val k = Regex.escape(key)
        val patterns = listOf(
            """<meta[^>]+(?:property|name)\s*=\s*["']$k["'][^>]*content\s*=\s*["']([^"']*)["']""",
            """<meta[^>]+content\s*=\s*["']([^"']*)["'][^>]*(?:property|name)\s*=\s*["']$k["']"""
        )
        return patterns.firstNotNullOfOrNull { Regex(it, RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1) }
            ?.takeIf { it.isNotBlank() }
    }

    private fun clean(text: String): String = text
        .replace(Regex("\\s+"), " ")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
        .replace("&lt;", "<").replace("&gt;", ">")
        .trim()

    /** Absolute as it is; `//host/x` takes the page's scheme; `/x` its origin; `x` its folder. */
    fun resolve(address: String, pageUrl: String): String {
        if (address.startsWith("http://") || address.startsWith("https://")) return address
        val scheme = pageUrl.substringBefore("://", "https")
        if (address.startsWith("//")) return "$scheme:$address"
        val path = pageUrl.substringAfter("://").substringBefore('?').substringBefore('#')
        val host = path.substringBefore('/')
        if (address.startsWith("/")) return "$scheme://$host$address"
        val folder = if ('/' in path) path.substringBeforeLast('/') else path
        return "$scheme://$folder/$address"
    }
}
