# leave-shift-manager

Employees request leave or shift swaps, managers approve or reject with a comment, and leave balances are calculated automatically.

Built with Spring Boot 4, Spring Security with JWT, Spring Data JPA and a plain HTML/CSS/JavaScript UI.

## Run

You need Java 21.

```
./mvnw spring-boot:run
```

With demo data:

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

On Windows use `mvnw.cmd`. The UI is at http://localhost:8080. Data is kept in an H2 file database under `./data`.

## Deploy on Render

The repo ships a `render.yaml` blueprint and a `Dockerfile`.

1. Push the repo to GitHub.
2. In Render: New → Blueprint, connect the repository and apply.
3. Enter `APP_HR_EMAIL` and `APP_HR_PASSWORD` when prompted (the first HR account).
4. Deploy. Render builds the Docker image and connects the PostgreSQL database automatically.

Notes: the free web service sleeps when idle and the free PostgreSQL instance expires after 30 days. Render generates `JWT_SECRET`. Set `SPRING_MAIL_HOST` if you want real emails. `README` local runs are unaffected.

## Demo logins

Start with the `demo` profile. All demo users share the password `demo1234`.

| Role | Email |
| --- | --- |
| HR | hr@leaveflow.test |
| Manager | manager@leaveflow.test |
| Employee | alice@leaveflow.test |
| Employee | bob@leaveflow.test |
| Employee | carol@leaveflow.test |

## Environment variables

| Variable | Default | Meaning |
| --- | --- | --- |
| `DB_URL` | `jdbc:h2:file:./data/leaveflow;AUTO_SERVER=TRUE` | Database URL |
| `DB_USERNAME` | `sa` | Database user |
| `DB_PASSWORD` | empty | Database password |
| `JPA_DDL_AUTO` | `update` | Hibernate schema mode |
| `SERVER_PORT` | `8080` | HTTP port |
| `JWT_SECRET` | random per start | Token key, 32+ characters. Random if empty, so tokens are lost on restart |
| `JWT_EXPIRATION_MINUTES` | `60` | Token lifetime |
| `APP_HR_EMAIL` / `APP_HR_PASSWORD` | empty | Creates the first HR account when set |
| `SPRING_MAIL_HOST` / `SPRING_MAIL_PORT` | empty | SMTP server. Without a host, emails are written to the log |
| `H2_CONSOLE_ENABLED` | `true` | H2 web console at `/h2-console` |

PostgreSQL: set `DB_URL=jdbc:postgresql://host:5432/dbname`, `DB_USERNAME` and `DB_PASSWORD`. The driver is already included.

## Main endpoints

- `POST /api/auth/login` - email and password, returns a JWT. `GET /api/me` - current user.
- `GET|POST /api/users`, `PUT /api/users/{id}` - user management (HR).
- `GET /api/leave/preview?startDate=&endDate=` - working days for a range.
- `POST /api/leave`, `GET /api/leave/mine`, `POST /api/leave/{id}/cancel`, `GET /api/leave/balances`.
- `GET /api/leave/approvals`, `POST /api/leave/{id}/approve`, `POST /api/leave/{id}/reject`.
- `GET /api/holidays`, `POST /api/holidays`, `DELETE /api/holidays/{id}` (HR changes holidays).
- `POST /api/shifts` (manager or HR), `GET /api/shifts/mine`, `GET /api/shifts/team`.
- `POST /api/shifts/swaps`, `GET /api/shifts/swaps/mine`, `POST /api/shifts/swaps/{id}/accept|decline|cancel`.
- `GET /api/shifts/swaps/approvals`, `POST /api/shifts/swaps/{id}/approve|reject`.

Errors come back as `ProblemDetail` JSON: 400 validation (with field errors), 401, 403, 404, 409 conflict, 422 business rule, 500.

## Business rules

- Working days exclude Saturdays, Sundays and holidays. Balances are per year: available = allowance - approved - pending, calculated, never stored.
- A leave request is rejected when it ends before it starts, has zero working days, overlaps a pending or approved request, exceeds the balance, or crosses two years. Only sick leave may start in the past.
- Managers decide for their direct reports, HR for anyone. Nobody decides their own request. A rejection needs a comment, and a decided request stays decided.
- The balance is checked again at approval. Employees can cancel a pending request, or an approved one that has not started.
- Concurrent requests cannot spend the same balance: the user row is locked and requests carry an optimistic version.
- A shift swap needs both shifts in the future and both people under the same manager. A shift can be in one open swap only. After the swap nobody may have two shifts on one day or a shift on approved leave. Every rule is checked again at approval, then the owners switch in one transaction.
- Emails are sent from events after commit. Without `SPRING_MAIL_HOST` they go to the log, and a mail failure never breaks the request.

## Not included yet

- Shifts can only be created through the API, there is no screen for it.
- No pagination, no refresh tokens, no token revocation (tokens last 60 minutes).
- No password reset or change password screen.
- The H2 console is enabled by default and should be turned off in a real deployment.
