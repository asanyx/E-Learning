# Katalog Firestore

Katalog składa się z dokumentu wersji i czterech kolekcji najwyższego poziomu. Identyfikator pochodzi ze ścieżki dokumentu. Wszystkie wymienione pola są wymagane. Dodatkowe pola powodują odrzucenie zapisu przez reguły.

| Ścieżka | Przykładowy dokument |
|---|---|
| `catalog/meta` | `{"version":1}` |
| `courses/kotlin` | `{"title":"Podstawy Kotlina","description":"Pierwsza lekcja","category":"Programowanie"}` |
| `materials/zmienne` | `{"courseId":"kotlin","title":"Zmienne","type":"TEXT","contentUrl":"val deklaruje wartość tylko do odczytu.","order":1}` |
| `materials/skrypt` | `{"courseId":"kotlin","title":"Skrypt","type":"PDF","contentUrl":"https://example.org/skrypt.pdf","order":2}` |
| `quizzes/test` | `{"courseId":"kotlin","title":"Sprawdź wiedzę","passThresholdPercent":60}` |
| `questions/p1` | `{"quizId":"test","text":"Które słowo deklaruje funkcję?","options":["val","fun"],"correctIndex":1,"order":1}` |

## Walidacja

- Identyfikatory dokumentów katalogowych i odwołania muszą pasować do `^[A-Za-z0-9_-]{1,64}$`. Materiał i quiz wskazują istniejący, poprawny kurs, a pytanie wskazuje poprawny quiz. Klient sprawdza te powiązania po odczycie wszystkich czterech kolekcji.
- Tytuł, opis, kategoria, treść pytania, typ i contentUrl są ciągami znaków. Klient wymaga niepustych tytułów, treści i opcji. TEXT przechowuje treść w contentUrl. PDF i VIDEO wymagają adresu HTTPS z hostem.
- W konsoli wybierz typ Integer dla liczb. Wersja jest nieujemna. Próg mieści się w 0–100, lista opcji zawiera 2–8 napisów, a correctIndex jest indeksem od zera. Order jest 32-bitową liczbą całkowitą. Materiały i pytania w oczyszczonym katalogu są sortowane rosnąco po order, potem po ID. Room v1 nie ma kolumny order, więc sama zmiana pozycji nie aktualizuje rekordu w bazie.
- Limit wynosi 500 dokumentów na kolekcję. Odczyt prosi o maksymalnie 501, aby wykryć uciętą kolekcję. Przekroczenie limitu, błąd sieci, brak metadanych lub zmiana wersji w czasie pobierania uniemożliwiają zastosowanie częściowego odczytu. Odczyt katalogu wymaga odpowiedzi serwera.
- Walidator raportuje kolekcję, ID i powód odrzucenia. Do logu trafia wyłącznie liczba pominiętych dokumentów. Identyfikatory dokumentów pominiętych przy mapowaniu lub odrzuconych przez walidator nadal potwierdzają obecność dokumentu w danej kolekcji. Aplikacja zachowuje jego lokalną wersję wraz ze stanem pobrania. Jeśli kurs jest niepoprawny, zachowuje również jego lokalne materiały, quizy i pytania. Gdy dokument dziecka nadal istnieje, lecz jego zdalny rodzic zniknął, aplikacja zachowuje lokalnych przodków potrzebnych temu dziecku ze względu na kaskadowe usuwanie w Room. Ponad połowa odrzuceń, licząc również błędy mapowania, blokuje zapis. Brak poprawnych kursów również blokuje zapis.

## Administratorzy

1. W Firebase Console otwórz **Authentication → Users** i skopiuj UID konta.
2. W **Firestore Database → Data** utwórz w kolekcji `admins` dokument o ID równym temu UID. Dodaj pole tekstowe `role` o wartości `admin`. O uprawnieniach decyduje istnienie dokumentu.
3. Przy wdrożeniu **najpierw utwórz dokument `admins/<uid>`, dopiero potem opublikuj nowe reguły**.
4. Aby odebrać uprawnienia, usuń dokument. Aplikacja odświeża widoczność narzędzi po ponownym zalogowaniu lub uruchomieniu procesu.

## Uprawnienia i publikacja wersji

Zalogowani mogą czytać katalog. Tylko użytkownik z dokumentem `admins/<uid>` może tworzyć, zmieniać i usuwać dokumenty katalogowe. Reguły wyników quizów pozostają ograniczone do właściciela.

Przy pierwszej publikacji ustaw version na 1. Każdą kolejną zmianę kursów, materiałów, quizów lub pytań, również usunięcie, publikuj atomowo z kolejną, większą wersją w catalog/meta. Po udanym zastosowaniu zmian aplikacja zapisuje wersję również wtedy, gdy pominęła część dokumentów. Poprawkę takiego dokumentu opublikuj razem ze zwiększeniem `catalog/meta.version`, aby zwykła synchronizacja pobrała ją ponownie. Czytnik sprawdza wersję przed i po odczycie czterech kolekcji. Rozłożenie jednej publikacji na niezależne zapisy w konsoli może odsłonić stan pośredni z tą samą wersją. Przykłady pojedynczych dokumentów służą do symulacji reguł.

## Zastosowanie lokalne

CatalogApplier.readLocal() odczytuje spójny stan Room. CatalogMerger.diff() porównuje go z oczyszczonym snapshotem. Wywołujący powinien stosować różnice kolejno i obliczać je ponownie po zmianie lokalnego katalogu. CatalogApplier.apply() zapisuje rodziców i dzieci oraz usuwa rekordy partiami w jednej transakcji. Zmiana URL lub typu czyści stan pobrania. Po zatwierdzeniu transakcji downloader usuwa osierocone pliki na podstawie bieżących ścieżek z Room. W razie błędu sprzątania transakcja jest już zatwierdzona i sprzątanie można ponowić. B1a udostępnia te operacje bez automatycznej synchronizacji.

## Narzędzia administratora (debug)

1. Wykonaj kroki z sekcji „Administratorzy”. Zaloguj się na to konto w aplikacji debug.
2. W profilu wybierz „Admin: wgraj katalog startowy do Firestore”. Operacja zapisuje dokumenty z SeedData pod stałymi ID i zwiększa wersję w ostatniej partii. Pozostałe dokumenty katalogu zostają zachowane. Obecny seed wraz z wersją mieści się w jednej atomowej partii.
3. Wybierz „Admin: dodaj przykładowy materiał”. Pierwszy kurs według ID otrzyma nową lekcję TEXT za ostatnią pozycją tego kursu. Dokument i nowa wersja są zatwierdzane razem. Jeśli inny administrator opublikuje zmianę w trakcie przygotowania lekcji, ponów operację.
4. Po komunikacie „Gotowe” wróć do listy kursów i wybierz „Odśwież katalog”. Pierwsze odświeżenie po publikacji pokaże liczbę materiałów wcześniej nieobecnych na urządzeniu. Ponowne odświeżenie tej samej wersji pokaże „Katalog jest aktualny”.

Aplikacja sprawdza wersję także po uruchomieniu z aktywną sesją i po zalogowaniu. Lokalny seed jest dostępny offline. Numer ostatniej zastosowanej wersji jest wspólny dla kont na urządzeniu. Przyciski publikacji są dostępne tylko w wersji debug, a uprawnienia do zapisu sprawdzają reguły Firestore.

## Trwałość identyfikatorów i wyników

Identyfikatory treści są trwałe. Po usunięciu kursu, materiału, quizu lub pytania nadaj nowej treści nowy identyfikator. Kolejność treści planuj w identyfikatorach materiałów i pytań (np. `m01`, `m02`). Room v1 nie zapisuje pola `order`. Aplikacja odczytuje pytania według ID. Zapytanie o materiały kursu nie zawiera `ORDER BY`, więc ich wyświetlanie według ID nie jest gwarantowane. Wyniki quizów stanowią ewidencję użytkownika. Sam zapis wyniku nie jest dowodem uzyskania oceny.

## Panel administratora

W profilu osoby z uprawnieniami administratora znajduje się „Panel administratora”. Pokazuje kursy z Room. Można utworzyć kurs, zmienić jego tytuł, opis i kategorię, a po zapisaniu dodawać, edytować i usuwać materiały. Materiał tekstowy zawiera treść lekcji, a PDF i wideo wymagają adresu HTTPS.

Każda partia Firestore mieści do 399 operacji na dokumentach katalogu. Ostatnią operacją jest atomowe zwiększenie `catalog/meta.version` o jeden. Po zatwierdzeniu wszystkich partii aplikacja wymusza synchronizację Room. Jeśli odświeżenie się nie powiedzie, panel informuje o zapisaniu zmian na serwerze. Istniejące zabezpieczenie synchronizacji odrzuca pusty katalog, więc usunięcie ostatniego kursu może pozostawić lokalną kopię do czasu opublikowania kolejnego kursu.

Panel sortuje lokalną listę materiałów po ID i numeruje pozycje od 1. Room v1 nie przechowuje pola `order`. Przy zapisie panel odczytuje identyfikatory materiałów kursu z Room oraz wartości `order` z serwera. Nowy materiał dostaje maksimum powiększone o jeden (1 dla pustego kursu). Dla materiału obecnego wyłącznie w Room używana jest jego lokalna pozycja. Przy edycji istniejącego dokumentu zachowywane jest jego zdalne `order`.

Po potwierdzeniu usunięcia kursu aplikacja odczytuje materiały i quizy tego kursu oraz osobno pytania każdego quizu. Usuwa pytania przed quizami, a kurs na końcu. Duże usunięcie publikuje stan pośredni po każdej partii. Po błędzie można ponowić usunięcie pozostałych dokumentów. Zapytania i kolejne partie nie tworzą wspólnej transakcji, więc podczas usuwania kursu należy zakończyć równoległą edycję jego zawartości.

### Pierwszy zapis w pustym katalogu

Dopóki na serwerze brakuje dokumentu `catalog/meta`, urządzenie zachowuje lokalne kursy startowe. Pierwszy zapis administracyjny tworzy ten dokument. Przy następnej synchronizacji urządzenia usuwają lokalne rekordy, których brakuje w katalogu zdalnym.

Przed zapisem kursu lub materiału panel sprawdza metadane na serwerze. Jeśli dokumentu brakuje, a Room zawiera treści, administrator może opublikować katalog i następnie zapisać zmianę, zapisać samą zmianę albo anulować. Błąd odczytu metadanych oznacza stan nieznany i pozwala podjąć zwykłą próbę zapisu.

Przycisk „Opublikuj katalog lokalny w Firestore” wysyła po potwierdzeniu aktualne kursy, materiały, quizy i pytania z Room. Materiały w kursie i pytania w quizie otrzymują pozycje od 1 według lokalnej kolejności po ID. Walidator pomija błędne rekordy. Snackbar podaje liczbę zapisów każdego typu i liczbę pominiętych rekordów.

Każda zatwierdzona partia zawiera do 399 dokumentów treści oraz zwiększenie wersji. Publikacja pustego katalogu zapisuje samą wersję. Jeżeli późniejsza partia zawiedzie, wcześniejsze pozostają w Firestore. Ponowienie nadpisuje dokumenty o tych samych ID. Po powodzeniu wszystkich partii aplikacja wymusza synchronizację.

### Edytor quizów i kolejność pytań

W zapisanym kursie sekcja „Quizy” pokazuje tytuł, próg i liczbę pytań. Edytor pobiera szkic z Room. Można zapisać od 1 do 100 pytań z jedną poprawną odpowiedzią i od 2 do 6 opcji. W starszym pytaniu z 7–8 opcjami trzeba zmniejszyć ich liczbę przed zapisem. „Zapisz quiz” zapisuje quiz, pytania z polem `order` liczonym od 1 i usunięcia względem pytań pobranych z Firestore. Usunięcie quizu obejmuje jego pytania.

Nowe kursy, materiały, quizy i pytania otrzymują ID z prefiksem typu, 13 znakami czasu w milisekundach w base36 i 4 znakami losowego sufiksu. W obrębie procesu kolejne ID o tym samym prefiksie rosną także w tej samej milisekundzie. Starsze ID pozostają bez migracji. Room v1 odczytuje pytania według ID, więc ich pozycja względem starszych lub utworzonych na innym urządzeniu wynika z porównania identyfikatorów. Edytor nie oferuje przestawiania pytań.
