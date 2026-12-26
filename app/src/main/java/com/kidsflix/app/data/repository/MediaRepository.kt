package com.kidsflix.app.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.kidsflix.app.data.api.OmdbPosterFetcher
import com.kidsflix.app.data.local.AppDatabase
import com.kidsflix.app.data.local.GroupBannerEntity
import com.kidsflix.app.data.local.MediaItemEntity
import com.kidsflix.app.data.model.*
import com.kidsflix.app.data.scanner.MediaScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import coil.annotation.ExperimentalCoilApi


class MediaRepository(private val context: Context) {

    private val mediaDao = AppDatabase.getDatabase(context).mediaDao()
    private val scanner = MediaScanner(context)

    suspend fun hasCachedMedia(): Boolean = withContext(Dispatchers.IO) {
        mediaDao.getMediaCount() > 0
    }

    suspend fun getCachedCategories(): List<MediaCategory> = withContext(Dispatchers.IO) {
        val savedBanners = mediaDao.getAllGroupBanners()
        for (banner in savedBanners) {
            if (banner.bannerUriString.isNotEmpty()) {
                MediaScanner.setGroupBanner(banner.groupName, Uri.parse(banner.bannerUriString))
            }
        }
        val entities = mediaDao.getAllMediaItems()
        val mediaItems = entities.map { entityToMediaItem(it) }
        groupMediaItemsIntoCategories(mediaItems)
    }

    @OptIn(ExperimentalCoilApi::class)
    suspend fun clearDatabase() = withContext(Dispatchers.IO) {
        mediaDao.clearAll()
        mediaDao.clearGroupBanners()
        MediaScanner.clearBannerCache()
        
        // Limpa completamente o cache de imagens em disco e memória do Coil
        try {
            val imageLoader = coil.Coil.imageLoader(context)
            imageLoader.diskCache?.clear()
            imageLoader.memoryCache?.clear()
        } catch (e: Exception) {
            // Ignore se Coil não foi inicializado
        }
    }

    suspend fun syncLocalMedia(
        resetDb: Boolean = false,
        onProgress: ((current: Int, total: Int) -> Unit)? = null,
        onPartialUpdate: (suspend (List<MediaCategory>) -> Unit)? = null
    ): List<MediaCategory> = withContext(Dispatchers.IO) {
        if (resetDb) {
            mediaDao.clearAll()
            mediaDao.clearGroupBanners()
            MediaScanner.clearBannerCache()
        } else {
            // Carrega todas as capas de grupo salvas no banco direto para a memória do scanner
            val savedBanners = mediaDao.getAllGroupBanners()
            for (banner in savedBanners) {
                if (banner.bannerUriString.isNotEmpty()) {
                    MediaScanner.setGroupBanner(banner.groupName, Uri.parse(banner.bannerUriString))
                }
            }
        }

        val freshVideos = scanner.scanLocalVideosList()
        android.util.Log.d("GameFlix_DEBUG", "=== INICIANDO SYNC ===")
        android.util.Log.d("GameFlix_DEBUG", "resetDb: $resetDb | freshVideos encontrados: ${freshVideos.size}")

        if (freshVideos.isNotEmpty()) {
            val existingEntities = mediaDao.getAllMediaItems().associateBy { it.id }
            val hasInternet = isInternetAvailable()
            val totalCount = freshVideos.size
            android.util.Log.d("GameFlix_DEBUG", "hasInternet: $hasInternet | totalCount: $totalCount | existingEntities em cache: ${existingEntities.size}")

            // =========================================================================
            // FASE 1: VARREDURA LOCAL INSTANTÂNEA (Adiciona TODOS os vídeos na tela imediatamente)
            // =========================================================================
            val initialEntities = freshVideos.map { video ->
                val existing = if (!resetDb) existingEntities[video.id] else null
                existing ?: mediaItemToEntity(video)
            }
            mediaDao.insertAll(initialEntities)

            // Remove itens antigos que foram apagados do disco
            val validIds = freshVideos.map { it.id }
            mediaDao.deleteOldItems(validIds)

            // Se for o primeiro escaneamento ou reset, notifica a UI com os vídeos locais
            if (resetDb || existingEntities.isEmpty()) {
                onPartialUpdate?.invoke(getCachedCategories())
            }

            // =========================================================================
            // FASE 2: BUSCA DE CAPAS ONLINE PARALELA
            // =========================================================================
            if (hasInternet) {
                // 1. PRIORIDADE MÁXIMA: Baixa e salva primeiro TODAS as capas de Grupos (Séries & Coleções)
                val groupsToSync = mutableMapOf<String, Pair<MediaCategoryType, List<MediaItem>>>()

                val scanner = MediaScanner(context)

                // A) Coleta Coleções de Filmes
                val movies = freshVideos.filter { it.category == MediaCategoryType.MOVIES }
                if (movies.isNotEmpty()) {
                    val collectionMap = mutableMapOf<String, MutableList<MediaItem>>()
                    for (movie in movies) {
                        val collectionName = scanner.detectCollectionName(movie)
                        if (collectionName != null) {
                            collectionMap.getOrPut(collectionName) { mutableListOf() }.add(movie)
                        }
                    }
                    for ((collName, collMovies) in collectionMap) {
                        if (collMovies.size > 1) {
                            groupsToSync[collName] = Pair(MediaCategoryType.MOVIES, collMovies)
                        }
                    }
                }

                // B) Coleta Séries e Desenhos
                val seriesVideos = freshVideos.filter { it.category == MediaCategoryType.SERIES }
                if (seriesVideos.isNotEmpty()) {
                    val seriesByName = seriesVideos.groupBy { scanner.getSeriesNameFromPath(it.path) }
                    for ((seriesName, items) in seriesByName) {
                        groupsToSync[seriesName] = Pair(MediaCategoryType.SERIES, items)
                    }
                }

                // Baixa as capas de todos os grupos em paralelo ANTES dos filmes individuais!
                if (groupsToSync.isNotEmpty()) {
                    coroutineScope {
                        groupsToSync.entries.map { (groupName, pair) ->
                            async(Dispatchers.IO) {
                                val categoryType = pair.first
                                val details = if (categoryType == MediaCategoryType.SERIES) {
                                    com.kidsflix.app.data.api.TmdbPosterFetcher.fetchSeriesDetails(groupName)
                                } else {
                                    com.kidsflix.app.data.api.TmdbPosterFetcher.fetchCollectionDetails(groupName)
                                }

                                if (details != null && details.posterUri != null) {
                                    MediaScanner.setGroupBanner(groupName, details.posterUri)
                                    mediaDao.insertGroupBanner(GroupBannerEntity(groupName, details.posterUri.toString()))
                                }
                            }
                        }.awaitAll()
                    }
                    // Atualiza a UI imediatamente para exibir todas as capas de séries e coleções prontas!
                    onPartialUpdate?.invoke(getCachedCategories())
                }

                // 2. SEGUNDA FASE: Baixa as capas individuais dos filmes e episódios em lote
                val updatedEntities = mutableListOf<MediaItemEntity>()
                val batchSize = 6 // Processa 6 chamadas HTTP em paralelo simultaneamente!

                val chunks = freshVideos.chunked(batchSize)
                var processedCount = 0

                for (chunk in chunks) {
                    val batchResults = coroutineScope {
                        val batchDeferred = chunk.map { video ->
                            async(Dispatchers.IO) {
                                val existing = existingEntities[video.id]
                                val isAlreadySynced = !resetDb && existing != null && existing.isOmdbSynced

                                if (isAlreadySynced) {
                                    existing!!
                                } else {
                                    var detailsPt: com.kidsflix.app.data.api.OmdbMediaDetails? = null
                                    var detailsEn: com.kidsflix.app.data.api.OmdbMediaDetails? = null

                                    if (video.category == MediaCategoryType.SERIES) {
                                        // 1. Tenta extrair s05e01, s5e1, 05x01, s05 e01 do nome do arquivo ou caminho
                                        var episodeMatch = Regex("(?i)s(\\d{1,2})[\\s_.-]*e(\\d{1,3})").find(video.path)
                                        if (episodeMatch == null) {
                                            episodeMatch = Regex("(?i)(\\d{1,2})x(\\d{1,3})").find(video.path)
                                        }

                                        var seasonNum = episodeMatch?.groupValues?.get(1)?.toIntOrNull()
                                        var episodeNum = episodeMatch?.groupValues?.get(2)?.toIntOrNull()

                                        // 2. Se a temporada não veio do código S05E01, tenta extrair da pasta "Season05" / "Season 5" / "Temporada05" / "Sessao 5"
                                        if (seasonNum == null) {
                                            val seasonFolderMatch = Regex("(?i)(?:season|sesson|sessao|sessão|temporada)[\\s_.-]*(\\d{1,2})").find(video.path)
                                            seasonNum = seasonFolderMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
                                        }

                                        // 3. Se o episódio não veio no formato s05e01, busca por ep01 ou número isolado no nome do arquivo
                                        if (episodeNum == null) {
                                            val fileName = java.io.File(video.path).name
                                            val epMatch = Regex("(?i)(?:ep|episodio|episódio)?[\\s_.-]*(\\d{1,3})").find(fileName)
                                            episodeNum = epMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
                                        }

                                        val seriesName = scanner.getSeriesNameFromPath(video.path)

                                        detailsPt = com.kidsflix.app.data.api.TmdbPosterFetcher.fetchEpisodeDetails(seriesName, seasonNum, episodeNum, "pt")
                                        detailsEn = com.kidsflix.app.data.api.TmdbPosterFetcher.fetchEpisodeDetails(seriesName, seasonNum, episodeNum, "en")
                                    } else {
                                        detailsPt = com.kidsflix.app.data.api.TmdbPosterFetcher.fetchMediaDetails(video.title, "pt")
                                        detailsEn = com.kidsflix.app.data.api.TmdbPosterFetcher.fetchMediaDetails(video.title, "en")
                                    }

                                    val mainDetails = detailsPt ?: detailsEn
                                    if (mainDetails != null) {
                                        val titlePt = detailsPt?.officialTitle ?: video.title
                                        val titleEn = detailsEn?.officialTitle ?: video.title
                                        val descPt = detailsPt?.description ?: ""
                                        val descEn = detailsEn?.description ?: ""

                                        val posterStr = mainDetails.posterUri?.toString() ?: video.uri.toString()
                                        val isSynced = mainDetails.posterUri != null

                                        MediaItemEntity(
                                            id = video.id,
                                            title = titlePt,
                                            titlePt = titlePt,
                                            titleEn = titleEn,
                                            uriString = video.uri.toString(),
                                            path = video.path,
                                            duration = video.duration,
                                            size = video.size,
                                            category = video.category,
                                            folderName = video.folderName,
                                            seasonName = video.seasonName,
                                            thumbnailUriString = posterStr,
                                            imdbRating = mainDetails.imdbRating,
                                            description = descPt,
                                            descriptionPt = descPt,
                                            descriptionEn = descEn,
                                            isOmdbSynced = isSynced,
                                            playbackPosition = existing?.playbackPosition ?: 0L,
                                            lastWatchedTimestamp = existing?.lastWatchedTimestamp ?: 0L
                                        )
                                    } else {
                                        existing ?: mediaItemToEntity(video)
                                    }
                                }
                            }
                        }
                        batchDeferred.awaitAll()
                    }

                    updatedEntities.addAll(batchResults)
                    processedCount += batchResults.size
                    onProgress?.invoke(processedCount, totalCount)

                    // Atualiza o banco no fim de cada lote paralelo
                    mediaDao.insertAll(batchResults)
                    if (resetDb || existingEntities.isEmpty()) {
                        onPartialUpdate?.invoke(getCachedCategories())
                    }
                }
            } else {
                android.util.Log.e("GameFlix_DEBUG", "SEM INTERNET DETECTADA! A busca online foi ignorada.")
            }
        }

        val finalCategories = getCachedCategories()
        for (category in finalCategories) {
            for (item in category.displayItems) {
                when (item) {
                    is HomeDisplayItem.Series -> {
                        if (item.series.bannerUri != null) {
                            mediaDao.insertGroupBanner(GroupBannerEntity(item.series.title, item.series.bannerUri.toString()))
                        }
                    }
                    is HomeDisplayItem.MovieCollection -> {
                        if (item.collection.bannerUri != null) {
                            mediaDao.insertGroupBanner(GroupBannerEntity(item.collection.title, item.collection.bannerUri.toString()))
                        }
                    }
                    else -> {}
                }
            }
        }
        onPartialUpdate?.invoke(finalCategories)
        finalCategories
    }

    private fun isInternetAvailable(): Boolean {
        return try {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }

    private fun mediaItemToEntity(item: MediaItem): MediaItemEntity {
        return MediaItemEntity(
            id = item.id,
            title = item.titlePt.ifEmpty { item.title },
            titlePt = item.titlePt,
            titleEn = item.titleEn,
            uriString = item.uri.toString(),
            path = item.path,
            duration = item.duration,
            size = item.size,
            category = item.category,
            folderName = item.folderName,
            seasonName = item.seasonName,
            thumbnailUriString = item.thumbnailUri?.toString() ?: item.uri.toString(),
            imdbRating = item.imdbRating,
            description = item.descriptionPt.ifEmpty { item.description },
            descriptionPt = item.descriptionPt,
            descriptionEn = item.descriptionEn,
            isOmdbSynced = item.isOmdbSynced
        )
    }

    private fun entityToMediaItem(entity: MediaItemEntity): MediaItem {
        val isEnglish = com.kidsflix.app.utils.LanguageManager.currentLanguage.value == com.kidsflix.app.utils.AppLanguage.ENGLISH
        val displayTitle = if (isEnglish && entity.titleEn.isNotEmpty()) entity.titleEn else entity.titlePt.ifEmpty { entity.title }
        val displayDesc = if (isEnglish && entity.descriptionEn.isNotEmpty()) entity.descriptionEn else entity.descriptionPt.ifEmpty { entity.description }

        return MediaItem(
            id = entity.id,
            title = displayTitle,
            titlePt = entity.titlePt,
            titleEn = entity.titleEn,
            uri = Uri.parse(entity.uriString),
            path = entity.path,
            duration = entity.duration,
            size = entity.size,
            category = entity.category,
            folderName = entity.folderName,
            seasonName = entity.seasonName,
            thumbnailUri = if (entity.thumbnailUriString.isNotEmpty()) Uri.parse(entity.thumbnailUriString) else Uri.parse(entity.uriString),
            imdbRating = entity.imdbRating,
            description = displayDesc,
            descriptionPt = entity.descriptionPt,
            descriptionEn = entity.descriptionEn,
            isOmdbSynced = entity.isOmdbSynced
        )
    }

    private suspend fun groupMediaItemsIntoCategories(videoList: List<MediaItem>): List<MediaCategory> = withContext(Dispatchers.IO) {
        scanner.groupMediaItemsIntoCategories(videoList)
    }
}
