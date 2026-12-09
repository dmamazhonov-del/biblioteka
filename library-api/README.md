# REST API «Библиотека»

Учебный проект: Spring Boot 3, Java 17, Spring Data JPA, PostgreSQL, Swagger UI.
Сущности: Author, Book, Reader, Loan. Вся бизнес-логика находится в слое `service`.

## Требования

- JDK 17+
- Maven 3.8+
- PostgreSQL 14+ (можно поднять через `docker compose`, см. ниже)

## Переменные окружения

| Переменная    | Описание                                             | Обязательна |
|---------------|------------------------------------------------------|-------------|
| `DB_URL`      | JDBC-адрес БД, по умолчанию `jdbc:postgresql://localhost:5432/library` | нет |
| `DB_USERNAME` | пользователь PostgreSQL                              | да          |
| `DB_PASSWORD` | пароль PostgreSQL                                    | да          |

Пароли в репозитории не хранятся.

## Запуск

1. Задать переменные окружения.

   Linux / macOS:
   ```bash
   export DB_USERNAME=library_user
   export DB_PASSWORD=придумайте_пароль
   ```
   Windows (PowerShell):
   ```powershell
   $env:DB_USERNAME="library_user"
   $env:DB_PASSWORD="придумайте_пароль"
   ```

2. Поднять PostgreSQL (база `library` создаётся автоматически):
   ```bash
   docker compose up -d
   ```
   Если PostgreSQL установлен локально — создайте базу `library` и укажите свои `DB_USERNAME` / `DB_PASSWORD` (при необходимости и `DB_URL`).

3. Запустить приложение:
   ```bash
   mvn spring-boot:run
   ```
   Таблицы создаются автоматически (`spring.jpa.hibernate.ddl-auto=update`).

4. Swagger UI: http://localhost:8080/swagger-ui.html

## Запуск тестов

```bash
mvn clean test
```

Тестам база данных не нужна: сервисы проверяются с Mockito, контроллеры — через MockMvc (`@WebMvcTest`).

## Эндпоинты

| Метод | URL | Описание |
|-------|-----|----------|
| POST | `/api/authors` | добавить автора |
| GET | `/api/authors`, `/api/authors/{id}` | список / один автор |
| PUT | `/api/authors/{id}` | обновить автора |
| DELETE | `/api/authors/{id}` | удалить автора (есть книги → 409) |
| POST | `/api/books` | добавить книгу (`authorId` в теле) |
| GET | `/api/books` | пагинация `page`, `size`, `sort` + фильтры `title`, `authorId` |
| GET / PUT / DELETE | `/api/books/{id}` | одна книга / обновить / удалить |
| POST | `/api/readers` | зарегистрировать читателя |
| GET / PUT / DELETE | `/api/readers`, `/api/readers/{id}` | CRUD читателей |
| POST | `/api/loans` | выдать книгу (`readerId`, `bookId`), срок — 14 дней |
| POST | `/api/loans/{id}/return` | вернуть книгу |
| GET | `/api/loans?readerId=&active=` | список выдач с фильтрами |
| GET | `/api/loans/overdue` | просроченные выдачи |

Пример: `GET /api/books?page=0&size=5&sort=title,asc&title=java&authorId=1`.
Поля сортировки: `id`, `title`, `isbn`, `publishYear`, `totalCopies`, `availableCopies`.

## Формат ошибок

```json
{
  "timestamp": "2026-12-01T10:15:30.123",
  "status": 409,
  "error": "Conflict",
  "message": "Нет свободных экземпляров книги с id=1",
  "path": "/api/loans"
}
```

Статусы: `400` (валидация, неверные данные), `404` (не найдено), `409` (нарушено бизнес-правило / дубликат).

## Бизнес-правила и где они реализованы

| № | Правило | Класс |
|---|---------|-------|
| 1 | нет свободных экземпляров → 409 | `LoanService.issue` |
| 2 | не более 3 невозвращённых книг → 409 | `LoanService.issue` |
| 3 | просроченная выдача блокирует новую → 409 | `LoanService.issue` |
| 4 | `availableCopies` −1 при выдаче, +1 при возврате | `LoanService.issue / returnBook` |
| 5 | повторный возврат → 409 | `LoanService.returnBook` |
| 6 | `totalCopies` < выданных → 400 | `BookService.update` |
| 7 | дубликат `isbn` / `email` → 409 | `BookService`, `ReaderService` |
| 8 | удаление книги/читателя с невозвращёнными выдачами → 409 | `BookService.delete`, `ReaderService.delete` |

## Замечания по реализации

- N+1: в `BookRepository` и `LoanRepository` используется `@EntityGraph`, связанные сущности загружаются одним запросом.
- При выдаче и возврате строка книги блокируется (`PESSIMISTIC_WRITE`), чтобы два запроса не взяли последний экземпляр одновременно.
- При удалении книги или читателя без активных выдач их закрытая история выдач удаляется вместе с ними (иначе мешает внешний ключ).
- Структура пакетов: `controller`, `service`, `repository`, `entity`, `dto`, `exception`.
