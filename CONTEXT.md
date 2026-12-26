# Contexto do Projeto: GameFlix (Android Local Video Player)

## 📌 Objetivo Principal
O **GameFlix** é um aplicativo Android nativo desenvolvido em **Kotlin + Jetpack Compose**, desenhado e otimizado especificamente para **Tablets Android** (dispositivo de referência: *Samsung Galaxy Tab S6 Lite - 2000x1200 / WXGA*). 

O foco é proporcionar uma experiência de streaming local extremamente fluida, bonita e intuitiva (estilo Netflix / Disney+), voltada para crianças e família, para assistir a vídeos e séries locais salvos no cartão SD/armazenamento interno.

---

## 🏗️ Arquitetura e Estrutura Técnica

### 1. **Stack Tecnológica**
- **Linguagem**: Kotlin (Nativo)
- **UI Framework**: Jetpack Compose (Material 3) com suporte 100% Immersive Fullscreen.
- **Banco de Dados Local**: Room Database (`AppDatabase`, `MediaItemDao`, `MediaItemEntity`) para persistência de progresso, títulos bilíngues e cache de imagens.
- **Carregamento de Imagens**: Coil (com `VideoFrameDecoder` para extração de thumbnail de vídeos locais em microsegundos e suporte a imagens WebP/HTTP).
- **API de Metadados Online**: **TMDB API v3** (com fallback bilingue PT-BR / EN-US, busca inteligente por nome limpo, regex de episódios/temporadas e capas em HD).
- **Player de Vídeo**: ExoPlayer (AndroidX Media3) com controle de gestos, barra de progresso e controle de volume (bloqueio de tela/Kids Touch Lock desativado).

---

## 🎨 Design & Sistema de UI/UX

1. **Top Carrossel Unificado ("Séries & Coleções" / "Series & Collections")**:
   - Agrupa Franquias/Coleções de Filmes (*Barbie*, *A Era do Gelo*, *Moana*, *Bambi*, etc.) e Séries/Desenhos Animados (*A Casa do Mickey Mouse*, *A Guarda do Leão*, *Minnie Toons*) em um único carrossel no topo, ordenado alfabeticamente de **A a Z**.
2. **Título da Fileira Vertical (Side Title)**:
   - Posicionado no **lado esquerdo** de cada carrossel da tela inicial, com exibição de texto vertical de cima para baixo centralizado, quebra de linha por palavra e estilizado na cor **Lilás Claro Vibrante (`#E040FB`)**.
3. **Cards de Mídia (Media Card)**:
   - Proporção vertical estilo Poster de Cinema (~2:3).
   - Suporte a **2 linhas de texto** no título do card (`maxLines = 2`, `fontSize = 15.sp`, `lineHeight = 18.sp`) com reticências para evitar cortes de nomes longos.
   - Selo de avaliação IMDb em destaque (★ rating).
   - Ícone de informações técnicas (`i`) configurável para exibir dialog com caminho de arquivo, duração e sinopse.

---

## 🔄 Suporte Multilíngue e Sistema de Varredura (MediaScanner & Repository)

1. **Gerenciador de Idiomas (`LanguageManager`)**:
   - Suporte a **Português** e **Inglês**.
   - **Troca de Idioma Automática**: Alterar o idioma nas Configurações dispara automaticamente o escaneamento dos vídeos e atualiza a interface, os headers de categorias e os títulos/sinopses vindos do TMDB.
2. **Detecção e Agrupamento Flexível de Séries/Temporadas**:
   - Reconhecimento automático de pastas e arquivos contendo qualquer uma das variações: `Season`, `Sesson`, `Sessao`, `Sessão` ou `Temporada` (ex: `/ACasadoMickeyMouse/Season05/S05E01.mkv`).
   - Abstração do nome do grupo subindo para o nível pai da pasta da série.
   - **Separação estrita de buscas no TMDB**:
     - *Grupos de Séries/Desenhos*: Chamam `fetchSeriesDetails()` (endpoint `search/tv`), garantindo a capa HD principal oficial da Série TV (ex: `/4vNQVFa4icNSphODjw1wFXTfDcJ.jpg` para *A Casa do Mickey Mouse*).
     - *Episódios sem imagem individual ou com Season não cadastrado*: Usam como fallback automático a capa oficial HD da Série.
     - *Coleções de Filmes*: Chamam `fetchMediaDetails()` (endpoint `search/movie`), garantindo o poster oficial de cinema para *Moana*, *Bambi*, *Barbie*, etc.
3. **Sincronização em 2 Fases (Ultra-Rápida)**:
   - **Fase 1 (Varredura Local Instantânea)**: Exibe instantaneamente 100% dos vídeos na tela usando thumbnails locais/existentes em menos de 1 segundo.
   - **Fase 2 (Busca Online Paralela)**: Processa em lote de 6 chamadas simultâneas HTTP ao TMDB para enriquecer capas HD, sinopses e notas IMDb sem travar a UI.
   - **Zerar Banco de Dados**: Opção nas Configurações que força a atualização limpa do cache TMDB.

---

## 📂 Arquivos Principais do Projeto

- **[`MainActivity.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/MainActivity.kt)**: Gerenciamento de navegação, permissões de armazenamento e disparo dos escaneamentos.
- **[`MediaScanner.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/data/scanner/MediaScanner.kt)**: Leitura de arquivos locais do MediaStore/SD, categorização, extração de séries/coleções e atribuição de capas HD (`findBestBannerUri`).
- **[`MediaRepository.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/data/repository/MediaRepository.kt)**: Orquestração do Room DB e sincronização paralela com TMDB.
- **[`TmdbPosterFetcher.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/data/api/TmdbPosterFetcher.kt)**: Comunicação com a API do TMDB (endpoints `search/tv`, `search/movie`, `search/multi` e `season/episode`).
- **[`MediaRow.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/ui/components/MediaRow.kt)**: Carrossel com título vertical à esquerda na cor Lilás Claro.
- **[`MediaCard.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/ui/components/MediaCard.kt)**: Card individual com poster ~2:3 e títulos de 2 linhas.
- **[`SeriesDetailScreen.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/ui/screens/SeriesDetailScreen.kt)**: Tela de episódios da série com ordenação numérica de temporadas (`Temporada 01`, `Temporada 02`...).
- **[`SettingsScreen.kt`](file:///Users/ogameleira/Development/LocalVidoesApp/app/src/main/java/com/kidsflix/app/ui/screens/SettingsScreen.kt)**: Configurações de idioma, escaneamento manual e opção de zerar banco de dados.
