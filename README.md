# Service Slice Link

Консольный сервис коротких ссылок на Java. Принимает длинный URL и возвращает короткую ссылку вида `clck.ru/...`, идентифицирует пользователей по UUID (без пароля), поддерживает лимит переходов, время жизни (TTL), удаление и редактирование своих ссылок.

Настройки TTL и лимита по умолчанию задаются в `src/main/resources/application.properties`.

## Persist (сохранение данных)

В приложении реализован persist: состояние не теряется между запусками.

- пользователи и их ссылки сохраняются в файл `data.json` в корне проекта;
- при старте данные из `data.json` загружаются и восстанавливаются в память (если файл есть);
- сохранение выполняется при регистрации пользователя, создании / изменении / удалении ссылок, переходах по ссылкам и при выходе из приложения (`exit`).

Для работы persist подключена библиотека **Jackson**:

| Библиотека | Версия | Назначение |
|---|---|---|
| `jackson-databind` | 2.19.2 | сериализация и десериализация данных в JSON (`data.json`) |
| `jackson-datatype-jsr310` | 2.19.2 | корректная работа с датами (`LocalDateTime`, срок действия ссылок) |

Остальной функционал приложения построен на стандартной библиотеке Java.

## Запуск локально (без Docker)

**Требования:** Java 25+ и Gradle Wrapper (уже в репозитории).

Сборка:

```bash
./gradlew build
```

Запуск:

```bash
./gradlew classes
java -cp "build/classes/java/main:build/resources/main" ru.service.slice.link.Main
```

В IntelliJ IDEA: открыть проект → запустить класс `ru.service.slice.link.Main`.

После старта появится приглашение `>` — команды вводятся в консоль.

## Docker и публикация образа (GHCR)

Проект упакован в Docker-образ с **multistage build** и автоматически публикуется в **GitHub Container Registry (GHCR)** через GitHub Actions.

| Параметр | Значение |
|---|---|
| Registry | `ghcr.io` (GitHub Container Registry) |
| Образ | `ghcr.io/kreidaantonreact/service_slice_link` |
| Тег | `latest` (актуальная сборка с ветки `main`) |
| Workflow | [`.github/workflows/build-and-publish.yml`](.github/workflows/build-and-publish.yml) |

### Dockerfile (multistage build)

Файл: [`Dockerfile`](Dockerfile)

1. **Build-stage** (`gradle:9.3.0-jdk25-alpine`) — копирует исходники и собирает fat JAR через Gradle (`gradle build --no-daemon`).
2. **Runtime-stage** (`eclipse-temurin:25-jre-alpine`) — копирует только собранный JAR. Исходный код, Gradle и JDK в финальный образ не попадают.

Запуск приложения в контейнере:

```dockerfile
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
```

### Локальная сборка образа

```bash
docker build -t ghcr.io/kreidaantonreact/service_slice_link:latest .
```

### Скачать и запустить опубликованный образ

Приложение консольное — нужен интерактивный режим (`-it`):

```bash
docker pull ghcr.io/kreidaantonreact/service_slice_link:latest
docker run -it --rm ghcr.io/kreidaantonreact/service_slice_link:latest
```

После старта появится приглашение `>` — дальше команды те же, что и при локальном запуске (`help`, `shorten`, `exit` и т.д.).

Данные (`data.json`) живут внутри контейнера. Чтобы сохранять их между запусками, можно примонтировать том:

```bash
docker run -it --rm \
  -v "$(pwd)/data.json:/app/data.json" \
  ghcr.io/kreidaantonreact/service_slice_link:latest
```

### CI/CD pipeline (GitHub Actions)

Workflow: `build-and-publish`  
Файл: `.github/workflows/build-and-publish.yml`

**События (triggers):**

| Событие | Что происходит |
|---|---|
| `pull_request` → `main` | Запускается только job `build` (проверка Gradle-сборки) |
| `push` → `main` | Job `build`, затем job `publish` (сборка Docker-образа, тег, push в GHCR) |

**Job `build`** — проверка, что Java-приложение собирается:

| Шаг | Action / команда | Назначение |
|---|---|---|
| Checkout | `actions/checkout@v6` | Получить исходный код |
| Setup Java | `actions/setup-java@v5` (Temurin 25) | Установить JDK |
| Setup Gradle | `gradle/actions/setup-gradle@v6` | Подготовить Gradle (с кешем) |
| Build | `./gradlew build` | Собрать приложение |

**Job `publish`** — сборка и публикация образа (только после успешного `build`, только на push в `main`):

| Шаг | Action / команда | Назначение |
|---|---|---|
| Checkout | `actions/checkout@v6` | Получить исходный код |
| Login | `docker/login-action@v3` | Войти в GHCR через встроенный `GITHUB_TOKEN` |
| Lowercase name | shell | Привести имя образа к нижнему регистру (требование GHCR) |
| Build & push | `docker/build-push-action@v7` | Собрать образ из Dockerfile, присвоить тег `latest`, выполнить push |
| Attestation | `actions/attest@v4` | Записать provenance-аттестацию образа в registry |

Тегирование и публикация объединены в один шаг `docker/build-push-action`: образ собирается из Dockerfile, получает тег `latest` и сразу отправляется в GHCR.

Учётные данные для CI отдельно не создаются: используется `secrets.GITHUB_TOKEN` с правами `packages: write`.

## Команды

| Команда | Описание |
|---|---|
| `shorten <url> [limit]` | Создать короткую ссылку. URL должен начинаться с `http://` или `https://`. Лимит опционален; итоговое значение не меньше `link.default.limit` из конфига |
| `open <https://clck.ru/code>` | Открыть исходный URL в браузере. Нужна полная короткая ссылка с протоколом |
| `edit <https://clck.ru/code> [-t <1h\|1d>] [-l <limit>]` | Изменить TTL и/или лимит своей ссылки. Нужна полная короткая ссылка с протоколом. Можно указать один флаг или оба |
| `delete <https://clck.ru/code>` | Удалить свою короткую ссылку. Нужна полная короткая ссылка с протоколом |
| `user` | Показать UUID текущего пользователя |
| `user new` | Создать нового пользователя |
| `login <uuid>` | Войти по сохранённому UUID |
| `logout` | Завершить текущую сессию |
| `help` | Список команд |
| `exit` | Выйти из программы |

### Примеры

```text
> shorten https://www.baeldung.com/java-9-http-client
Создан пользователь. Ваш UUID:  ba18e48c-075b-4fae-a174-0c631a8717ef
Короткая ссылка: https://clck.ru/3W0a8Bo

> shorten https://www.baeldung.com/java-9-http-client 5
Короткая ссылка: https://clck.ru/AbCdEfG

> open https://clck.ru/3W0a8Bo
Переход по ссылке: https://www.baeldung.com/java-9-http-client

> edit https://clck.ru/3W0a8Bo -t 1h
TTL ссылки увеличен. Новое время действия: 2026-11-16T19:00:00

> edit https://clck.ru/3W0a8Bo -l 20
Лимит переходов обновлен: 20

> edit https://clck.ru/3W0a8Bo -t 2d -l 15
TTL ссылки увеличен. Новое время действия: 2026-11-18T19:00:00
Лимит переходов обновлен: 15

> user
Текущий UUID: ba18e48c-075b-4fae-a174-0c631a8717ef

> logout
Пользователь ba18e48c-075b-4fae-a174-0c631a8717ef вышел из сессии

> login ba18e48c-075b-4fae-a174-0c631a8717ef
Вы вошли как ba18e48c-075b-4fae-a174-0c631a8717ef

> delete https://clck.ru/3W0a8Bo
Ссылка успешно удалена

> help
> exit
```

## Настройки

Файл `src/main/resources/application.properties`:

| Параметр | По умолчанию | Смысл |
|---|---|---|
| `link.ttl.hours` | `24` | Время жизни новой ссылки в часах |
| `link.default.limit` | `10` | Минимальный / дефолтный лимит переходов |
