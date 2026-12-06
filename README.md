# Spotify Lyrics HUD 2.2.1 (Fabric, Minecraft 1.21.4)

## Budowanie na GitHubie
1. Wrzuć całą zawartość tego folderu do repozytorium (w głównym katalogu: `build.gradle`, `src/`, `.github/`...).
2. Po pushu odpal się workflow **build** (zakładka *Actions*). Gotowy plik jar jest w artefakcie **SpotifyLyricsHUD**.
3. Jar wrzuć do `mods` (Minecraft 1.21.4 + Fabric Loader + Fabric API, Windows, aplikacja Spotify).

Lokalnie: `./gradlew build` -> `build/libs/spotify-lyrics-hud-2.2.1.jar` (Java 21).

## Co zmieniono względem 2.2.0
- Zegar piosenki: nowa próbka ze Spotify (np. po przewinięciu) zawsze od razu ustawia pozycję;
  bez nowych danych zegar leci sam; przy zmianie utworu stara pozycja nie jest przenoszona.
- Okładka: skrypt czeka na miniaturkę do ok. 10 s i pomija starą okładkę poprzedniego utworu.
- Diagnostyka: w `config/spotifylyrics.json` ustaw `"debug": true`, a mod zapisze
  `config/spotifylyrics-debug.log` (surowe pozycje ze Spotify) - przydatne, gdy synchronizacja dalej nie gra.

## Uwaga
Źródła odtworzone ze skompilowanego jara (dekompilacja + nazwy Yarn 1.21.4+build.8).
