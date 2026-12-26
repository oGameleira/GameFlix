package com.kidsflix.app.utils

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    PORTUGUESE("pt", "Português")
}

object LanguageManager {

    private val _currentLanguage = mutableStateOf(AppLanguage.ENGLISH)
    val currentLanguage: State<AppLanguage> = _currentLanguage

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("gameflix_prefs", Context.MODE_PRIVATE)
        val code = prefs.getString("app_language", AppLanguage.ENGLISH.code) ?: AppLanguage.ENGLISH.code
        _currentLanguage.value = if (code == "pt") AppLanguage.PORTUGUESE else AppLanguage.ENGLISH
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        _currentLanguage.value = language
        context.getSharedPreferences("gameflix_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("app_language", language.code)
            .apply()
    }

    fun getString(key: String): String {
        val isPt = _currentLanguage.value == AppLanguage.PORTUGUESE
        return when (key) {
            // Header / App Name
            "settings_title" -> if (isPt) "Configurações" else "Settings"
            "scan_options_title" -> if (isPt) "Opções de Escaneamento de Mídia" else "Media Scan Options"
            "auto_scan_label" -> if (isPt) "Executar escaneamento automático ao abrir o aplicativo" else "Run automatic media scan on app launch"
            "reset_database_label" -> if (isPt) "Recriar biblioteca do zero (Apaga o cache atual e busca novamente todas as capas e informações online)" else "Rebuild library from scratch (Clears cached data and re-downloads all posters & info online)"
            "scanning_in_progress" -> if (isPt) "Escaneando mídias..." else "Scanning media..."
            "start_manual_scan" -> if (isPt) "INICIAR ESCANEAMENTO MANUAL" else "START MANUAL SCAN"

            // Language Settings
            "language_title" -> if (isPt) "Idioma do Aplicativo" else "App Language"
            "language_desc" -> if (isPt) "Escolha o idioma de exibição de rótulos e menus" else "Choose display language for labels and menus"

            // HomeScreen & Categories
            "search_placeholder" -> if (isPt) "Buscar filmes, séries ou desenhos..." else "Search movies, series or cartoons..."
            "category_collections" -> if (isPt) "Coleções" else "Collections"
            "category_movies" -> if (isPt) "Filmes" else "Movies"
            "category_series" -> if (isPt) "Séries & Desenhos" else "Series & Cartoons"
            "category_series_collections" -> if (isPt) "Séries & Coleções" else "Series & Collections"
            "category_other" -> if (isPt) "Outros Vídeos" else "Other Videos"
            "available_movies_count" -> if (isPt) "Filmes disponíveis" else "Available Movies"
            "available_episodes_count" -> if (isPt) "Episódios disponíveis" else "Available Episodes"
            "season_label" -> if (isPt) "Temporada" else "Season"
            "no_videos_found" -> if (isPt) "Nenhum vídeo encontrado" else "No videos found"
            "synopsis_label" -> if (isPt) "Sinopse" else "Synopsis"
            "full_file_path_label" -> if (isPt) "Caminho Completo do Arquivo" else "Full File Path"
            "duration_label" -> if (isPt) "Duração" else "Duration"
            
            else -> key
        }
    }
}
