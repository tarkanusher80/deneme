package com.keyiflerolsun

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import org.jsoup.nodes.Element

class DiziPal1577 : MainAPI() {
    override var mainUrl = "https://dizipal1577.com"
    override var name = "DiziPal1577"
    override var lang = "tr"
    override val hasMainPage = true
    override val hasQuickSearch = true
    override val supportedTypes = setOf(TvType.TvSeries, TvType.Movie)

    override val mainPage = mainPageOf(
        "$mainUrl/diziler" to "Diziler",
        "$mainUrl/filmler" to "Filmler"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val document = app.get(request.data).document
        val items = document.select("article, li, .film, .series, .movie, .episode-item")
            .mapNotNull { it.toSearchResponse() }
            .distinctBy { it.url }
        return newHomePageResponse(request.name, items, hasNext = false)
    }

    private fun Element.toSearchResponse(): SearchResponse? {
        val link = selectFirst("a[href]") ?: return null
        val href = fixUrl(link.attr("href"))
        if (!href.contains("/series/") && !href.contains("/movies/") && !href.contains("/dizi/") && !href.contains("/film/")) return null

        val title = selectFirst(".title, .name, h2, h3, h4")?.text()?.trim()
            ?: link.text().trim().ifBlank { return null }
        if (title.length < 2) return null

        val poster = selectFirst("img")?.let { img ->
            img.attr("src").ifBlank { img.attr("data-src") }.takeIf { it.isNotBlank() }
        }?.let { fixUrl(it) }

        return if (href.contains("/series/") || href.contains("/dizi/")) {
            newTvSeriesSearchResponse(title, href, TvType.TvSeries) { posterUrl = poster }
        } else {
            newMovieSearchResponse(title, href, TvType.Movie) { posterUrl = poster }
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return runCatching {
            val response = app.post(
                "$mainUrl/api/search-autocomplete",
                headers = mapOf(
                    "Accept" to "application/json, text/javascript, */*; q=0.01",
                    "X-Requested-With" to "XMLHttpRequest"
                ),
                referer = "$mainUrl/",
                data = mapOf("query" to query)
            )
            val data = jacksonObjectMapper().readValue<Map<String, SearchItem>>(response.text)
            data.values.map { it.toSearchResponse() }
        }.getOrElse {
            emptyList()
        }
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> = search(query)

    private fun SearchItem.toSearchResponse(): SearchResponse {
        val href = fixUrl(url)
        return if (type.equals("series", true)) {
            newTvSeriesSearchResponse(title, href, TvType.TvSeries) { posterUrl = poster.takeIf { it.isNotBlank() } }
        } else {
            newMovieSearchResponse(title, href, TvType.Movie) { posterUrl = poster.takeIf { it.isNotBlank() } }
        }
    }

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url).document
        val poster = document.selectFirst("meta[property='og:image']")?.attr("content")?.let(::fixUrl)
        val rawTitle = document.selectFirst("meta[property='og:title']")?.attr("content")
            ?: document.selectFirst("h1")?.text()
            ?: return null
        val title = rawTitle.substringBefore(" izle").trim()
        val plot = document.selectFirst("meta[property='og:description']")?.attr("content")
            ?: document.selectFirst(".summary p, .description, .plot")?.text()?.trim()

        val episodes = document.select("a[href*='/bolum/']")
            .mapNotNull { element ->
                val href = fixUrl(element.attr("href"))
                val text = element.text().trim()
                val match = Regex("(?i)(\\d+)\\.\\s*Sezon\\s+(\\d+)\\.\\s*Bölüm").find(text)
                    ?: Regex("(?i)-(\\d+)x(\\d+)-").find(href)
                val season = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                val episode = match?.groupValues?.getOrNull(2)?.toIntOrNull()
                newEpisode(href) {
                    name = text.ifBlank { "Bölüm ${episode ?: ""}" }
                    this.season = season
                    this.episode = episode
                }
            }
            .distinctBy { "${it.season}-${it.episode}-${it.data}" }

        val isSeries = url.contains("/series/") || url.contains("/dizi/") || episodes.isNotEmpty()
        return if (isSeries) {
            newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
                posterUrl = poster
                this.plot = plot
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                posterUrl = poster
                this.plot = plot
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = app.get(data).document
        var found = false

        document.select("video[src], source[src]").forEach { element ->
            val source = element.attr("src").trim()
            if (source.isBlank()) return@forEach
            val url = fixUrl(source)
            val type = when {
                url.contains(".m3u8", ignoreCase = true) -> ExtractorLinkType.M3U8
                url.contains(".mp4", ignoreCase = true) -> ExtractorLinkType.VIDEO
                else -> return@forEach
            }
            callback(
                newExtractorLink(
                    source = name,
                    name = name,
                    url = url,
                    type = type
                ) {
                    referer = data
                    quality = Qualities.Unknown.value
                }
            )
            found = true
        }

        return found
    }
}
