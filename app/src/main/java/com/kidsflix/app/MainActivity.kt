package com.kidsflix.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.kidsflix.app.data.model.MediaCategory
import com.kidsflix.app.data.model.MediaItem
import com.kidsflix.app.data.model.MovieCollectionItem
import com.kidsflix.app.data.model.SeriesItem
import com.kidsflix.app.data.repository.MediaRepository
import com.kidsflix.app.ui.screens.HomeScreen
import com.kidsflix.app.ui.screens.MovieCollectionDetailScreen
import com.kidsflix.app.ui.screens.PlayerScreen
import com.kidsflix.app.ui.screens.SeriesDetailScreen
import com.kidsflix.app.ui.theme.GameFlixTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var categoriesState = mutableStateOf<List<MediaCategory>>(emptyList())
    private var isLoadingState = mutableStateOf(false)
    private var selectedVideoState = mutableStateOf<MediaItem?>(null)
    private var selectedCollectionState = mutableStateOf<MovieCollectionItem?>(null)
    private var selectedSeriesState = mutableStateOf<SeriesItem?>(null)
    private var isSettingsOpenState = mutableStateOf(false)

    private var scanProgressState = mutableStateOf("")

    private var showSplashState = mutableStateOf(true)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            loadVideosSmart()
        } else {
            isLoadingState.value = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        // Inicializa o gerenciador de idiomas com a preferência salva (ou Inglês por padrão)
        com.kidsflix.app.utils.LanguageManager.init(this)

        // Configura o aplicativo para ocupar 100% da tela cheia (Immersive Sticky Mode)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        val windowInsetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())

        checkAndRequestPermissions()

        setContent {
            GameFlixTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF141414)
                ) {
                    val selectedVideo = selectedVideoState.value
                    val selectedCollection = selectedCollectionState.value
                    val selectedSeries = selectedSeriesState.value
                    val isSettingsOpen = isSettingsOpenState.value
                    val scanProgress = scanProgressState.value

                    when {
                        // 0. Tela Splash com Dedicatória Especial
                        showSplashState.value -> {
                            com.kidsflix.app.ui.screens.SplashScreen(
                                onSplashFinished = { showSplashState.value = false }
                            )
                        }
                        // 1. Tela de Configurações
                        isSettingsOpen -> {
                            com.kidsflix.app.ui.screens.SettingsScreen(
                                onBack = { 
                                    isSettingsOpenState.value = false 
                                },
                                onStartScan = { triggerManualScan() },
                                isScanning = isLoadingState.value,
                                scanProgress = scanProgress,
                                onLanguageChanged = {
                                    // Dispara um escaneamento automático para atualizar todas as capas e títulos de séries/coleções no novo idioma!
                                    triggerManualScan()
                                },
                                onDataCleared = {
                                    // Limpa o estado da Tela Inicial em memória sem sair da tela de Configurações
                                    categoriesState.value = emptyList()
                                },
                                onShowSplash = {
                                    showSplashState.value = true
                                }
                            )
                        }
                        // 2. Player de Vídeo em execução
                        selectedVideo != null -> {
                            PlayerScreen(
                                videoUri = selectedVideo.uri,
                                onBack = { selectedVideoState.value = null }
                            )
                        }
                        // 3. Tela de Detalhes de Coleção de Filmes (ex: Coleção Barbie)
                        selectedCollection != null -> {
                            MovieCollectionDetailScreen(
                                collection = selectedCollection,
                                onMovieClick = { movie -> selectedVideoState.value = movie },
                                onBack = { selectedCollectionState.value = null }
                            )
                        }
                        // 4. Tela de Detalhes da Série (Seasons e Episódios)
                        selectedSeries != null -> {
                            SeriesDetailScreen(
                                series = selectedSeries,
                                onEpisodeClick = { episode -> selectedVideoState.value = episode },
                                onBack = { selectedSeriesState.value = null }
                            )
                        }
                        // 5. Tela Principal (Filmes, Coleções, Séries e Outros)
                        else -> {
                            HomeScreen(
                                categories = categoriesState.value,
                                isLoading = isLoadingState.value,
                                scanProgress = scanProgress,
                                onMovieClick = { movie -> selectedVideoState.value = movie },
                                onCollectionClick = { collection -> selectedCollectionState.value = collection },
                                onSeriesClick = { series -> selectedSeriesState.value = series },
                                onSettingsClick = { isSettingsOpenState.value = true },
                                onStartScan = { triggerManualScan() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadVideosSmart()
        } else {
            requestPermissionLauncher.launch(permission)
        }
    }

    private fun loadVideosSmart() {
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val repository = MediaRepository(this@MainActivity)
                val prefs = getSharedPreferences("gameflix_prefs", MODE_PRIVATE)
                val autoScanOnStart = prefs.getBoolean("auto_scan_on_start", false)

                val cached = repository.getCachedCategories()

                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    categoriesState.value = cached
                    isLoadingState.value = false
                }
            } catch (_: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isLoadingState.value = false
                }
            }
        }
    }

    private fun triggerManualScan() {
        // Redireciona imediatamente para a Tela Inicial para que o usuário veja os filmes aparecendo em tempo real
        isSettingsOpenState.value = false
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val repository = MediaRepository(this@MainActivity)
                performScanInternal(repository)
            } catch (_: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    isLoadingState.value = false
                }
            }
        }
    }

    private suspend fun performScanInternal(repository: MediaRepository) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            isLoadingState.value = true
            scanProgressState.value = ""
        }

        val prefs = getSharedPreferences("gameflix_prefs", MODE_PRIVATE)
        val shouldResetDb = prefs.getBoolean("reset_db_on_scan", false)

        val freshData = repository.syncLocalMedia(
            resetDb = shouldResetDb,
            onProgress = { current, total ->
                val percent = if (total > 0) (current * 100) / total else 0
                val progressText = "$current / $total ($percent%)"
                lifecycleScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    scanProgressState.value = progressText
                }
            },
            onPartialUpdate = { partialCategories ->
                lifecycleScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    categoriesState.value = partialCategories
                }
            }
        )

        // Se a opção de zerar o banco estava marcada, desmarca após concluir o escaneamento por segurança
        if (shouldResetDb) {
            prefs.edit { putBoolean("reset_db_on_scan", false) }
        }

        // Marca que o primeiro escaneamento já foi concluído
        prefs.edit { putBoolean("has_ever_scanned", true) }

        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            categoriesState.value = freshData
            isLoadingState.value = false
            scanProgressState.value = ""
        }
    }
}
