package com.kidsflix.app.data.api

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object TmdbPosterFetcher {

    // API Key pública v3 do TMDB para busca de filmes e séries em Português (pt-BR)
    private const val API_KEY = "4e44d9029b1270a757cddc766a1bcb63"
    private const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p/w500"

    suspend fun fetchMediaDetails(rawTitle: String, languageCode: String = "en"): OmdbMediaDetails? = withContext(Dispatchers.IO) {
        val cleaned = cleanTitle(rawTitle)
        // Não faz buscas genéricas se o título limpo for vazio, apenas números curtos (ex: "00", "01") ou menos de 3 letras
        if (cleaned.isBlank() || cleaned.length < 3 || cleaned.matches(Regex("^\\d{1,3}$"))) return@withContext null

        val lang = if (languageCode == "pt") "pt-BR" else "en-US"

        // Lista de tentativas flexíveis (do mais específico ao mais abrangente)
        val searchVariants = mutableListOf<String>()
        searchVariants.add(cleaned) // 1. Título Limpo Padrão

        // 2. Variação com remoção de caracteres especiais ou símbolos (ex: hífen sem espaço "Quebra-Nozes")
        val noSymbols = cleaned.replace("-", " ").replace(":", " ").replace(Regex("\\s+"), " ")
        if (!searchVariants.contains(noSymbols)) searchVariants.add(noSymbols)

        // 3. Variação com correção de erros comuns (ex: "mas" -> "as", "marde" -> "mar de", "erado" -> "era do")
        val fixedTypos = noSymbols
            .replace(Regex("(?i)\\bmas\\b"), "as")
            .replace(Regex("(?i)\\bmarde\\b"), "mar de")
            .replace(Regex("(?i)\\berado\\b"), "era do")
        if (!searchVariants.contains(fixedTypos)) searchVariants.add(fixedTypos)

        // 4. Variação com remoção de artigos/conectores que podem atrapalhar a busca (em, a, o, de, do, da, e)
        val noArticles = fixedTypos.replace(Regex("(?i)\\b(em|a|o|de|do|da|e)\\b"), " ").replace(Regex("\\s+"), " ").trim()
        if (noArticles.length >= 4 && !searchVariants.contains(noArticles)) searchVariants.add(noArticles)

        // 5. Variação genérica (apenas para títulos com mais de 3 palavras contendo indício de filme/número no final)
        val filteredWords = fixedTypos.split(" ").filter { word ->
            !word.matches(Regex("^\\d{1,3}$")) && !word.matches(Regex("(?i)^(especial|halloween|youtube|portugues|português)$"))
        }
        val hasSequenceOrNumber = cleaned.contains(Regex("\\d")) || cleaned.contains(Regex("(?i)sereia|dragao|dragão|gelo|part|pt|vol"))
        if (hasSequenceOrNumber && filteredWords.size >= 3) {
            val shortQuery = filteredWords.take(3).joinToString(" ")
            if (shortQuery.length >= 6 && !searchVariants.contains(shortQuery)) searchVariants.add(shortQuery)
        }

        try {
            for (query in searchVariants) {
                val encodedTitle = URLEncoder.encode(query, "UTF-8")
                
                // 1. Tenta como Filme no TMDB primeiro (para filmes individuais e coleções de filmes)
                var urlString = "https://api.themoviedb.org/3/search/movie?api_key=$API_KEY&query=$encodedTitle&language=$lang&include_adult=false"
                var details = executeTmdbQuery(urlString, rawTitle)

                // 2. Tenta como Multi Search (Filmes + Séries)
                if (details == null) {
                    urlString = "https://api.themoviedb.org/3/search/multi?api_key=$API_KEY&query=$encodedTitle&language=$lang&include_adult=false"
                    details = executeTmdbQuery(urlString, rawTitle)
                }

                // 3. Tenta como TV Show se nada anterior retornar
                if (details == null) {
                    urlString = "https://api.themoviedb.org/3/search/tv?api_key=$API_KEY&query=$encodedTitle&language=$lang&include_adult=false"
                    details = executeTmdbQuery(urlString, rawTitle)
                }

                if (details != null) {
                    return@withContext details
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GameFlix_TMDB", "ERRO AO CONSULTAR TMDB para '$rawTitle': ${e.message}")
        }
        return@withContext null
    }

    suspend fun fetchCollectionDetails(collectionName: String, languageCode: String = "en"): OmdbMediaDetails? = withContext(Dispatchers.IO) {
        val cleaned = cleanTitle(collectionName)
        if (cleaned.isBlank() || cleaned.length < 3) return@withContext null

        val lang = if (languageCode == "pt") "pt-BR" else "en-US"
        try {
            val encodedTitle = URLEncoder.encode(cleaned, "UTF-8")
            // 1. Busca primeiro pelo endpoint de Coleção (Collection Search API do TMDB)
            val urlString = "https://api.themoviedb.org/3/search/collection?api_key=$API_KEY&query=$encodedTitle&language=$lang"
            val details = executeTmdbQuery(urlString, collectionName)
            if (details != null && details.posterUri != null) {
                return@withContext details
            }
            // 2. Fallback para Movie Search se a coleção não tiver poster de coleção cadastrado
            return@withContext fetchMediaDetails(collectionName, languageCode)
        } catch (e: Exception) {
            return@withContext null
        }
    }

    suspend fun fetchSeriesDetails(seriesName: String, languageCode: String = "en"): OmdbMediaDetails? = withContext(Dispatchers.IO) {
        val cleaned = cleanTitle(seriesName)
        if (cleaned.isBlank() || cleaned.length < 3) return@withContext null

        val lang = if (languageCode == "pt") "pt-BR" else "en-US"
        try {
            val encodedTitle = URLEncoder.encode(cleaned, "UTF-8")
            val urlString = "https://api.themoviedb.org/3/search/tv?api_key=$API_KEY&query=$encodedTitle&language=$lang&include_adult=false"
            return@withContext executeTmdbQuery(urlString, seriesName)
        } catch (e: Exception) {
            return@withContext null
        }
    }

    private fun executeTmdbQuery(urlString: String, rawTitle: String): OmdbMediaDetails? {
        try {
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 4000
            connection.readTimeout = 4000

            if (connection.responseCode == 200) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                val results = json.optJSONArray("results")

                if (results != null && results.length() > 0) {
                    for (i in 0 until results.length()) {
                        val item = results.getJSONObject(i)
                        val officialTitle = item.optString("title", item.optString("name", rawTitle))
                        val posterPath = item.optString("poster_path")
                        val rating = item.optDouble("vote_average", 0.0)
                        val overview = item.optString("overview", "")

                        val posterUri = if (!posterPath.isNullOrBlank() && posterPath != "null") {
                            Uri.parse("$IMAGE_BASE_URL$posterPath")
                        } else null

                        val imdbRating = if (rating > 0.0) String.format("%.1f", rating) else ""

                        if (posterUri != null) {
                            android.util.Log.d("GameFlix_TMDB", "ENCONTRADO NO TMDB pt-BR: '$rawTitle' -> '$officialTitle', Rating: $imdbRating, Poster: $posterUri")
                            return OmdbMediaDetails(
                                officialTitle = officialTitle,
                                posterUri = posterUri,
                                imdbRating = imdbRating,
                                description = overview
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GameFlix_TMDB", "ERRO EXECUTE TMDB: ${e.message}")
        }
        return null
    }

    suspend fun fetchEpisodeDetails(seriesName: String, seasonNum: Int, episodeNum: Int, languageCode: String = "en"): OmdbMediaDetails? = withContext(Dispatchers.IO) {
        val cleanedSeries = cleanTitle(seriesName)
        if (cleanedSeries.isBlank() || cleanedSeries.length < 3) return@withContext null

        val lang = if (languageCode == "pt") "pt-BR" else "en-US"

        try {
            // 1. Busca pelo ID da série no TMDB na linguagem selecionada
            val encodedSeries = URLEncoder.encode(cleanedSeries, "UTF-8")
            val searchUrl = "https://api.themoviedb.org/3/search/tv?api_key=$API_KEY&query=$encodedSeries&language=$lang"
            
            val conn = URL(searchUrl).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 4000
            conn.readTimeout = 4000

            if (conn.responseCode == 200) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val results = JSONObject(responseText).optJSONArray("results")

                if (results != null && results.length() > 0) {
                    val firstResult = results.getJSONObject(0)
                    val tvId = firstResult.optInt("id", -1)
                    val seriesPosterPath = firstResult.optString("poster_path", "")

                    if (tvId != -1) {
                        val epUrl = "https://api.themoviedb.org/3/tv/$tvId/season/$seasonNum/episode/$episodeNum?api_key=$API_KEY&language=$lang"
                        var epConn = URL(epUrl).openConnection() as HttpURLConnection
                        epConn.requestMethod = "GET"
                        epConn.connectTimeout = 4000
                        epConn.readTimeout = 4000

                        var epText = if (epConn.responseCode == 200) epConn.inputStream.bufferedReader().use { it.readText() } else null

                        // Se a temporada não existe no TMDB (ex: Temporada 5 não existe para A Casa do Mickey), tenta buscar na Season 0 (Especiais)
                        if (epText == null) {
                            val epUrl0 = "https://api.themoviedb.org/3/tv/$tvId/season/0/episode/$episodeNum?api_key=$API_KEY&language=$lang"
                            val epConn0 = URL(epUrl0).openConnection() as HttpURLConnection
                            epConn0.requestMethod = "GET"
                            epConn0.connectTimeout = 4000
                            epConn0.readTimeout = 4000
                            if (epConn0.responseCode == 200) {
                                epText = epConn0.inputStream.bufferedReader().use { it.readText() }
                            }
                        }

                        val posterUri = if (!seriesPosterPath.isNullOrBlank() && seriesPosterPath != "null") {
                            Uri.parse("$IMAGE_BASE_URL$seriesPosterPath")
                        } else null

                        if (epText != null) {
                            val epJson = JSONObject(epText)
                            val epName = epJson.optString("name", "")
                            val stillPath = epJson.optString("still_path", "")
                            val rating = epJson.optDouble("vote_average", 0.0)
                            val overview = epJson.optString("overview", "")

                            val finalPosterPath = if (!stillPath.isNullOrBlank() && stillPath != "null") stillPath else seriesPosterPath
                            val epPosterUri = if (!finalPosterPath.isNullOrBlank() && finalPosterPath != "null") Uri.parse("$IMAGE_BASE_URL$finalPosterPath") else posterUri

                            val formattedEpisodeTitle = if (epName.isNotEmpty() && !epName.lowercase().startsWith("episódio")) "S%02d E%02d - %s".format(seasonNum, episodeNum, epName) else "S%02d E%02d".format(seasonNum, episodeNum)
                            val imdbRating = if (rating > 0.0) String.format("%.1f", rating) else ""

                            return@withContext OmdbMediaDetails(
                                officialTitle = formattedEpisodeTitle,
                                posterUri = epPosterUri,
                                imdbRating = imdbRating,
                                description = overview
                            )
                        } else {
                            // Mesmo se o episódio individual não existir no TMDB, RETORNA A CAPA OFICIAL HD DA SÉRIE!
                            return@withContext OmdbMediaDetails(
                                officialTitle = "S%02d E%02d".format(seasonNum, episodeNum),
                                posterUri = posterUri,
                                imdbRating = "",
                                description = ""
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GameFlix_TMDB", "ERRO AO BUSCAR EPISODIO NO TMDB: ${e.message}")
        }
        return@withContext null
    }

    private fun cleanTitle(rawTitle: String): String {
        return rawTitle
            .replace("_", " ")
            .replace(".", " ")
            .replace(Regex("^\\d{1,3}[\\s-]*"), "") // Remove prefixos como 03-, 10-, 14-
            .replace(Regex("(?i)\\b(especial|halloween|youtube|em portugues|em português|2 horas)\\b"), "")
            .replace(Regex("(?i)s\\d+e\\d+|\\d+x\\d+|ep\\d+|episodio|season\\d+|temporada"), "")
            .replace(Regex("(?i)1080p|720p|bluray|webrip|x264|x265|aac|mkv|mp4"), "")
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ") // aCasa -> a Casa
            .replace(Regex("(?<=[A-Z])(?=[A-Z][a-z])"), " ") // ACasa -> A Casa
            .replace("Casado", "Casa do")
            .replace("Guardado", "Guarda do")
            .replace(Regex("(?<=[a-zA-Z])(?=\\d)"), " ")
            .replace(Regex("(?<=\\d)(?=[a-zA-Z])"), " ")
            .replace(Regex("\\b(19\\d{2}|20[0-2]\\d)\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
