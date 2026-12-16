# Panel 1.21.10 Kruszynka003 (Fabric 1.21.10)

Klawisz K otwiera panel graczy. Klik w nick -> serca, tryb gry, zbroja, ręce.
Scroll nad listą przewija nicki. ESC zamyka. Klawisz zmienisz w Sterowanie -> "Panel graczy".

## Budowanie
Wymagane: JDK 21.
1. Najprościej: pobierz szablon z https://fabricmc.net/develop/template/ (1.21.10), skopiuj do niego
   `src/` z tego projektu, popraw `gradle.properties` jeśli trzeba i uruchom `./gradlew build`.
2. Albo w tym folderze: `gradle wrapper --gradle-version 8.14.3` (potrzebny zainstalowany Gradle), potem `./gradlew build`.
Gotowy plik: `build/libs/Panel 1.21.10 Kruszynka003-1.0.0.jar` (NIE ten `-sources`).
Do folderu mods wrzuć jar + Fabric API dla 1.21.10.
