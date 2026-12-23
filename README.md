# AMTV PL

**Polski** · [English](README.en.md) · [Kompilacja](#kompilacja) · [Prywatność](#prywatność) · [Autorzy](#autorzy-i-podziękowania)

> **Oryginalny projekt — [megarohas/apple-music-android-tv](https://github.com/megarohas/apple-music-android-tv)**
>
> Codex przygotował polską adaptację na podstawie [AMTV 1.0.9](https://github.com/megarohas/apple-music-android-tv/tree/764ee1527677607aeeadb8ace1ca5454c00aa199). Dziękujemy autorowi i współtwórcom AMTV.

Słuchaj Apple Music na Android TV lub Google TV, steruj odtwarzaczem pilotem i śledź tekst piosenki obok okładki albo na zdjęciach ze SkyFolio.

AMTV PL to niezależny projekt. Apple nie jest jego autorem ani sponsorem.

| Wersja | Wymagania |
| --- | --- |
| `1.0.9-pl.9` · `pl.dom.amtv` | Android 10 lub nowszy (API 29+), WebView z obsługą Widevine, internet i aktywna subskrypcja Apple Music |
| Opcjonalny pokaz zdjęć | SkyFolio z własnym albumem, ustawione jako aktywny wygaszacz systemowy. Sprawdzono na Sony BRAVIA z Google TV. |

Muzykę odtwarza [internetowy odtwarzacz Apple](https://music.apple.com/) w systemowym WebView. Aplikacja dodaje interfejs do obsługi pilotem. Telefon nie musi przesyłać dźwięku. Wersja ta nie obsługuje trybu offline, Lossless ani Dolby Atmos. Zmiany po stronie Apple mogą wpływać na działanie klienta.

**Repozytorium zawiera źródła i testy.** Aby uzyskać APK, [zbuduj i podpisz aplikację](#kompilacja) własnym kluczem. Wyszukiwanie tekstów w LRCLIB jest domyślnie włączone. Przed pierwszym odtworzeniem możesz je wyłączyć w [ustawieniach](#prywatność).

## Pierwsze uruchomienie

1. Otwórz **AMTV PL** na telewizorze. Wybierz **Zaloguj się** i wpisz dane wyłącznie w oknie logowania Apple. Strzałkami **↑ ↓** wybierz pole, a przyciskiem **OK** otwórz klawiaturę. W razie potrzeby potwierdź logowanie na zaufanym urządzeniu.
2. Jeśli pojawia się prośba o użycie telefonu, wybierz klawiaturę ekranową, np. Gboard, w ustawieniach telewizora. To ustawienie dotyczy wszystkich aplikacji.
3. Wybierz **Biblioteka** lub **Szukaj** i uruchom utwór. Otworzy się widok **Teraz grane**.

Język zmienisz w **Ustawienia → Język**. Widok biblioteki pobiera do 100 pozycji z każdej głównej kategorii. Widok playlisty ładuje do pięciu stron po 100 utworów. Jeśli brakuje pozycji, spróbuj **Ustawienia → Wersja internetowa**. Naciśnij **Wstecz**, aby wrócić.

| Na ekranie | Obsługa pilotem |
| --- | --- |
| Listy i albumy | **OK** wybiera pozycję. Przytrzymanie **OK** otwiera dodatkowe opcje tam, gdzie są dostępne. |
| Ukryte przyciski odtwarzacza | **OK** pokazuje przyciski. **→** przechodzi do następnego utworu. **←** po 8 sekundach wraca na początek utworu, a wcześniej wybiera poprzedni utwór. |
| Zaznaczony pasek postępu | **← →** przewijają o 10 sekund. |
| Pokaz zdjęć | Pilot obsługuje SkyFolio. **Wstecz** wraca do AMTV PL, gdzie możesz zmienić utwór. |

## Teksty i pokaz zdjęć

Ikona **Tekst utworu** po prawej stronie przycisków odtwarzania steruje tekstem obok okładki. Domyślnie jest włączona. Aplikacja najpierw korzysta z czasów słów lub wersów udostępnianych przez Apple Music. Gdy ich brakuje, może poszukać nagrania w LRCLIB.

- **Tekst zsynchronizowany** podąża za pozycją odtwarzania, także po pauzie i przewinięciu. LRCLIB podaje czasy całych wersów. Różne wydania nagrania mogą się nieco różnić.
- **Tekst bez czasów** można przewijać przyciskami **↑ ↓** obok okładki, gdy przyciski odtwarzacza znikną. Taki tekst nie pojawia się na zdjęciach.
- **Brak dopasowania** powoduje wyświetlenie informacji i kolejnych utworów z kolejki, jeśli są dostępne.

### SkyFolio

1. W SkyFolio przygotuj pokaz i ustaw tę aplikację jako aktywny wygaszacz telewizora. AMTV PL nie potrzebuje dostępu do plików ani konta OneDrive. Nie każdy telewizor umożliwia aplikacji uruchomienie wygaszacza.
2. Podczas słuchania wybierz **Pokaz zdjęć** pod paskiem postępu lub odłóż pilot na 60 sekund. Przy ukrytych przyciskach skrót **↓ ↓ OK** rozpoczyna pokaz od razu. Otwarcie samego SkyFolio nie uruchamia muzyki.
3. Aby pozostać przy okładce, wyłącz **Po minucie** obok przycisku pokazu lub **Ustawienia → Automatyczny pokaz zdjęć**. Pokaz nadal można uruchomić ręcznie.
4. W **Ustawienia → Tekst podczas pokazu zdjęć** włącz lub wyłącz napisy niezależnie od tekstu przy okładce. U dołu zdjęcia widać aktualny wers i zapowiedź następnego. Przy dostępnych czasach słów przesuwa się podkreślenie. Pauza i przerwy w śpiewie ukrywają napisy.

### Dźwięk filmu w pokazie

Wyciszony film może być odtwarzany z muzyką. Jeśli włączysz opcjonalną usługę **AMTV PL · Dźwięk filmów SkyFolio**, aplikacja rozpoznaje kliknięcie ikony głośnika w SkyFolio. Włączenie dźwięku filmu wstrzymuje muzykę. Wyciszenie filmu lub powrót do zdjęć wznawia tylko utwór, który AMTV PL samo zatrzymało.

Działanie zależy od opisów przycisków udostępnianych przez SkyFolio. Obsługiwane są wybrane opisy polskie i angielskie. Zmiana głośności telewizora nie steruje pauzą. Gdy słychać dwie ścieżki, sprawdź usługę i wyłącz osobny podkład muzyczny w SkyFolio.

## Prywatność

| Funkcja | Dane i ustawienia |
| --- | --- |
| Apple Music | WebView przechowuje sesję Apple i lokalne dane aplikacji, w tym do 12 ostatnich wyszukiwań. Na wspólnym TV inne osoby mogą otworzyć bibliotekę. Użyj **Ustawienia → Wyloguj się z konta Apple**, aby odłączyć konto. |
| [LRCLIB](https://lrclib.net/docs) | Przy braku synchronizacji aplikacja może przesłać tytuł, wykonawcę, album, jeśli jest znany, i długość nagrania. Dotyczy to również własnych nagrań. Serwis widzi adres IP połączenia i wersję aplikacji. Zapytanie nie zawiera danych logowania Apple. Wyłącz **Ustawienia → Szukaj brakujących tekstów w LRCLIB**, aby zrezygnować. |
| Napisy nad zdjęciami | W specjalnym dostępie aplikacji w Androidzie zezwól AMTV PL na wyświetlanie nad aplikacjami i na dostęp do statystyk użycia. Android przyznaje szeroki dostęp. AMTV PL lokalnie sprawdza zmiany aktywnego ekranu podczas własnego pokazu, aby ukryć napisy po wyjściu. Nie zapisuje historii użycia aplikacji. |
| Dźwięk filmów | Wymaga dostępu do statystyk użycia oraz opcjonalnej usługi w ułatwieniach dostępu Androida. Podczas filmu usługa reaguje na zaznaczenie i kliknięcie kontrolek SkyFolio. Nie odczytuje zawartości okien, nie przechwytuje klawiszy, nie wykonuje gestów i nie nagrywa dźwięku. |

Jeśli napisy są widoczne wyłącznie przy okładce, sprawdź obie zgody Androida i uruchom pokaz z poziomu AMTV PL. Zgody możesz cofnąć osobno. Zwykłe odtwarzanie muzyki nie wymaga tych specjalnych uprawnień.

Gdy po zalogowaniu odtwarzacz nie widzi sesji, aplikacja może udostępnić mu wybrane pliki cookie logowania w obrębie domeny Apple Music na tym samym telewizorze. Debugowanie WebView i kopie zapasowe Androida są wyłączone. Dziennik Androida może zawierać godziny odtwarzania, stan logowania i kody błędów.

Opcja **Odśwież dane** czyści pamięć podręczną biblioteki i rekomendacji. Pełne usunięcie danych lokalnych jest dostępne w ustawieniach Androida dla AMTV PL. W zgłoszeniach błędów pomijaj dane konta, surowe logi, identyfikatory urządzeń i prywatne zdjęcia.

## Kompilacja

Uruchamiaj polecenia w katalogu głównym repozytorium. Potrzebujesz JDK 17 (`JAVA_HOME`), Android SDK (`ANDROID_HOME`) z Platform 36 i Build Tools 36.0.0, Bash, `curl`, `unzip`, `zip` i `shasum`. Do utworzenia klucza poniższą metodą potrzebny jest również OpenSSL. Skrypt pobiera AndroidX WebKit 1.10.0 i sprawdza sumę SHA-256.

**1. Wskaż własny klucz.** Skrypt oczekuje magazynu PKCS12 z aliasem `amtvpl` i pliku z hasłem. Przechowuj oba pliki poza repozytorium. Ustaw ścieżki w każdej nowej sesji terminala.

```sh
export KEYSTORE="$HOME/.amtv-pl/amtv-pl.p12"
export KEY_PASSWORD_FILE="$HOME/.amtv-pl/signing.pass"
```

**2. Tylko przy pierwszej kompilacji, jeśli nie masz klucza**, utwórz go poza katalogiem projektu. Poniższe polecenia zatrzymają się, jeśli katalog już istnieje. Zachowaj klucz i hasło do przyszłych aktualizacji.

```sh
(
  set -eu
  umask 077
  mkdir "$HOME/.amtv-pl"
  openssl rand -hex 32 > "$KEY_PASSWORD_FILE"
  "$JAVA_HOME/bin/keytool" -genkeypair -alias amtvpl -keyalg RSA -keysize 3072 \
    -validity 10000 -dname "CN=AMTV PL" -storetype PKCS12 \
    -keystore "$KEYSTORE" -storepass:file "$KEY_PASSWORD_FILE"
)
```

**3. Zbuduj APK.** [Skrypt](amtv/build-pl.sh) podpisze aplikację i sprawdzi podpis oraz wyrównanie pliku.

```sh
bash amtv/build-pl.sh
```

### Instalacja i aktualizacja

Plik wynikowy to `amtv/build/AMTV-PL.apk`. Przy aktualizacji użyj tego samego klucza co poprzednio. Jeśli podpis jest inny, Android odrzuci aktualizację. Odinstalowanie aplikacji usuwa jej lokalne dane.

Przed aktualizacją przejdź na ekran główny Google TV. Zamknięcie działającej aplikacji w trakcie instalacji może przywrócić ostatnio wybrane wejście HDMI i wybudzić podłączone urządzenie przez HDMI-CEC.

Jeśli korzystasz z ADB i masz podłączony tylko jeden autoryzowany telewizor, możesz zainstalować APK z katalogu głównego projektu.

```sh
adb devices
adb install -r amtv/build/AMTV-PL.apk
```

### Testy

Po kompilacji uruchom testy. Użyto Node.js 24 i npm. Skrypt Java korzysta z plików utworzonych podczas kompilacji.

```sh
npm ci --ignore-scripts --prefix test
node test/remote.cjs
node test/lyrics.cjs
node test/popup.cjs
bash test/session.sh
```

Lokalne testy symulują MusicKit, logowanie i użycie pilota. Sprawdzają też działanie napisów, pauzy przy filmach, dopasowanie tekstów i przejścia między odtwarzaczem a pokazem. Nie wymagają konta Apple. Odtwarzanie na żywo i integrację z wygaszaczem trzeba sprawdzić na docelowym urządzeniu.

## Autorzy i podziękowania

Zachowujemy [podziękowania z oryginalnego AMTV](https://github.com/megarohas/apple-music-android-tv/blob/764ee1527677607aeeadb8ace1ca5454c00aa199/README.md#credits).

- **[megarohas](https://github.com/megarohas)** — autor [AMTV](https://github.com/megarohas/apple-music-android-tv), w tym interfejsu telewizyjnego, obsługi pilota i synchronizacji tekstów z Apple Music. © 2026 megarohas.
- **[JObersi10/apple-music-tv](https://github.com/JObersi10/apple-music-tv)** — według autora AMTV badania nad internetowym API Apple i pomysły na nawigację pilotem pomogły w pracach nad oryginałem. AMTV nie kopiowało kodu z tego projektu.
- **[NeoNathoon](https://github.com/NeoNathoon)** — francuskie tłumaczenie AMTV.
- **[Google Material Icons](https://github.com/google/material-design-icons)** — podstawa zestawu ikon AMTV, na licencji Apache 2.0.
- **[Apple MusicKit on the Web](https://developer.apple.com/musickit/)** — odtwarzacz i API, z których korzysta AMTV.

**Wersję PL przygotował Codex.** Zmiany obejmują polski interfejs, poprawki logowania i obsługi biblioteki, współpracę ze SkyFolio oraz dodatkowe wyszukiwanie tekstów w [LRCLIB](https://lrclib.net/). Projekt korzysta też z [AndroidX WebKit](https://developer.android.com/jetpack/androidx/releases/webkit).

## Kod i licencje

[AGENTS.md](AGENTS.md) opisuje strukturę projektu i sposób pracy z kodem. Obsługa odtwarzacza znajduje się w [tv_player.js](amtv/res/raw/tv_player.js), a współpraca ze SkyFolio w [SlidePlayback.java](amtv/src/pl/dom/amtv/SlidePlayback.java).

Zachowano [licencję MIT oryginalnego projektu](LICENSE), [informacje o autorach i zmianach](amtv/NOTICE) oraz [licencję Apache 2.0](amtv/Apache-2.0.txt) dla wymienionych komponentów. Repozytorium nie zawiera nagrań, katalogu tekstów piosenek ani zdjęć użytkowników. Licencje kodu nie przyznają praw do usług ani treści. Korzystanie z Apple Music podlega [warunkom Apple](https://www.apple.com/legal/internet-services/itunes/pl/terms.html).
