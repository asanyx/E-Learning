# Testy reguł wyników quizów

W konsoli Firebase otwórz **Firestore Database → Rules**, wklej zawartość `firestore.rules` do edytora i otwórz **Rules Playground**. Dla każdego wiersza ustaw ścieżkę dokumentu, operację i uwierzytelnienie. Wartość `anna` lub `jan` oznacza włączone uwierzytelnienie z podanym UID, a „brak” oznacza wyłączone uwierzytelnienie.

Przy zapisie wprowadź pola z kolumny JSON. Liczby całkowite, w tym czas w milisekundach, ustaw jako **Integer**, a wartości logiczne jako **Boolean**. Myślnik oznacza operację bez danych wejściowych. Uruchom symulację i porównaj decyzję z ostatnią kolumną. Przypadki `create` i `update` sprawdzają odpowiednio pierwszy i ponowny zapis przez `set()`.

| Przypadek | Ścieżka | Operacja | UID | Dane JSON | Oczekiwany wynik |
|---|---|---|---|---|---|
| Pierwszy zapis | `/users/anna/quizResults/q1_1700000000000` | `create` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":1700000000000}` | **Allow** |
| Ponowienie tego samego zapisu | `/users/anna/quizResults/q1_1700000000000` | `update` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":1700000000000}` | **Allow** |
| Własny wynik | `/users/anna/quizResults/q1_1700000000000` | `get` | anna | — | **Allow** |
| Cudzy wynik | `/users/anna/quizResults/q1_1700000000000` | `get` | jan | — | **Deny** |
| Odczyt bez logowania | `/users/anna/quizResults/q1_1700000000000` | `get` | brak | — | **Deny** |
| Zapis bez logowania | `/users/anna/quizResults/q1_1700000000000` | `create` | brak | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":1700000000000}` | **Deny** |
| Nadpisanie cudzego wyniku | `/users/anna/quizResults/q1_1700000000000` | `update` | jan | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":1700000000000}` | **Deny** |
| Procent ponad 100 | `/users/anna/quizResults/q1_1700000000000` | `update` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":150,"passed":true,"completedAt":1700000000000}` | **Deny** |
| Dodatkowe pole | `/users/anna/quizResults/q1_1700000000000` | `create` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":1700000000000,"extra":true}` | **Deny** |
| Więcej poprawnych odpowiedzi niż pytań | `/users/anna/quizResults/q1_1700000000000` | `create` | anna | `{"quizId":"q1","correctCount":6,"total":5,"percent":60,"passed":true,"completedAt":1700000000000}` | **Deny** |
| Brak pola passed | `/users/anna/quizResults/q1_1700000000000` | `create` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"completedAt":1700000000000}` | **Deny** |
| Inny czas w ID dokumentu | `/users/anna/quizResults/q1_1700000000001` | `create` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":1700000000000}` | **Deny** |
| Czas zapisany jako tekst | `/users/anna/quizResults/q1_1700000000000` | `create` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":"1700000000000"}` | **Deny** |
| Czas równy zero | `/users/anna/quizResults/q1_0` | `create` | anna | `{"quizId":"q1","correctCount":3,"total":5,"percent":60,"passed":true,"completedAt":0}` | **Deny** |
| Usunięcie własnego wyniku | `/users/anna/quizResults/q1_1700000000000` | `delete` | anna | — | **Deny** |
| Odczyt z nieznanej kolekcji | `/private/x` | `get` | anna | — | **Deny** |

## Katalog

W testowym projekcie przygotuj dokument `admins/admin` z polem tekstowym `role = "admin"`. Konto `anna` nie ma dokumentu administratora. Użyj przykładów z [opisu katalogu](firestore-catalog.md). Powtórz również powyższe przypadki quizResults.

| Ścieżka | Operacja | UID | Dane lub zmiana | Wynik |
|---|---|---|---|---|
| /courses/kotlin | get | anna | — | Allow |
| /courses/kotlin | get | brak | — | Deny |
| /courses/kotlin | create | anna | Przykładowy kurs | Deny |
| /courses/kotlin | create | admin | Przykładowy kurs | Allow |
| /materials/skrypt | create | admin | Przykładowy PDF, type ustawione na EXE | Deny |
| /materials/skrypt | update | admin | Przykładowy PDF z dodatkowym polem extra=true | Deny |
| /materials/skrypt | delete | admin | — | Allow |
| /materials/skrypt | delete | anna | — | Deny |
| /private/x | get | admin | — | Deny |
| /catalog/meta | get | anna | — | Allow |
| /catalog/meta | update | anna | `{"version":2}` | Deny |
| /catalog/meta | update | admin | `{"version":2}` | Allow |
| /quizzes/test | get | anna | — | Allow |
| /quizzes/test | create | admin | Przykładowy quiz | Allow |
| /quizzes/test | create | admin | Przykładowy quiz z passThresholdPercent=101 | Deny |
| /questions/p1 | get | anna | — | Allow |
| /questions/p1 | create | admin | Przykładowe pytanie | Allow |
| /questions/p1 | create | admin | Dwie odpowiedzi i correctIndex=2 | Deny |
| /questions/p1 | create | brak | Przykładowe pytanie | Deny |
| /quizzes | list | anna | — | Allow |
| /questions | list | brak | — | Deny |

## Administratorzy

| Ścieżka | Operacja | UID | Dane | Wynik |
|---|---|---|---|---|
| /admins/admin | get | admin | — | Allow |
| /admins/admin | get | anna | — | Deny |
| /admins/admin | update | admin | `{"role":"admin"}` | Deny |
| /admins/anna | create | anna | `{"role":"admin"}` | Deny |
| /admins/admin | delete | admin | — | Deny |
| /admins | list | admin | — | Deny |
| /admins/admin | get | brak | — | Deny |
