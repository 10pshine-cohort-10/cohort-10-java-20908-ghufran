# cohort-10-java-20908-ghufran

Cohort 10 — JAVA Fullstack (JAVA+ReactJS) assignment for Ghufran Mustafa

# Contact Manager

A full-stack web application where each user keeps a private list of contacts.

## Features

- Register with an email or a phone number, log in, view the profile, change the password
- Contacts with first name, last name, title, and several labelled emails and phone numbers
- Paginated list, search by first or last name, create, view, update and delete
- Trash: a deleted contact can be restored for 30 days and is removed automatically afterwards
- CSV export and import
- Dashboard, responsive layout and dark mode

## Technology

| Part | Used |
|---|---|
| Backend | Java 21, Spring Boot, Spring Data JPA (Hibernate), Spring Security with BCrypt and JWT |
| Database | MySQL 8 (default); a Microsoft SQL Server schema and Spring profile are included |
| Frontend | React with Vite, React Router, Axios |
| Quality | JUnit 5, Mockito, H2 for tests, JaCoCo, SonarQube, SLF4J with Logback |

## Run it

You need Java 21, MySQL 8 and Node.js.

1. **Database and backend:** follow [backend/README.md](backend/README.md). In short: create the database
   user and tables, set `DB_PASSWORD` and `JWT_SECRET`, then run `./mvnw spring-boot:run` in `backend`
   (`.\mvnw` on Windows). The API starts on `http://localhost:8080`.
2. **Frontend**, in a second terminal:

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

   Open `http://localhost:5173`.

## API

All paths except `/api/auth/**` need the header `Authorization: Bearer <token>`.

| Method and path | Purpose |
|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | create an account, log in |
| `GET /api/users/me` | the logged-in user's profile |
| `PUT /api/users/me/password` | change the password; returns a new token, older tokens stop working |
| `GET /api/contacts?search=&page=&size=` | list and search, one page at a time |
| `POST /api/contacts` | create a contact |
| `GET`, `PUT`, `DELETE /api/contacts/{id}` | view, update, move to trash |
| `GET /api/contacts/trash`, `POST /api/contacts/{id}/restore` | see and restore deleted contacts |
| `GET /api/contacts/export`, `POST /api/contacts/import` | CSV export and import |

## How it is organised

A request goes through `controller` (HTTP only) → `service` (rules) → `repository` (database).
`dto` classes define what is sent and received, `entity` classes match the tables, and one
`@RestControllerAdvice` class turns exceptions into JSON error answers. Every contact query is limited to
the user named in the token.

## Tests and code quality

```bash
cd backend && ./mvnw test        # unit, controller, repository and integration tests (H2 in memory)
cd frontend && npm run lint && npm run build
```

SonarQube: set `SONAR_HOST_URL` and `SONAR_TOKEN` as environment variables (never commit a token), then run
`./mvnw clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar` in `backend` and
`npx @sonar/scan` in `frontend`.

## Known limitations

- There is no limit on repeated failed logins.
- The frontend has no automated tests.
- Importing the same CSV file twice creates the contacts twice.
- The SQL Server schema and profile have not been tested against a running SQL Server.
- The row-locking tests run on H2, not on MySQL.
- The token is kept in `sessionStorage`, which a cross-site scripting attack could read.
