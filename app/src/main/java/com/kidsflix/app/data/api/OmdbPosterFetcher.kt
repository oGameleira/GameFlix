package com.kidsflix.app.data.api

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OmdbMediaDetails(
    val officialTitle: String,
    val posterUri: Uri?,
    val imdbRating: String,
    val description: String
)

object OmdbPosterFetcher {

    private const val API_KEY = "trilogy" // Chave estável para dados e posters do IMDb/OMDb

    // Dicionário mantido vazio para priorizar os títulos e capas na linguagem nativa configurada no aplicativo (ex: TMDB pt-BR)
    private val titleTranslationMap = emptyMap<String, String>()

    suspend fun fetchMediaDetails(rawTitle: String): OmdbMediaDetails? = withContext(Dispatchers.IO) {
        val cleaned = cleanSearchTitle(rawTitle)
        if (cleaned.isBlank()) return@withContext null

        // 1. Tenta buscar primeiro com o título traduzido se existir no dicionário
        val translated = titleTranslationMap[cleaned.lowercase()]
        var result = if (translated != null) executeQuery(translated, rawTitle) else null

        // 2. Se não encontrou pela tradução, tenta buscar direto pelo nome limpo
        if (result == null) {
            result = executeQuery(cleaned, rawTitle)
        }

        // 3. Se ainda não encontrou poster e o título é Barbie..., faz busca s= (search list)
        if ((result == null || result.posterUri == null) && cleaned.lowercase().startsWith("barbie")) {
            val searchResult = executeSearchQuery(cleaned, rawTitle)
            if (searchResult != null && searchResult.posterUri != null) {
                result = searchResult
            }
        }

        result
    }

    private fun executeSearchQuery(searchQuery: String, originalTitle: String): OmdbMediaDetails? {
        try {
            val encodedTitle = URLEncoder.encode(searchQuery, "UTF-8")
            val urlString = "https://www.omdbapi.com/?s=$encodedTitle&apikey=$API_KEY"

            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 4000
            connection.readTimeout = 4000

            if (connection.responseCode == 200) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)

                if (json.optString("Response") == "True") {
                    val searchArr = json.optJSONArray("Search")
                    if (searchArr != null && searchArr.length() > 0) {
                        for (i in 0 until searchArr.length()) {
                            val item = searchArr.getJSONObject(i)
                            val posterStr = item.optString("Poster")
                            if (!posterStr.isNullOrBlank() && posterStr != "N/A") {
                                return OmdbMediaDetails(
                                    officialTitle = originalTitle,
                                    posterUri = Uri.parse(posterStr),
                                    imdbRating = "",
                                    description = ""
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GameFlix_IMDb", "ERRO SEARCH OMDb: ${e.message}")
        }
        return null
    }

    suspend fun fetchEpisodeDetails(seriesName: String, seasonNum: Int, episodeNum: Int): OmdbMediaDetails? = withContext(Dispatchers.IO) {
        val seriesQuery = titleTranslationMap[seriesName.lowercase()] ?: seriesName
        try {
            val encodedSeries = URLEncoder.encode(seriesQuery, "UTF-8")
            val urlString = "https://www.omdbapi.com/?t=$encodedSeries&Season=$seasonNum&Episode=$episodeNum&apikey=$API_KEY"

            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 4000
            connection.readTimeout = 4000

            if (connection.responseCode == 200) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)

                if (json.optString("Response") == "True") {
                    val episodeTitle = json.optString("Title", "")
                    val rawPoster = json.optString("Poster")
                    val posterUri = if (!rawPoster.isNullOrBlank() && rawPoster != "N/A") Uri.parse(rawPoster) else null
                    val rating = json.optString("imdbRating", "")
                    val imdbRating = if (rating != "N/A") rating else ""
                    val plot = json.optString("Plot", "")

                    if (episodeTitle.isNotEmpty()) {
                        val formattedEpisodeName = "S%02d E%02d - %s".format(seasonNum, episodeNum, episodeTitle)
                        return@withContext OmdbMediaDetails(
                            officialTitle = formattedEpisodeName,
                            posterUri = posterUri,
                            imdbRating = imdbRating,
                            description = if (plot != "N/A") plot else ""
                        )
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GameFlix_IMDb", "ERRO AO BUSCAR EPISODIO: ${e.message}")
        }
        null
    }

    private fun executeQuery(searchQuery: String, originalTitle: String): OmdbMediaDetails? {
        try {
            val encodedTitle = URLEncoder.encode(searchQuery, "UTF-8")
            val urlString = "https://www.omdbapi.com/?t=$encodedTitle&plot=short&apikey=$API_KEY"

            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 4000
            connection.readTimeout = 4000

            if (connection.responseCode == 200) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)

                if (json.optString("Response") == "True") {
                    val officialTitle = json.optString("Title", originalTitle)
                    val rawPoster = json.optString("Poster")
                    val posterUri = if (!rawPoster.isNullOrBlank() && rawPoster != "N/A") Uri.parse(rawPoster) else null
                    val rating = json.optString("imdbRating", "")
                    val imdbRating = if (rating != "N/A") rating else ""
                    val plot = json.optString("Plot", "")
                    val description = if (plot != "N/A") plot else ""

                    val result = OmdbMediaDetails(
                        officialTitle = officialTitle,
                        posterUri = posterUri,
                        imdbRating = imdbRating,
                        description = description
                    )
                    android.util.Log.d("GameFlix_IMDb", "ENCONTRADO NO IMDB: '$originalTitle' -> Title: '$officialTitle', Rating: '$imdbRating', Poster: '$posterUri'")
                    return result
                } else {
                    android.util.Log.w("GameFlix_IMDb", "NÃO ENCONTRADO NO IMDB: '$originalTitle' (Query: '$searchQuery') -> ${json.optString("Error")}")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GameFlix_IMDb", "ERRO DE CONEXAO IMDB para '$originalTitle': ${e.message}")
        }
        return null
    }

    suspend fun fetchPosterUrl(title: String): Uri? = withContext(Dispatchers.IO) {
        fetchMediaDetails(title)?.posterUri
    }

    private fun cleanSearchTitle(rawTitle: String): String {
        return rawTitle
            .replace("_", " ")
            .replace(".", " ")
            .replace(Regex("(?i)s\\d+e\\d+|\\d+x\\d+|ep\\d+|episodio|season\\d+|temporada"), "")
            .replace(Regex("(?i)1080p|720p|bluray|webrip|x264|x265|aac|mkv|mp4"), "")
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
            .replace(Regex("(?<=[a-zA-Z])(?=\\d)"), " ")
            .replace(Regex("(?<=\\d)(?=[a-zA-Z])"), " ")
            .replace(Regex("\\b(19\\d{2}|20[0-2]\\d)\\b"), "") // Remove apenas anos de 4 dígitos (ex: 2002, 2016) preservando o número 2/3/4 da sequência
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
