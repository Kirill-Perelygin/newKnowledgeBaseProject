# База знаний (Knowledge Base)

Backend: Spring Boot + H2 + MinIO. Веб-интерфейс отдаётся из `src/main/resources/static` (тот же порт, что и API).

---

## Требования

- **JDK** 23 (как в `pom.xml`) или совместимая версия, под которую настроен компилятор.
- **Maven** 3.8+.
- **MinIO** — объектное хранилище для бинарных файлов (при недоступном MinIO приложение не сможет нормально стартовать: при старте создаётся bucket и проверяется подключение).

---

## 1. Поднять MinIO

### Вариант A: Docker (удобно на Windows)

Установите [Docker Desktop](https://www.docker.com/products/docker-desktop/), затем в PowerShell:

```powershell
docker run -d --name minio-kb -p 9000:9000 -p 9001:9001 `
  -e MINIO_ROOT_USER=minioadmin `
  -e MINIO_ROOT_PASSWORD=minioadmin `
  quay.io/minio/minio server /data --console-address ":9001"
```

- **S3 API** (нужен приложению): `http://localhost:9000`
- **Веб-консоль MinIO**: `http://localhost:9001` — логин `minioadmin`, пароль `minioadmin`

Bucket с именем `knowledgebase` приложение **создаёт сам** при старте, если его ещё нет (см. `MinioFileStorageService`).

Остановка / удаление контейнера:

```powershell
docker stop minio-kb
docker rm minio-kb
```

### Вариант B: исполняемый файл MinIO

1. Скачайте MinIO для вашей ОС: [MinIO Downloads](https://min.io/download).
2. Создайте каталог для данных, например `C:\minio-data`.
3. Запуск (PowerShell):

```powershell
minio server C:\minio-data --console-address ":9001"
```

По умолчанию API слушает **9000**, консоль — **9001**. Учётные данные по умолчанию те же: `minioadmin` / `minioadmin`, если вы их не меняли через переменные окружения.

### Соответствие настройкам приложения

В `src/main/resources/application.properties` задано:

| Параметр        | Значение по умолчанию |
|----------------|------------------------|
| `minio.url`    | `http://localhost:9000` |
| `minio.access-key` | `minioadmin`      |
| `minio.secret-key` | `minioadmin`      |
| `minio.bucket` | `knowledgebase`        |

Если вы меняете порт, ключи или имя bucket — поправьте этот файл (или переопределите через переменные окружения / профиль Spring).

---

## 2. Запустить приложение

Из корня проекта:

```powershell
cd "путь\к\newKnowledgeBaseProject"
mvn spring-boot:run
```

Либо сборка JAR и запуск:

```powershell
mvn -q package -DskipTests
java -jar target\newKnowledgeBaseProject-1.0-SNAPSHOT.jar
```

Порт по умолчанию: **8080** (если не задан `server.port`).

Убедитесь, что **MinIO уже запущен** до старта Spring Boot.

---

## 3. Как работать с приложением

### Веб-интерфейс

Откройте в браузере: **http://localhost:8080/**

При первом входе введите логин и пароль. Тестовые пользователи создаются при старте (см. `DataInitializer`):

| Логин  | Пароль | Роль   |
|--------|--------|--------|
| `admin` | `admin` | ADMIN — загрузка, удаление, перемещение, просмотр, скачивание |
| `user`  | `user`  | USER — только просмотр папок, списка документов и скачивание |

После входа отображаются три фиксированные папки и число активных документов. Выберите папку — справа список файлов. Для **admin** доступны загрузка (только `.pdf` и `.docx`), удаление и перемещение в другую папку.

Учётные данные для HTTP Basic сохраняются в `sessionStorage` браузера до выхода или закрытия вкладки (кнопка «Выйти»).

### REST API

Базовый путь: `/api/v1/...`. Авторизация: **HTTP Basic** (те же логин и пароль).

Примеры:

- `GET /api/v1/folders` — список папок и счётчики.
- `GET /api/v1/documents?folderId=corporateDocuments` — документы в папке.
- `GET /api/v1/download?fileGuid=...` — скачивание файла.
- `POST /api/v1/create` — multipart: `folderId`, `fileGuid`, `file` (только ADMIN).
- `POST /api/v1/delete?fileGuid=...` — только ADMIN.
- `POST /api/v1/move` — form/urlencoded: `fileGuid`, `newFolderId` (только ADMIN).
- `GET /api/v1/me` — информация о текущем пользователе и флаге администратора (для UI).

Успешные ответы с JSON обёрнуты в поле `body`. Ошибки — в формате `{ "error": { "code", "message" } }`.

### H2 Console (опционально)

Для отладки in-memory БД: **http://localhost:8080/h2-console**

- JDBC URL: `jdbc:h2:mem:knowledgebase`
- User: `sa`, Password: *(пусто)*

---

## 4. Частые проблемы

- **Приложение падает при старте с ошибкой MinIO** — не запущен Docker/процесс MinIO, неверный `minio.url`, или порт 9000 занят.
- **403 при загрузке** — вы вошли как `user`; загрузка доступна только `admin`.
- **401 на API** — не передан заголовок `Authorization: Basic ...` или неверный пароль.

---

Подробная бизнес-логика и контракт API описаны в спецификации проекта (REQ-KB-001 и далее).
