# Platforma e-learningowa (Android)

Aplikacja do nauki z kursów tekstowych, PDF i wideo. Po zalogowaniu użytkownik może pobrać materiały na urządzenie, rozwiązywać quizy i śledzić własne postępy.

**Autor:** [imię i nazwisko] · **Przedmiot:** Zaawansowane programowanie na platformę Android · **Rok:** 2026

## Funkcje względem wymagań

| Wymaganie | Realizacja |
|---|---|
| Rejestracja i profil | Rejestracja i logowanie e-mailem i hasłem przez Firebase Auth, zachowanie sesji, edycja imienia, wylogowanie. Profil pokazuje też liczbę i rozmiar pobranych plików. |
| Kursy i materiały | Wyszukiwanie kursów, filtr kategorii, lekcje TEXT, PDF i wideo. Aplikacja czyta katalog z Room. Sprawdza wersję w Firestore przy starcie z aktywną sesją, po zalogowaniu oraz po wybraniu „Odśwież katalog”. WorkManager planuje synchronizację w tle co 6 godzin przy dostępie do sieci. |
| Quizy z automatycznym ocenianiem | Wynik procentowy, próg zaliczenia określony dla quizu i przegląd odpowiedzi. Brak odpowiedzi liczy się jako błąd. |
| Wyniki i postępy | „Moje postępy” pokazują historię prób od najnowszej, najlepszy wynik quizu i postęp kursu. Na postęp składają się oznaczone materiały oraz zaliczone quizy. Wyniki są zapisywane w Room i wysyłane do Firestore. |
| Materiały offline | Tekst i quizy są dostępne lokalnie. PDF i wideo można pobrać osobno lub zbiorczo przyciskiem „Pobierz materiały kursu”. Ekran „Pobrane” pokazuje pliki i zajęte miejsce, pozwala je usuwać i ograniczyć pobieranie do sieci bez limitu transferu (np. Wi-Fi). Baner sygnalizuje brak sieci. |
| Powiadomienia o nowych materiałach | Synchronizacja w tle grupuje nowe materiały według kursu. Pierwsza zastosowana wersja katalogu na urządzeniu nie wywołuje powiadomienia. Osobno aplikacja obsługuje wiadomości FCM z konsoli na temat `new_materials`. Dotknięcie powiadomienia z poprawnym `courseId` otwiera istniejący kurs, także po przejściu przez logowanie. |

## Technologie

Kotlin, Jetpack Compose i Material 3, Navigation Compose, ViewModel, StateFlow i korutyny. Room przechowuje dane lokalne, WorkManager zleca pobrania i synchronizację katalogu. Aplikacja korzysta z Firebase Authentication, Cloud Firestore i Firebase Cloud Messaging.

## Architektura

Zależności tworzy ręcznie `AppContainer`. Ekrany obserwują stan z ViewModeli. Repozytoria udostępniają dane, a kod domenowy odpowiada m.in. za ocenę quizów, postęp i decyzje przy scalaniu katalogu.

```mermaid
flowchart TD
  subgraph UI["UI (Compose)"]
    S[Ekrany bezstanowe]
    VM[ViewModele]
  end
  subgraph DOM["domain (czysty Kotlin)"]
    QS[QuizScorer]
    PC[ProgressCalculator]
    AV[AuthValidator]
    CM[CatalogValidator / CatalogMerger]
    DP[DownloadPolicy]
  end
  subgraph DATA["Dane"]
    R[Repozytoria]
    DB[(Room)]
    FA[Firebase Auth]
    FS[(Firestore: wyniki + katalog)]
    FILES[Pliki materiałów]
  end
  S --> VM --> R
  VM --> QS
  VM --> PC
  VM --> AV
  R --> DB
  R --> FA
  R --> FS
  subgraph BG["Praca w tle (WorkManager)"]
    CW[CatalogSyncWorker, co 6 h]
    DW[DownloadWorker]
  end
  CW --> CS[CatalogSyncer]
  CS --> FS
  CS --> CM
  CS --> CA[CatalogApplier]
  CA --> DB
  CA --> FILES
  CW -->|nowe materiały| N[NotificationHelper]
  DW --> DP
  DW --> FILES
  DW --> DB
  FCM[FCM: AppMessagingService] --> N
  N -->|deep link courseId| S
  NET[NetworkMonitor] --> VM
```

W `app/src/main/java/com/example/elearning/` znajdują się pakiety:

| Pakiet | Odpowiedzialność |
|---|---|
| `ui/` | Ekrany, nawigacja, ViewModele i motyw |
| `domain/` | Modele, walidacja, ocenianie, obliczanie postępów i reguły pobierania |
| `data/` | Repozytoria, Room, dostęp do Firebase, sieci i plików |
| `worker/` | Praca w tle przy pobieraniu plików i odświeżaniu katalogu |
| `notifications/` | Kanał powiadomień, obsługa wiadomości FCM i subskrypcja tematu |

W `docs/` znajdują się [format i publikacja katalogu](docs/firestore-catalog.md), [przypadki testowe reguł Firestore](docs/firestore-rules-tests.md) oraz [historyczny audyt MVP](docs/audyt-mvp.md).

## Model danych

W Room kurs ma materiały i quizy, a quiz ma pytania. Rekord materiału zawiera stan pobrania i lokalną ścieżkę. Tabela `completed_materials` zapamiętuje ukończenie dla pary użytkownik–materiał. Tabela `quiz_results` przechowuje próby z identyfikatorem użytkownika i quizu, wynikiem oraz czasem zakończenia.

[tu wstaw diagram ERD]

W Firestore katalog tworzą kolekcje `courses`, `materials`, `quizzes` i `questions`. Pole `version` dokumentu `catalog/meta` wskazuje opublikowaną wersję. Synchronizacja zachowuje lokalną kopię dokumentu odrzuconego przy mapowaniu lub walidacji. Błędny kurs zachowuje również swoje lokalne materiały, quizy i pytania. Poprawkę dokumentu opublikuj razem ze zwiększeniem wersji. Wyniki prób trafiają osobno do `users/{uid}/quizResults/{quizId}_{completedAt}`.

## Uruchomienie

Otwórz projekt w Android Studio. Konfiguracja wskazuje JDK **21** dla demona Gradle, poziom źródeł i kodu wynikowego Java **11**, Gradle Wrapper **9.3.1**, AGP **9.1.1** i wersję **2.1.10** w katalogu wersji Kotlin dla wtyczki Compose. Zainstaluj Android SDK **37** (`compileSdk` i `targetSdk`). Do uruchomienia potrzebujesz Androida **8.0 / API 26** lub nowszego, a do demonstracji FCM urządzenia z usługami Google Play lub emulatora z obrazem Google Play.

Wybierz jedną z dwóch konfiguracji Firebase:

1. **Dostarczony projekt.** Skopiuj otrzymany osobno plik `google-services.json` do `app/google-services.json`. Git ignoruje tę ścieżkę. Konto i uprawnienia administratora katalogu dotyczą projektu wskazanego przez ten plik.
2. **Własny projekt.** W konsoli Firebase dodaj aplikację Android z dokładnym `applicationId` równym `com.example.platformaELearningowa`. Pobierz plik konfiguracyjny do `app/google-services.json`. Włącz **Authentication → Email/Password**, utwórz bazę **Cloud Firestore w trybie Native** i zarejestruj konto administratora przez Authentication lub aplikację. Najpierw utwórz dokument `admins/<uid>` zgodnie z [instrukcją](docs/firestore-catalog.md#administratorzy), a dopiero potem opublikuj [firestore.rules](firestore.rules) i sprawdź dostęp administratora oraz zwykłego użytkownika w [Rules Playground](docs/firestore-rules-tests.md).

Wybierz wariant **debug**, uruchom moduł **app**, zarejestruj się lub zaloguj. Bez konfiguracji Firebase projekt nie przygotuje działającej aplikacji. Publikacja zdalnego katalogu jest opcjonalna. Po zalogowaniu można korzystać z lokalnych kursów startowych „Podstawy Kotlina” i „Wprowadzenie do Androida”.

**Narzędzia debug.** W profilu administrator może wgrać katalog startowy do Firestore i dodać przykładowy materiał. Dostęp do zapisu sprawdzają reguły Firestore. W tej samej wersji można zlecić „Synchronizuj katalog w tle teraz”, skopiować token FCM i wysłać lokalne powiadomienie testowe. Wariant release nie udostępnia tych kontrolek.

## Testy

```bash
./gradlew test                       # JVM: m.in. ocenianie, postępy, scalanie katalogu, pobieranie
./gradlew assembleDebugAndroidTest   # kompilacja testów instrumentowanych
./gradlew connectedDebugAndroidTest  # DAO Room i UI Compose na urządzeniu lub emulatorze
./gradlew lintDebug                  # analiza statyczna wariantu debug
```

## Scenariusze demonstracji

**Quiz i postępy**

1. Zaloguj się, otwórz „Podstawy Kotlina” i oznacz materiał „Zmienne” jako ukończony.
2. Rozwiąż quiz „Sprawdź podstawy Kotlina”. Na ekranie wyniku sprawdź procent, zaliczenie i przegląd odpowiedzi.
3. Z listy kursów przejdź do „Moje postępy”. Sprawdź ukończony materiał, wynik quizu i nową pozycję w historii prób.

**Pobrany PDF bez sieci**

1. W kursie „Wprowadzenie do Androida” otwórz „Przykładowy dokument”, wybierz „Pobierz na urządzenie” i poczekaj na zakończenie pobierania.
2. Włącz tryb samolotowy i wyłącz Wi-Fi. Sprawdź baner braku sieci i otwórz pobrany dokument w czytniku PDF na urządzeniu.
3. Wróć do aplikacji i przywróć sieć. Baner znika, a plik pozostaje na liście „Pobrane” dostępnej z profilu.

**Lokalne powiadomienie po zmianie katalogu (debug)**

1. Zaloguj się jako administrator i włącz powiadomienia aplikacji. Na Androidzie 13+ udziel zgody. W profilu wgraj katalog startowy, a na liście kursów wybierz „Odśwież katalog”, aby urządzenie zapisało wersję początkową.
2. W profilu wybierz „Admin: dodaj przykładowy materiał”. Po potwierdzeniu wybierz od razu „Synchronizuj katalog w tle teraz”. Ręczne odświeżenie listy w międzyczasie mogłoby zastosować nową wersję przed workerem.
3. Poczekaj na powiadomienie i dotknij go. Sprawdź nowy materiał w otwartym kursie.

**FCM z konsoli**

1. Zaloguj się na urządzeniu z włączonymi powiadomieniami. Aplikacja subskrybuje temat `new_materials`.
2. W Firebase Messaging utwórz wiadomość typu **Notification message** z tytułem i treścią. Jako cel podaj temat `new_materials`. W **Custom data** dodaj klucz `courseId` z ID istniejącego kursu, np. `kotlin` dla katalogu startowego.
3. Wyślij wiadomość i dotknij powiadomienia. Sprawdź, czy otwiera wskazany kurs. Jeśli aplikacja wymaga logowania, dokończ je, aby przejść do kursu.

## Bezpieczeństwo i prywatność

- Manifest wyłącza backup aplikacji (`android:allowBackup="false"`). Pobrane pliki trafiają do prywatnego katalogu `files/materials/`. Zewnętrzny czytnik otrzymuje URI z nieeksportowanego `FileProvider` i czasowe uprawnienie do odczytu.
- Adres PDF lub wideo musi używać HTTPS i zawierać host. Limit pobrania wynosi 100 MiB na plik, z rezerwą 20 MiB wolnego miejsca.
- Reguły Firestore dopuszczają odczyt katalogu po zalogowaniu, zapis katalogu przez administratora oraz odczyt i zapis wyników przez ich właściciela. Reguły sprawdzają pola i zakresy wartości.
- Prywatne klucze podpisujące i konfigurację Firebase przechowuj poza repozytorium. Git ignoruje `/keystore/`, `*.jks`, `*.keystore` i `app/google-services.json`.

## Znane ograniczenia

- Po zabiciu procesu niedokończony quiz zaczyna się od początku.
- Room v1 nie przechowuje pola `order`. Pytania są czytane według ID. Dla materiałów kursu zapytanie nie określa `ORDER BY`, więc ekran nie gwarantuje kolejności według ID. Raz użytego ID treści nie przydzielaj ponownie po jej usunięciu.
- Ukończenia materiałów pozostają lokalne. Wyniki quizów są wysyłane do chmury, bez odtwarzania historii na nowym urządzeniu. Stanowią ewidencję użytkownika. Sam zapis wyniku nie potwierdza uzyskania oceny.
- Baza używa `fallbackToDestructiveMigration()`. Zmiana wersji schematu wymaga jawnej migracji, aby zachować dane lokalne.
- Wysyłka FCM odbywa się ręcznie z konsoli. Wiadomość kieruje do kursu, a nowe treści pojawiają się po synchronizacji katalogu.
- Wariant release ma wyłączoną minifikację i nie skonfigurowano dla niego podpisu wydania.

## Zrzuty ekranu

[logowanie] [lista kursów] [kurs] [quiz] [wynik] [postępy] [tryb offline] [powiadomienie]
