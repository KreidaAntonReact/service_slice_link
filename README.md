# Service Slice Link

Консольный сервис коротких ссылок на Java. Принимает длинный URL и возвращает короткую ссылку вида `clck.ru/...`, идентифицирует пользователей по UUID (без пароля), поддерживает лимит переходов, время жизни (TTL), удаление и редактирование своих ссылок.

Настройки TTL и лимита по умолчанию задаются в `src/main/resources/application.properties`.

## Репозиторий и материалы

[Репозиторий на GitHub](https://github.com/KreidaAntonReact/service_slice_link)

- [Исходный код](src/main/java) и [тесты](src/test).
- [Dockerfile](Dockerfile) и [инструкция запуска в Docker](#скачать-и-запустить-опубликованный-образ).
- [GitHub Actions workflow](.github/workflows/ci-cd.yml) и [запуски в GitHub Actions](https://github.com/KreidaAntonReact/service_slice_link/actions/workflows/ci-cd.yml).
- [Ansible playbook](host.yml), [инвентарь](inventory.yml) и [задачи развёртывания](docker_setup/tasks/deploy_setup.yml).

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
java -jar build/libs/service_slice_link-1.0-SNAPSHOT.jar
```

В IntelliJ IDEA: открыть проект → запустить класс `ru.service.slice.link.Main`.

После старта появится приглашение `>` — команды вводятся в консоль.

## Docker и публикация образа (GHCR)

Проект упакован в Docker-образ с **multistage build** и автоматически публикуется в **GitHub Container Registry (GHCR)** через GitHub Actions.

| Параметр | Значение |
|---|---|
| Registry | `ghcr.io` (GitHub Container Registry) |
| Образ | `ghcr.io/kreidaantonreact/service_slice_link` |
| Теги | `latest` обновляется при публикации с `main`; `sha-<полный SHA коммита>` используется при деплое |
| Workflow | [`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml) |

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

Без привязки к файлу хоста данные (`data.json`) удаляются вместе с контейнером. Чтобы сохранить их между запусками, предварительно создай файл и примонтируй его:

```bash
test -f data.json || printf '[]\n' > data.json
docker run -it --rm \
  -v "$(pwd)/data.json:/app/data.json" \
  ghcr.io/kreidaantonreact/service_slice_link:latest
```

## CI/CD pipeline (GitHub Actions)

Workflow: **CI/CD service-slice-link**. На `pull_request` в `main` параллельно выполняются `build`, `test` и `security`. При `push` в `main` запускаются те же проверки, затем `publish` ждёт успешного завершения всех трёх, а `deploy` — успешного завершения `publish`.

| Job | Назначение |
|---|---|
| `build` | Проверяет сборку Gradle командой `./gradlew build --no-daemon`. |
| `test` | Выполняет `./gradlew test --no-daemon` и загружает отчёт `gradle-test-reports`. |
| `security` | Запускает Semgrep для Java и поиска секретов, Trivy для уязвимостей в файловой системе (с порогом `HIGH`/`CRITICAL` и исключением уязвимостей без исправления) и Gitleaks для поиска утечек секретов. |
| `publish` | Собирает образ из `Dockerfile`, отправляет его в GHCR с тегами `latest` и `sha-<SHA>` и публикует аттестацию происхождения образа. |
| `deploy` | Устанавливает Ansible на раннере и запускает `host.yml` по SSH. Playbook настраивает Docker и запускает образ с тегом того же коммита. |

Так код проходит сборку, тесты и проверки безопасности ещё до публикации. Pull request не меняет сервер, а деплой берёт образ конкретного коммита из GHCR и не зависит от того, какой коммит сейчас помечен как `latest`.

## Развёртывание на сервере

Раннер GitHub Actions должен иметь доступ по SSH к серверу на базе Debian из [`inventory.yml`](inventory.yml). В репозитории в **Settings → Secrets and variables → Actions** задаются:

| Тип | Имя | Значение |
|---|---|---|
| Repository secret | `DEPLOY_SSH_KEY` | Приватный SSH-ключ без парольной фразы. Соответствующий публичный ключ должен быть в `authorized_keys` пользователя из инвентаря. |
| Repository variable | `DEPLOY_KNOWN_HOSTS` | Проверенная запись `known_hosts` для адреса сервера из инвентаря. |

Для GHCR workflow использует встроенный `GITHUB_TOKEN`: на публикацию — `packages: write`, на скачивание при деплое — `packages: read`. Если пакет приватный, предоставь этому репозиторию доступ к пакету в его настройках.

После успешной job `deploy` проверь на сервере состояние и тег контейнера, затем подключись к консоли и введи `help`:

```bash
sudo docker inspect --format 'status={{.State.Status}} image={{.Config.Image}} id={{.Id}}' service-slice-link
sudo docker attach service-slice-link
```

Приложение читает команды из stdin, поэтому Ansible запускает контейнер с `interactive: true` и `tty: true`; сетевой порт приложения не нужен. Нажми **Ctrl+P, затем Ctrl+Q**, чтобы отсоединиться и оставить контейнер запущенным. Команда `exit` останавливает приложение. Данные на сервере сохраняются в `/opt/service-slice-link/data.json`.

## Результаты для сдачи

Заполни поля ниже по фактическому успешному запуску на `main`, в котором прошли `publish` и `deploy`.

| Требование |                                                                                                                                                                                                     |
|---|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Успешный запуск pipeline | [ссылка на успешный pipline](`https://github.com/KreidaAntonReact/service_slice_link/actions/runs/50531216452`).                                                                                    |
| Опубликованный и развёрнутый образ | Фактический тег `sha256-0eb2fe10313096eb5c222561be4907fd5a9034552ea01167d720e5a2b70aa999` и [ссылка на версию образа в GitHub Packages](`https://github.com/KreidaAntonReact/service_slice_link/pkgs/container/service_slice_link/1803898603?tag=sha256-0eb2fe10313096eb5c222561be4907fd5a9034552ea01167d720e5a2b70aa999`)                                                           |
| Запуск на сервере | [Состояние контейнера (`docker inspect`)](#docker-inspect) и [логи приложения (`docker logs`)](#docker-logs). |

При проверке идемпотентности создание и удаление временной конфигурации GHCR может учитываться в `changed`. Сравнивай состояние контейнера и данных, а не только счётчик.

**Сложности:** для консольного приложения потребовались открытый stdin и TTY, а файл данных пришлось вынести из контейнера, чтобы он переживал обновления образа.

### Docker inspect

![Вывод docker inspect для контейнера Service Slice Link](screen1.png)

### Docker logs

![Вывод docker logs для контейнера Service Slice Link](screen2.png)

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
