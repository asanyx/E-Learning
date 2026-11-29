# Platforma e-learningowa (Android)

Aplikacja mobilna na Androida: kursy z materiałami, quizy z automatycznym
ocenianiem, zapis wyników i postępów, praca offline oraz powiadomienia o
nowych materiałach.

**Autor:** [imię i nazwisko] · **Przedmiot:** Zaawansowane programowanie na
platformę Android · **Rok:** 2026

## Funkcje (a wymagania z zadania)

| Wymaganie | Realizacja |
|---|---|
| Rejestracja użytkowników i profile | Firebase Auth (e-mail/hasło), walidacja pól, ekran profilu, edycja imienia, auto-login, wylogowanie |
| Przeglądanie kursów i materiałów | Lista kursów z wyszukiwaniem i filtrem kategorii, szczegóły kursu, materiały TEXT/PDF/wideo |
| Quizy z automatycznym ocenianiem | `QuizScorer` (próg zaliczenia, brak odpowiedzi = błąd), ekran wyniku z przeglądem odpowiedzi |
| Zapisywanie wyników i postępów | Room (wyniki, ukończone materiały), `ProgressCalculator`, ekran „Moje postępy", synchronizacja wyników do Firestore |
| Materiały offline | Pobieranie PDF/wideo przez WorkManager, odczyt z pamięci aplikacji, baner braku sieci, quizy i TEXT działają bez internetu |
| Powiadomienia o nowych materiałach | FCM (temat `new_materials`), kanał powiadomień, zgoda na Androidzie 13+, otwarcie kursu również po zalogowaniu lub rejestracji |

## Technologie

Kotlin · Jetpack Compose (Material 3) · Navigation Compose · MVVM + Repository ·
StateFlow/korutyny · Room · WorkManager · Firebase (Auth, Firestore, Cloud
Messaging) · JUnit4 + testy Compose. minSdk 26.

## Architektura

Warstwy: **UI** (ekrany bezstanowe + ViewModele) → **Repozytoria** → **Room /
Firebase / pliki**. Logika biznesowa (ocenianie, postęp, walidacja, polityka
pobierania) jest w pakiecie `domain` bez zależności od Androida i ma testy
jednostkowe. Zależności tworzy `AppContainer` (bez Hilt).

[tu wstaw diagram architektury]

## Model danych (Room)

[tu wstaw diagram ERD]

Firestore: `users/{uid}/quizResults/{quizId}_{completedAt}` (tylko właściciel,
reguły w `firestore.rules`).

## Uruchomienie

1. Wymagania: Android Studio, JDK zgodne z projektem, emulator z **Google Play**
   (potrzebny do FCM) lub urządzenie.
2. Utwórz projekt w Firebase, dodaj aplikację Android o pakiecie
   `com.example.platformaELearningowa` i pobierz `google-services.json`
   do katalogu `app/` (plik jest w `.gitignore`).
3. W konsoli włącz **Authentication → Email/Password** i utwórz bazę
   **Firestore** (Native). Wklej reguły z `firestore.rules`.
4. Uruchom aplikację (**Run 'app'**). Dane startowe (2 kursy, materiały,
   quiz) dodają się przy pierwszym uruchomieniu.

## Testy

```bash
./gradlew test                      # testy jednostkowe (JVM)
./gradlew connectedDebugAndroidTest # testy DAO i UI (wymaga emulatora)
```

## Bezpieczeństwo i prywatność

- Reguły Firestore: dostęp tylko do własnych wyników, walidacja pól.
- Manifest zezwala na kopie zapasowe (`allowBackup=true`). Reguły backupu wykluczają prywatny katalog pobranych materiałów (`files/materials/`) z pełnej kopii, kopii chmurowej i transferu między urządzeniami.
- Zewnętrzne adresy otwierane tylko przez HTTPS, limit rozmiaru i walidacja
  pobieranych plików.
- Brak haseł i kluczy w repozytorium.

## Sprawdzenie powiadomień

- **Powiadomienie lokalne (debug).** Przycisk w profilu tworzy na urządzeniu powiadomienie dla pierwszego kursu. Pozwala sprawdzić kanał, zgodę i przejście do szczegółów.
- **FCM z konsoli.** Wyślij wiadomość na temat `new_materials` z dodatkowym polem danych `courseId`, np. `kotlin`. Zalogowana aplikacja subskrybuje ten temat. Test obejmuje dostarczenie przez Firebase.

## Znane ograniczenia

- Katalog pochodzi z lokalnego seeda Room. Wiadomość FCM nie dodaje kursu ani materiału do katalogu.
- Oznaczenia ukończenia materiałów pozostają w Room i nie synchronizują się do chmury.

- Tryb offline obejmuje materiały PDF/wideo pobrane wcześniej; wyniki z Firestore
  nie są pobierane na nowe urządzenie (tylko wysyłane).
- Quiz przerwany zabiciem procesu zaczyna się od początku.
- Powiadomienia wysyłane ręcznie z konsoli Firebase (brak własnego serwera).
- Kolizja identyfikatora wyniku możliwa tylko przy tym samym quizie i tej samej
  milisekundzie na dwóch urządzeniach tego samego użytkownika.
- Wersja release bez minifikacji (R8) [zmień, jeśli włączysz].

## Zrzuty ekranu

[logowanie] [lista kursów] [kurs] [quiz] [wynik] [postępy] [tryb offline] [powiadomienie]