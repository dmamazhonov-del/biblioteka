# Библиотека — REST API + веб-интерфейс

| Папка | Что это | Где работает |
|-------|---------|--------------|
| [`library-api/`](library-api/) | REST API на Spring Boot 3 (Java 17, JPA, PostgreSQL, Swagger). Подробности — в [library-api/README.md](library-api/README.md) | Render.com (Docker) |
| [`web/`](web/) | веб-интерфейс к API: книги, авторы, читатели, выдачи (HTML/CSS/JS без сборки) | Vercel |
| `render.yaml` | описание деплоя API и базы PostgreSQL на Render | — |

## Как всё связано

Браузер открывает сайт на Vercel → сайт обращается к API на Render (адрес — в `web/config.js`) → API хранит данные в PostgreSQL.
Разрешённые для браузера адреса сайта задаются в API переменной `CORS_ORIGINS`.

## Локально

1. API: см. раздел «Быстрый запуск без PostgreSQL» в [library-api/README.md](library-api/README.md) (порт 8080).
2. Сайт: `cd web && python -m http.server 5500`, открыть `http://localhost:5500/?api=http://localhost:8080`.
