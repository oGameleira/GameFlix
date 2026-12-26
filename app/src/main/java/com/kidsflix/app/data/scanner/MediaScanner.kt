package com.kidsflix.app.data.scanner

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.kidsflix.app.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.net.Uri
import android.os.Environment
import java.io.File

class MediaScanner(private val context: Context) {

    // Lista de Franquias Famosas para agrupamento automático com suporte a Idioma
    private fun getFranchiseName(key: String, isEnglish: Boolean): String {
        return when (key) {
            "barbie" -> "Barbie"
            "como treinar", "comotreinar", "dragon" -> if (isEnglish) "How to Train Your Dragon" else "Como Treinar o Seu Dragão"
            "era do gelo", "eradogelo", "ice age" -> if (isEnglish) "Ice Age" else "A Era do Gelo"
            "vale encantado", "valeencantado", "land before time" -> if (isEnglish) "The Land Before Time" else "Em Busca do Vale Encantado"
            "moana" -> "Moana"
            "bambi" -> "Bambi"
            "toy story" -> "Toy Story"
            "meu malvado", "minions" -> if (isEnglish) "Despicable Me" else "Meu Malvado Favorito"
            "shrek" -> "Shrek"
            "frozen" -> "Frozen"
            "carros" -> if (isEnglish) "Cars" else "Carros"
            "loki", "avengers" -> if (isEnglish) "Avengers" else "Vingadores"
            "homem aranha", "spider" -> if (isEnglish) "Spider-Man" else "Homem-Aranha"
            "pequena sereia", "sereia", "little mermaid" -> if (isEnglish) "The Little Mermaid" else "A Pequena Sereia"
            "bela e a fera", "bela e fera", "beauty and the beast" -> if (isEnglish) "Beauty and the Beast" else "A Bela e a Fera"
            "dama e o vagabundo", "dama e vagabundo", "lady and the tramp" -> if (isEnglish) "Lady and the Tramp" else "A Dama e o Vagabundo"
            "rei leao", "rei leão", "lion king" -> if (isEnglish) "The Lion King" else "O Rei Leão"
            "aladdin", "aladin" -> "Aladdin"
            "pocahontas" -> "Pocahontas"
            "mulan" -> "Mulan"
            "tarzan" -> "Tarzan"
            "irmao urso", "irmão urso", "brother bear" -> if (isEnglish) "Brother Bear" else "Irmão Urso"
            "detona ralph", "wreck it ralph" -> if (isEnglish) "Wreck-It Ralph" else "Detona Ralph"
            "kung fu panda" -> "Kung Fu Panda"
            "madagascar" -> "Madagascar"
            "procurando nemo", "procurando dory", "finding nemo", "finding dory" -> if (isEnglish) "Finding Nemo" else "Procurando Nemo"
            "os incriveis", "os incríveis", "incredibles" -> if (isEnglish) "The Incredibles" else "Os Incríveis"
            "monstros sa", "monstros s.a", "monsters inc" -> if (isEnglish) "Monsters, Inc." else "Monstros S.A."
            "hotel transilvania", "hotel transilvânia", "hotel transylvania" -> if (isEnglish) "Hotel Transylvania" else "Hotel Transilvânia"
            "sing" -> "Sing"
            "trolls" -> "Trolls"
            "tinker bell", "sininho" -> if (isEnglish) "Tinker Bell" else "Tinker Bell"
            "petes dragon", "meu amigo o dragao" -> if (isEnglish) "Pete's Dragon" else "Meu Amigo, o Dragão"
            else -> key.replaceFirstChar { it.uppercase() }
        }
    }

    suspend fun scanLocalVideosList(): List<MediaItem> = withContext(Dispatchers.IO) {
        val videoList = mutableListOf<MediaItem>()

        val collection = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE
        )

        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)

            while (cursor.moveToNext()) {
                val mediaStoreId = cursor.getLong(idColumn)
                val title = cursor.getString(titleColumn) ?: "Vídeo"
                val path = cursor.getString(dataColumn) ?: ""
                val duration = cursor.getLong(durationColumn)
                val size = cursor.getLong(sizeColumn)

                // Gera ID determinístico baseado no caminho único do arquivo para garantir preservação no Room DB
                val stableId = if (path.isNotEmpty()) Math.abs(path.hashCode().toLong()) else mediaStoreId

                val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, mediaStoreId)
                
                val folderName = try {
                    File(path).parentFile?.name ?: "Vídeos"
                } catch (e: Exception) {
                    "Vídeos"
                }

                val category = categorizePath(path)
                val seasonName = extractSeasonName(path)

                // Se for um arquivo de série e o nome for simples como "S01E01", "s01e03", inclui o nome da série antes
                var displayTitle = cleanTitle(title)
                if (category == MediaCategoryType.SERIES) {
                    val seriesName = getSeriesNameFromPath(path)
                    val isGenericEpisodeCode = displayTitle.matches(Regex("(?i)^s\\d+e\\d+$")) || displayTitle.matches(Regex("(?i)^ep\\d+$")) || displayTitle.matches(Regex("(?i)^\\d+x\\d+$"))
                    if (isGenericEpisodeCode && seriesName.isNotEmpty()) {
                        displayTitle = "$seriesName - $displayTitle"
                    }
                }

                videoList.add(
                    MediaItem(
                        id = stableId,
                        title = displayTitle,
                        uri = contentUri,
                        path = path,
                        duration = duration,
                        size = size,
                        category = category,
                        folderName = folderName,
                        seasonName = seasonName,
                        thumbnailUri = contentUri
                    )
                )
            }
        }

        // =========================================================================
        // VARREDURA DIRETA DO SISTEMA DE ARQUIVOS (Garante detecção instantânea de novos vídeos!)
        // =========================================================================
        try {
            val scannedPaths = videoList.map { 
                try { File(it.path).canonicalPath } catch (e: Exception) { it.path }
            }.toSet()

            val roots = mutableListOf<File>()
            val primaryStorage = Environment.getExternalStorageDirectory()
            if (primaryStorage != null && primaryStorage.exists()) {
                roots.add(primaryStorage)
            }

            // Detecta e adiciona cartões SD externos montados no sistema (/storage/XXXX-XXXX, etc)
            val storageDir = File("/storage")
            if (storageDir.exists() && storageDir.isDirectory) {
                storageDir.listFiles()?.forEach { file ->
                    if (file.isDirectory && !file.name.equals("emulated", ignoreCase = true) && !file.name.startsWith(".")) {
                        roots.add(file)
                    }
                }
            }

            val validRoots = roots.map { 
                try { it.canonicalFile } catch (e: Exception) { it }
            }.distinctBy { it.absolutePath }.filter { it.exists() && it.canRead() }

            val supportedExtensions = setOf("mkv", "mp4", "avi", "mov", "webm", "ts", "m4v")

            fun scanDirRecursively(dir: File) {
                val files = dir.listFiles() ?: return
                for (file in files) {
                    if (file.isDirectory) {
                        // Ignora pastas do sistema para performance ultra-rápida
                        val name = file.name.lowercase()
                        if (!name.startsWith(".") && name != "android" && name != "cache") {
                            scanDirRecursively(file)
                        }
                    } else if (file.isFile) {
                        val ext = file.extension.lowercase()
                        if (supportedExtensions.contains(ext)) {
                            val canonicalPath = try { file.canonicalPath } catch (e: Exception) { file.absolutePath }
                            val absolutePath = file.absolutePath
                            if (!scannedPaths.contains(canonicalPath) && !scannedPaths.contains(absolutePath)) {
                                val stableId = Math.abs(absolutePath.hashCode().toLong())
                                val fileUri = Uri.fromFile(file)
                                val folderName = file.parentFile?.name ?: "Vídeos"
                                val category = categorizePath(absolutePath)
                                val seasonName = extractSeasonName(absolutePath)
                                var displayTitle = cleanTitle(file.nameWithoutExtension)

                                if (category == MediaCategoryType.SERIES) {
                                    val seriesName = getSeriesNameFromPath(absolutePath)
                                    val isGenericEpisodeCode = displayTitle.matches(Regex("(?i)^s\\d+e\\d+$")) || displayTitle.matches(Regex("(?i)^ep\\d+$")) || displayTitle.matches(Regex("(?i)^\\d+x\\d+$"))
                                    if (isGenericEpisodeCode && seriesName.isNotEmpty()) {
                                        displayTitle = "$seriesName - $displayTitle"
                                    }
                                }

                                videoList.add(
                                    MediaItem(
                                        id = stableId,
                                        title = displayTitle,
                                        uri = fileUri,
                                        path = absolutePath,
                                        duration = 0L,
                                        size = file.length(),
                                        category = category,
                                        folderName = folderName,
                                        seasonName = seasonName,
                                        thumbnailUri = fileUri
                                    )
                                )
                            }
                        }
                    }
                }
            }

            for (root in validRoots) {
                scanDirRecursively(root)
            }
        } catch (e: Exception) {
            android.util.Log.e("GameFlix_DEBUG", "Erro na varredura direta de arquivos: ${e.message}")
        }

        videoList
    }

    suspend fun groupMediaItemsIntoCategories(videoList: List<MediaItem>): List<MediaCategory> = withContext(Dispatchers.IO) {
        val categories = mutableListOf<MediaCategory>()

        // 1. CARROSSEL DE SÉRIES, DESENHOS & COLEÇÕES (Agrupados juntas na primeira fileira da tela!)
        val groupDisplayItems = mutableListOf<HomeDisplayItem>()

        // A) Processa Coleções e Franquias de Filmes (ex: Barbie, A Era do Gelo)
        val rawMovies = videoList.filter { it.category == MediaCategoryType.MOVIES }
        // Deduplica filmes com mesmo título limpo e tamanho similar
        val movies = rawMovies.distinctBy { "${it.title.lowercase()}_${it.size}" }
        val standaloneMovies = mutableListOf<MediaItem>()

        if (movies.isNotEmpty()) {
            val collectionMap = mutableMapOf<String, MutableList<MediaItem>>()
            for (movie in movies) {
                val collectionName = detectCollectionName(movie)
                if (collectionName != null) {
                    collectionMap.getOrPut(collectionName) { mutableListOf() }.add(movie)
                } else {
                    standaloneMovies.add(movie)
                }
            }

            for ((collName, collMovies) in collectionMap.entries) {
                if (collMovies.size > 1) {
                    val banner = findBestBannerUri(collName, collMovies)
                    val movieColl = MovieCollectionItem(
                        title = collName,
                        bannerUri = banner,
                        movies = collMovies.sortedBy { it.title }
                    )
                    groupDisplayItems.add(HomeDisplayItem.MovieCollection(movieColl))
                } else {
                    standaloneMovies.addAll(collMovies)
                }
            }
        }

        // B) Processa Séries e Desenhos Animados (ex: A Casa do Mickey Mouse)
        val rawSeriesVideos = videoList.filter { it.category == MediaCategoryType.SERIES }
        // Deduplica episódios da mesma série com mesmo título/caminho-relativo e tamanho similar
        val seriesVideos = rawSeriesVideos.distinctBy { "${it.title.lowercase()}_${it.seasonName}_${it.size}" }

        if (seriesVideos.isNotEmpty()) {
            val seriesByName = seriesVideos.groupBy { getSeriesNameFromPath(it.path) }
            for ((seriesName, items) in seriesByName.entries) {
                val seasonsGrouped = items.groupBy { 
                    if (it.seasonName.isNotEmpty()) it.seasonName else "Temporada 1"
                }.toSortedMap(Comparator { s1, s2 ->
                    val num1 = Regex("\\d+").find(s1)?.value?.toIntOrNull() ?: Int.MAX_VALUE
                    val num2 = Regex("\\d+").find(s2)?.value?.toIntOrNull() ?: Int.MAX_VALUE
                    num1.compareTo(num2)
                }).mapValues { entry -> entry.value.sortedBy { it.path } }

                val seriesBanner = findBestBannerUri(seriesName, items)
                val seriesItem = SeriesItem(
                    title = seriesName,
                    bannerUri = seriesBanner,
                    seasons = seasonsGrouped
                )
                groupDisplayItems.add(HomeDisplayItem.Series(seriesItem))
            }
        }

        // Adiciona a categoria unificada 'Séries & Coleções' ordenada A-Z no topo!
        if (groupDisplayItems.isNotEmpty()) {
            val sortedGroup = groupDisplayItems.sortedBy { item ->
                when (item) {
                    is HomeDisplayItem.MovieCollection -> item.collection.title.lowercase()
                    is HomeDisplayItem.Series -> item.series.title.lowercase()
                    else -> ""
                }
            }
            categories.add(MediaCategory(type = MediaCategoryType.COLLECTIONS, title = "Séries & Coleções", displayItems = sortedGroup))
        }

        // 2. CARROSSEL DE FILMES INDIVIDUAIS - Ordenados A-Z
        if (standaloneMovies.isNotEmpty()) {
            val movieDisplayItems = mutableListOf<HomeDisplayItem>()
            val sortedStandalone = standaloneMovies.sortedBy { it.title }
            for (singleMovie in sortedStandalone) {
                movieDisplayItems.add(HomeDisplayItem.Movie(singleMovie))
            }
            categories.add(MediaCategory(type = MediaCategoryType.MOVIES, title = "Filmes", displayItems = movieDisplayItems))
        }

        // 3. OUTROS (Vídeos de Família/Pessoais) - Ordenados A-Z
        val others = videoList.filter { it.category == MediaCategoryType.OTHER }
        if (others.isNotEmpty()) {
            val sortedOthers = others.sortedBy { it.title }
            val otherDisplayItems = sortedOthers.map { HomeDisplayItem.Other(it) }
            categories.add(MediaCategory(type = MediaCategoryType.OTHER, title = "Outros Vídeos", displayItems = otherDisplayItems))
        }

        categories
    }

    fun detectCollectionName(movie: MediaItem): String? {
        val lowerTitle = movie.title.lowercase()
        val lowerPath = movie.path.lowercase()

        val keywords = listOf(
            "barbie", "como treinar", "comotreinar", "dragon", "era do gelo", "eradogelo", "ice age",
            "vale encantado", "valeencantado", "land before time", "moana", "bambi", "toy story",
            "meu malvado", "minions", "shrek", "frozen", "carros", "loki", "avengers", "homem aranha", "spider",
            "pequena sereia", "sereia", "mermaid", "little mermaid",
            "bela e a fera", "bela e fera", "beauty and the beast",
            "dama e o vagabundo", "dama e vagabundo", "lady and the tramp",
            "rei leao", "rei leão", "lion king",
            "aladdin", "aladin", "pocahontas", "mulan", "tarzan", "irmao urso", "brother bear",
            "detona ralph", "wreck it ralph", "kung fu panda", "madagascar",
            "procurando nemo", "procurando dory", "finding nemo", "os incriveis", "incredibles",
            "monstros sa", "monstros s.a", "hotel transilvania", "sing", "trolls", "tinker bell", "sininho"
        )

        val isEnglish = com.kidsflix.app.utils.LanguageManager.currentLanguage.value == com.kidsflix.app.utils.AppLanguage.ENGLISH

        for (key in keywords) {
            if (lowerTitle.contains(key) || lowerPath.contains(key)) {
                return getFranchiseName(key, isEnglish)
            }
        }

        // Se o arquivo estiver dentro de uma pasta dedicada com nome característico de coleção
        val parentFolderName = try { File(movie.path).parentFile?.name ?: "" } catch (e: Exception) { "" }
        val lowerParent = parentFolderName.lowercase()
        when {
            lowerParent.contains("sereia") || lowerParent.contains("mermaid") -> return if (isEnglish) "The Little Mermaid" else "A Pequena Sereia"
            lowerParent.contains("bela e a fera") || lowerParent.contains("beauty and the beast") -> return if (isEnglish) "Beauty and the Beast" else "A Bela e a Fera"
            lowerParent.contains("dama e o vagabundo") || lowerParent.contains("lady and the tramp") -> return if (isEnglish) "Lady and the Tramp" else "A Dama e o Vagabundo"
            lowerParent.contains("rei leao") || lowerParent.contains("lion king") -> return if (isEnglish) "The Lion King" else "O Rei Leão"
            lowerParent.contains("moana") -> return "Moana"
        }

        return null
    }

    private fun categorizePath(path: String): MediaCategoryType {
        val lowerPath = path.lowercase()
        val seriesRegex = Regex("(?i)s\\d+e\\d+|\\d+x\\d+|ep\\d+|episodio|episódio|season|sesson|sessao|sessão|temporada|série|serie|desenho")

        return when {
            seriesRegex.containsMatchIn(lowerPath) -> MediaCategoryType.SERIES
            lowerPath.contains("dcim") || lowerPath.contains("camera") || lowerPath.contains("whatsapp") -> MediaCategoryType.OTHER
            else -> MediaCategoryType.MOVIES
        }
    }

    private fun extractSeasonName(fullPath: String): String {
        return try {
            val file = File(fullPath)
            val parentName = file.parentFile?.name ?: ""
            val lower = parentName.lowercase()
            
            if (lower.contains("season") || lower.contains("sesson") || lower.contains("sessao") || lower.contains("sessão") || lower.contains("temporada")) {
                val numMatch = Regex("\\d+").find(parentName)?.value?.toIntOrNull()
                if (numMatch != null) {
                    val formattedNum = String.format("%02d", numMatch)
                    "Temporada $formattedNum"
                } else {
                    formatCleanFolderName(parentName)
                }
            } else {
                ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    fun getSeriesNameFromPath(fullPath: String): String {
        val seriesName = try {
            val file = File(fullPath)
            val parent = file.parentFile
            val parentName = parent?.name ?: "Série"

            val lowerParent = parentName.lowercase()
            if (lowerParent.contains("season") || lowerParent.contains("sesson") || lowerParent.contains("sessao") || lowerParent.contains("sessão") || lowerParent.contains("temporada")) {
                val grandParentName = parent?.parentFile?.name ?: parentName
                formatCleanFolderName(grandParentName)
            } else {
                formatCleanFolderName(parentName)
            }
        } catch (e: Exception) {
            "Série"
        }

        val lower = seriesName.lowercase()
        return when {
            lower.contains("mickey") -> "A Casa do Mickey Mouse"
            lower.contains("leão") || lower.contains("leao") || lower.contains("lion guard") -> "A Guarda do Leão"
            lower.contains("minnie") -> "Minnie Toons"
            else -> seriesName
        }
    }

    // Tenta encontrar a melhor imagem de capa para o GRUPO (Série/Coleção):
    // 1º Tenta a Capa HD oficial da Série/Coleção no TMDB pelo nome da Série (ex: "A Casa do Mickey Mouse")
    // 2º Se já houver imagem de capa oficial definida para o grupo, preserva
    // 3º Arquivo local da pasta (poster.jpg/cover.jpg)
    // 4º Frame de vídeo local como último recurso
    companion object {
        private val groupBannerCache = mutableMapOf<String, android.net.Uri>()

        fun setGroupBanner(groupName: String, uri: android.net.Uri) {
            groupBannerCache[groupName] = uri
        }

        fun clearBannerCache() {
            groupBannerCache.clear()
        }
    }

    private suspend fun findBestBannerUri(titleGroup: String, items: List<MediaItem>): android.net.Uri? {
        if (items.isEmpty()) return null

        // 1. PRIMEIRO PASSO: Se já existe um banner gravado no cache estático de grupos, retorna IMEDIATAMENTE!
        groupBannerCache[titleGroup]?.let { return it }

        // 2. SEGUNDO PASSO: Se o grupo já possui uma capa gravada no banco de dados (HTTP TMDB), preserva!
        val existingBanner = items.firstOrNull { it.thumbnailUri != null && it.thumbnailUri.toString().startsWith("http") }?.thumbnailUri
            ?: items.firstOrNull { it.isOmdbSynced && it.thumbnailUri != null && it.thumbnailUri.toString().isNotEmpty() }?.thumbnailUri
            
        if (existingBanner != null) {
            groupBannerCache[titleGroup] = existingBanner
            return existingBanner
        }

        // 3. TERCEIRO PASSO: Procura se existe especificamente um arquivo de capa dedicado (poster.jpg / folder.jpg / cover.jpg) na pasta
        for (item in items) {
            try {
                val folder = File(item.path).parentFile
                if (folder != null && folder.exists()) {
                    val posterFile = folder.listFiles()?.firstOrNull { file ->
                        val name = file.name.lowercase()
                        (name.startsWith("poster") || name.startsWith("folder") || name.startsWith("cover") || name.startsWith("fanart")) && (name.endsWith(".jpg") || name.endsWith(".png")) && !file.isDirectory
                    }
                    if (posterFile != null) {
                        val uri = android.net.Uri.fromFile(posterFile)
                        groupBannerCache[titleGroup] = uri
                        return uri
                    }
                }
            } catch (e: Exception) {
                // Continua para a próxima alternativa
            }
        }

        return null
    }

    private fun formatCleanFolderName(folderName: String): String {
        return folderName
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ") // Ex: aCasa -> a Casa
            .replace(Regex("(?<=[A-Z])(?=[A-Z][a-z])"), " ") // Ex: ACasa -> A Casa
            .replace(Regex("[._-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun cleanTitle(rawTitle: String): String {
        return rawTitle
            .replace("_", " ")
            .replace(".", " ")
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
            .replace(Regex("(?<=[a-zA-Z])(?=\\d)"), " ")
            .replace(Regex("(?<=\\d)(?=[a-zA-Z])"), " ")
            .replace(Regex("\\b(19|20)\\d{2}\\b"), "") // Remove anos (ex: 2016, 2024)
            .replace(Regex("(?i)1080p|720p|bluray|webrip|x264|x265|aac|mkv|mp4"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isInternetAvailable(): Boolean {
        return try {
            val connectivityManager = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }
}
