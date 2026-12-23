# AMTV PL dla Google TV

Polska adaptacja otwartoźródłowego projektu [AMTV 1.0.9](https://github.com/megarohas/apple-music-android-tv/tree/764ee1527677607aeeadb8ace1ca5454c00aa199). To niezależny klient. Wymaga internetu i aktywnej subskrypcji Apple Music. Interfejs Android TV obsługuje pilota, a muzykę odtwarza serwis music.apple.com w systemowym komponencie WebView. Telefon nie musi przesyłać dźwięku. W tej wersji nie przewidziano Lossless, Dolby Atmos ani pobierania muzyki offline.

Lokalna kopia źródeł **1.0.9-pl.9** odpowiadająca wersji sprawdzonej na telewizorze. Odtwarzacz otwiera stronę Apple Music i dodaje do niej własny interfejs. Kod w tym repozytorium nie obejmuje konta Apple, muzyki, tekstów utworów ani bibliotek zdjęć.

## Co zmienia wersja PL

| Funkcja | Gdzie jest kod |
| --- | --- |
| Obsługa pilota, logowanie i ustawienia | [MainActivity.java](amtv/src/pl/dom/amtv/MainActivity.java) oraz [tv_core.js](amtv/res/raw/tv_core.js) |
| Wyświetlanie tekstu zgodnie z pozycją nagrania | [tv_player.js](amtv/res/raw/tv_player.js) |
| Wyszukiwanie brakujących tekstów w LRCLIB | [LyricsLookup.java](amtv/src/pl/dom/amtv/LyricsLookup.java) |
| Uruchomienie pokazu i wykrycie powrotu | [Slides.java](amtv/src/pl/dom/amtv/Slides.java) oraz [SlidePlayback.java](amtv/src/pl/dom/amtv/SlidePlayback.java) |
| Napisy nad pokazem i reakcja na przycisk głośnika | [LyricOverlay.java](amtv/src/pl/dom/amtv/LyricOverlay.java) oraz [MovieSoundService.java](amtv/src/pl/dom/amtv/MovieSoundService.java) |

## Korzystanie z aplikacji

1. W menu aplikacji Google TV otwórz **AMTV PL** z ikoną nuty. Za pierwszym razem odczekaj kilkanaście sekund.
2. Kliknij **Zaloguj się**. Na stronie Apple wybierz pole strzałkami w górę lub w dół i naciśnij **OK**. Jeśli zamiast klawiatury widać komunikat o urządzeniu mobilnym, wybierz Gboard jako bieżącą klawiaturę w ustawieniach systemowych telewizora. Ta zmiana dotyczy wszystkich aplikacji.
3. Dokończ logowanie wyłącznie w oknie Apple. W razie potrzeby potwierdź tożsamość na zaufanym urządzeniu. Żaden klucz programisty Apple nie jest tu potrzebny.
4. Wybierz **Biblioteka** lub **Szukaj**. Przytrzymanie **OK** otwiera dodatkowe opcje. Po ukryciu przycisków odtwarzacza strzałki w lewo i w prawo przełączają utwory. Przy zaznaczonym pasku postępu przesuwają odtwarzanie o 10 sekund.
5. **Wstecz** wraca do poprzedniego widoku. Zwykłe wyjście z odtwarzacza wstrzymuje muzykę. Opcje języka, odświeżenia danych i wylogowania są pod ikoną koła zębatego.

## Tekst utworu obok okładki

Po rozpoczęciu odtwarzania albumu lub piosenki AMTV PL otwiera zakładkę **Teraz grane**. Teksty są domyślnie włączone. Aby je ukryć lub ponownie pokazać, wybierz ikonę tekstu po prawej stronie rzędu przycisków odtwarzania. Aplikacja zapamięta wybór. Jeśli chcesz widzieć tekst przez cały utwór, wyłącz **Po minucie** pod paskiem postępu.

AMTV PL w pierwszej kolejności pobiera tekst z Apple Music. AMTV PL używa czasów słów lub całych wersów dostępnych dla danego nagrania. Po pauzie, przewinięciu i powrocie do odtwarzacza podświetlenie uwzględnia bieżącą pozycję. Jeśli Apple nie udostępnia synchronizacji, aplikacja szuka tego nagrania w [LRCLIB](https://lrclib.net/docs). Wysyła tytuł, wykonawcę, nazwę albumu (jeśli jest dostępna) i czas trwania. Połączenie jest niezależne od logowania do Apple. Serwis widzi adres IP połączenia. Możesz to wyłączyć w **Ustawienia → Szukaj brakujących tekstów w LRCLIB**. W tej wersji opcja jest domyślnie włączona.

Czasy z LRCLIB dotyczą całych wersów. Zależnie od wydania mogą się nieco różnić. Jeśli dopasowano wyłącznie tekst bez synchronizacji, możesz czytać go obok okładki i przewijać strzałkami **↑ ↓** po ukryciu przycisków. Naciśnij **OK**, by ponownie pokazać przyciski. Gdy nie ma dopasowania, zobaczysz komunikat i kolejne utwory z kolejki, o ile są dostępne.

## Pokaz zdjęć w SkyFolio

Wersja 1.0.9-pl.9 obsługuje SkyFolio ustawione jako wygaszacz na telewizorach Sony BRAVIA z Google TV. Aplikacja używa bieżącego pokazu SkyFolio. Nie potrzebuje dostępu do plików ani do konta OneDrive. Ustawienia wygaszacza dla reszty telewizora pozostają bez zmian.

- **Włączanie i wyłączanie** — w zakładce **Teraz grane** wybierz **Po minucie** obok przycisku **Pokaz zdjęć** albo wejdź w **Ustawienia → Automatyczny pokaz zdjęć**. Przy ukrytych kontrolkach naciśnij **↓ ↓ → OK**. Szary przełącznik oznacza wyłączenie. AMTV PL pamięta ten wybór po ponownym uruchomieniu. Pokaz nadal można włączyć ręcznie.
- **Automatycznie** — przy włączonej opcji **Po minucie** (ustawienie domyślne) odłóż pilot na 60 sekund podczas słuchania muzyki. Każde naciśnięcie klawisza obsługiwane przez AMTV PL rozpoczyna odliczanie od nowa. Przy pauzie, logowaniu i poza aplikacją automatyczny start jest wstrzymany.
- **Od razu** — w zakładce **Teraz grane** zaznacz **Pokaz zdjęć** pod paskiem postępu i naciśnij **OK**. Gdy przyciski są ukryte albo zaznaczony jest przycisk odtwarzania, użyj **↓ ↓ OK**.
- **Tekst podczas pokazu zdjęć** — ten przełącznik w **Ustawieniach** działa niezależnie od ikony tekstu obok okładki. Podczas pokazu uruchomionego przez AMTV PL w trakcie muzyki u dołu widać aktualny wers i zapowiedź kolejnego. Przy dostępnych czasach słów podkreślenie przesuwa się pod śpiewanym słowem. Gdy brakuje synchronizacji, w przerwie między wersami lub przy pauzie napisy znikają.
- **Powrót** — w trakcie pokazu naciśnij **Wstecz**. Muzyka gra dalej. Jeżeli opcja **Po minucie** jest włączona, zdjęcia wrócą po kolejnej minucie bezczynności. Żeby przerwać słuchanie, wróć do AMTV PL i naciśnij pauzę.

### Dźwięk filmu w pokazie

Wyciszone filmy mogą być wyświetlane z muzyką Apple Music. Przy włączonej usłudze **AMTV PL · Dźwięk filmów SkyFolio** w ustawieniach ułatwień dostępu Google TV aplikacja rozpoznaje przycisk głośnika opisany przez SkyFolio. Kliknięcie włączające dźwięk filmu wstrzymuje muzykę i ukrywa tekst. Kolejne wyciszenie lub powrót do zdjęć wznawia utwór od miejsca pauzy. Aplikacja wznawia tylko utwór, który sama zatrzymała w danym pokazie.

Usługa jest ograniczona do pakietu SkyFolio. Podczas filmu odbiera zdarzenia zaznaczenia i kliknięcia kontrolki. Nie filtruje klawiszy, nie ma uprawnień do odczytu zawartości okien ani do wykonywania gestów. Nie nagrywa dźwięku. Wykrywanie wymaga, aby SkyFolio przekazało rozpoznawalny opis przycisku głośnika. Zmiana systemowej głośności telewizora nie steruje pauzą. Usługę można wyłączyć w ułatwieniach dostępu niezależnie od napisów.

SkyFolio samodzielnie wybiera zdjęcia i czas wyświetlania. Warto wybrać album z samymi zdjęciami i wyłączyć własny podkład muzyczny SkyFolio, bo materiały z dźwiękiem mogą przerwać muzykę. Przycisk otwiera systemowy wygaszacz, o ile włączono SkyFolio. Na innych modelach telewizorów ten sposób uruchamiania może być niedostępny.

Wersja internetowa Apple może się zmieniać niezależnie od aplikacji. Jeśli zmiany wpłyną na odtwarzanie lub logowanie, klient może wymagać aktualizacji. Dla dużych bibliotek klient wyświetla do 100 pozycji danej kategorii oraz do 500 utworów na liście odtwarzania.

## Prywatność i usuwanie

AMTV PL korzysta z internetu. Napisy podczas pokazu wymagają zezwolenia Androida na wyświetlanie nad innymi aplikacjami. Do rozpoznania, czy na ekranie jest nadal pokaz SkyFolio, potrzebny jest również dostęp do statystyk użycia aplikacji. Android przyznaje w ten sposób szerszy dostęp. AMTV PL sprawdza lokalnie zmiany aktywnego ekranu podczas własnego pokazu, aby ukryć napisy po wyjściu. Pilot pozostaje do dyspozycji SkyFolio. Nie zapisuje i nie przesyła historii użycia aplikacji. Samodzielne otwarcie SkyFolio nie włącza muzyki. Obie zgody można cofnąć w ustawieniach specjalnego dostępu aplikacji w Google TV.

Aplikacja nie używa zewnętrznego serwera logowania programisty. WebView przechowuje sesję Apple i lokalne dane aplikacji. Jeśli po udanym logowaniu sesja została tylko w oknie autoryzacji, aplikacja udostępnia ją odtwarzaczowi w tej samej przeglądarce na TV, w obrębie music.apple.com. Stosuje przy tym zabezpieczenia i termin ważności z przeglądarki. Nie przenosi sesji na inne urządzenia. Debugowanie WebView oraz kopia zapasowa aplikacji są wyłączone. Zrzuty ekranu są zablokowane. Diagnostyka wersji testowej rejestruje w lokalnym dzienniku Androida m.in. stan odtwarzacza, nazwy hostów Apple oraz kody błędów. Nie rejestruje wpisywanych wartości.

Na wspólnym telewizorze z biblioteki mogą korzystać inne osoby. Aby odłączyć konto, wybierz **Ustawienia → Wyloguj się z konta Apple**. Jeśli przed usunięciem aplikacji chcesz usunąć wszystkie dane lokalne, wejdź w **Ustawienia Google TV → Aplikacje → AMTV PL → Wyczyść dane**. W tym samym menu możesz odinstalować aplikację.

## Aktualizacja

Przed instalacją aktualizacji przejdź do ekranu głównego Google TV. Zamknięcie działającej aplikacji w trakcie aktualizacji może przywrócić ostatnio wybrane wejście HDMI i wybudzić podłączone urządzenie przez HDMI-CEC.

## Informacje dla programisty

Pakiet to `pl.dom.amtv`. W repozytorium znajdziesz źródła i skrypt kompilacji w katalogu `amtv`, a testy z symulacją MusicKit w katalogu `test`. Klucz podpisujący i hasło znajdują się poza repozytorium. Podpis musi pozostać ten sam w kolejnych aktualizacjach Androida. Kompilacja z nowym kluczem wymaga osobnego identyfikatora pakietu albo odinstalowania dotychczasowej aplikacji i ponownego logowania.

Do zbudowania własnego APK są potrzebne JDK 17, Android SDK Platform 36, Build Tools 36.0.0, Bash, curl, unzip, zip i shasum. Skrypt pobiera AndroidX WebKit z repozytorium Google i sprawdza jego sumę SHA-256. Ustaw `JAVA_HOME` i `ANDROID_HOME` zgodnie z lokalną instalacją. `KEYSTORE` oraz `KEY_PASSWORD_FILE` powinny wskazywać pełne ścieżki do prywatnego magazynu PKCS12 z aliasem `amtvpl` i osobnego pliku z jego hasłem. Oba pliki przechowuj poza katalogiem źródeł.

```sh
bash amtv/build-pl.sh
cd test
npm ci --ignore-scripts
node remote.cjs
node lyrics.cjs
node popup.cjs
bash session.sh
```

Skrypt zapisuje podpisaną aplikację w `amtv/build/AMTV-PL.apk` i sprawdza podpis. Testy wykonano z Node.js 24 i jsdom. Obejmują lokalizację, działanie pilota, powrót po anulowaniu logowania, bibliotekę, ustawienia, wyszukiwanie i usuwanie pamięci podręcznej. Test sesji sprawdza na sztucznych danych dopuszczalne domeny, ścieżkę, wymóg HTTPS i zachowanie atrybutów sesji. Test pokazu używa symulowanego zegara i odtwarza m.in. przejście z wygaszacza do galerii SkyFolio, anulowanie, pauzę i powrót do AMTV. Testy lokalne nie używają konta Apple ani nie potwierdzają działania transmisji muzycznej.

## Pochodzenie kodu i licencje

Kod bazowy pochodzi z [AMTV 1.0.9 autorstwa megarohas](https://github.com/megarohas/apple-music-android-tv/tree/764ee1527677607aeeadb8ace1ca5454c00aa199). Zachowano oryginalną [licencję MIT](LICENSE), [informacje o autorach i modyfikacjach](amtv/NOTICE) oraz [Apache License 2.0](amtv/Apache-2.0.txt) dla komponentów wymienionych w NOTICE.

Projekt jest niezależny od Apple. Licencje komponentów nie przyznają praw do usług Apple, nagrań, okładek ani tekstów piosenek. Przed ewentualnym rozpowszechnianiem potrzebna jest osobna ocena zasad korzystania z tych usług i treści, w szczególności [warunków Apple Media Services dla Polski](https://www.apple.com/legal/internet-services/itunes/pl/terms.html).
