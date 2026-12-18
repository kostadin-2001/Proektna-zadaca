**English** | [Македонски](README.mk.md)

# Fitness Center (Spring Boot + PostgreSQL + ELK)

A Spring Boot 3.4 / Java 21 web application for running a small fitness center: it tracks
members, membership types, payments and trainers. Every change is logged to Elasticsearch, so
you can review it in Kibana.

- **Web UI**: Thymeleaf pages with form login, light and dark theme, works on phones
- **REST API**: the same features over HTTP Basic
- **PostgreSQL**: schema managed by Flyway
- **Two app roles**: `SUPER_ADMIN` (full access) and `MEMBER` (read-only)
- **Logs**: app → Logstash (TCP/JSON) → Elasticsearch → Kibana, with a Kibana login

The gym database follows the project document "Систем за управување со фитнес центар"
(see [Gym module](#gym-module)).

## Quick start

Requires Docker Desktop. Secrets are read from `.env`. If it's missing, copy `.env.example`
and fill in the values.

```bash
docker compose up -d --build
```

| What | URL | Login |
|------|-----|-------|
| App | http://localhost:8080 | `superadmin` / `ChangeMe123!`, or register a member |
| Kibana (logs) | http://localhost:5601 | `elastic` / `ELASTIC_PASSWORD` from `.env` |
| Elasticsearch | http://localhost:9200 | `elastic` / `ELASTIC_PASSWORD` |
| PostgreSQL | localhost:5432 | `usermgmt` / `usermgmt` |

The first `SUPER_ADMIN` is created on first start from the `SUPER_ADMIN_*` values in `.env`.

After changing code or styles, rebuild only the app:

```bash
docker compose up -d --build app
```

Sessions are held in memory, so you need to sign in again after the app restarts.

### Run the app outside Docker

```bash
docker compose up -d postgres elasticsearch es-setup logstash kibana
mvn spring-boot:run
```

### Start from an empty database

This deletes all data, including Postgres rows and logs in Elasticsearch:

```bash
docker compose down -v
```

## Web UI

| Page | MEMBER | SUPER_ADMIN |
|------|--------|-------------|
| `/login`, `/register` | public (registering creates a `MEMBER`) | |
| `/` dashboard | own profile | own profile, user counts, links to user admin and Kibana |
| `/gym` overview | view | view |
| `/gym/members` and `/gym/members/{id}` | view | add, edit, delete, record and delete payments |
| `/gym/payments` | view | view |
| `/gym/memberships`, `/gym/trainers` | view | add, edit, delete |
| `/admin/users` | no access | list, add, change role, enable/disable, delete app logins |

The top bar has **Gym**, plus **Users** and **Logs (Kibana)** for super admins.
The last `SUPER_ADMIN` can't be demoted, disabled or deleted, and you can't change your own
account from the users page.

**Styling:** everything is in `src/main/resources/static/css/app.css`.
- Colors are CSS variables at the top of the file. The dark theme overrides them and follows the OS setting.
- The Inter font loads from Google Fonts. Without internet the system font is used.

## Gym module

**Overview:** members, how many have an active membership, trainers, income for the last 30 days
and in total, payments per membership type, and memberships expiring in the next 7 days.

**Members:**
- The list shows each member's status: *Active until …*, *Expired* or *No payments*. You can filter to active members only.
- Each member's page shows their payment history and a **Record payment** form.
- The form fills in the amount and "valid until" date from the chosen membership type. Both can be changed.

**Payments:** all payments in a date range, with the total.

**Membership types / Trainers:** edit rows in place.

Rules:
- A member with payments can't be deleted. Every payment must belong to a member.
- A membership type that has payments can't be deleted.
- The database rejects a payment whose "valid until" date is before its payment date. The UI shows the trigger's message.

### How the project document maps to the code

| Document item | Where |
|---|---|
| 5.1 tables `members`, `trainers`, `memberships`, `payments` | `db/migration/V2__gym_schema.sql` |
| 5.2 sample data | `db/migration/V3__gym_sample_data.sql` |
| 5.3 queries (total income, payments per membership type) | `PaymentRepository`, overview page |
| 6.1 view `payment_details` | Payments page, `GET /api/gym/payments` |
| 6.2 index `idx_payments_date` | payment date-range search |
| 6.3 function `is_member_active()` | member page status, `GET /api/gym/members/{id}/active` |
| 6.4 trigger `trg_check_payment_dates` | checks every insert and update on `payments` |
| 6.5 transactions | every write in `GymService` runs in one transaction |
| 6.6 role `gym_readonly` | `SELECT` on the gym tables only, not the app's `users` table |
| 7.1 active-members query | Members → "Active only", `GET /api/gym/members?activeOnly=true` |

## REST API (HTTP Basic)

### App users

| Method | Path | Who |
|--------|------|-----|
| POST   | `/api/auth/register` | public, creates a `MEMBER` |
| GET    | `/api/me` | both roles |
| GET    | `/api/admin/users`, `/api/admin/users/{id}` | SUPER_ADMIN |
| POST   | `/api/admin/users` | SUPER_ADMIN, create with any role |
| PATCH  | `/api/admin/users/{id}/role` | SUPER_ADMIN, body `{"role":"MEMBER"}` |
| PATCH  | `/api/admin/users/{id}/enable`, `/disable` | SUPER_ADMIN |
| DELETE | `/api/admin/users/{id}` | SUPER_ADMIN |

### Gym

Both roles can use `GET`. `POST`, `PUT` and `DELETE` need `SUPER_ADMIN`.

| Method | Path | Notes |
|--------|------|-------|
| GET | `/api/gym/report` | overview numbers |
| GET | `/api/gym/members?activeOnly=true` | `activeOnly` is optional |
| GET | `/api/gym/members/{id}` | |
| GET | `/api/gym/members/{id}/active` | calls `is_member_active()` |
| GET | `/api/gym/members/{id}/payments` | |
| POST, PUT, DELETE | `/api/gym/members`, `/api/gym/members/{id}` | body `firstName, lastName, email, phone, joinDate` |
| GET, POST, PUT, DELETE | `/api/gym/trainers[/{id}]` | body `firstName, lastName, specialty` |
| GET, POST, PUT, DELETE | `/api/gym/memberships[/{id}]` | body `name, durationDays, price` |
| GET | `/api/gym/payments?from=2026-12-01&to=2026-12-31` | defaults to the last 30 days |
| POST | `/api/gym/payments` | body `memberId, membershipId`, plus optional `paymentDate, amount, validUntil` |
| DELETE | `/api/gym/payments/{id}` | |

```bash
curl -u superadmin:'ChangeMe123!' localhost:8080/api/gym/report
```

```bash
curl -u superadmin:'ChangeMe123!' -X POST localhost:8080/api/gym/payments \
  -H 'Content-Type: application/json' -d '{"memberId":1,"membershipId":2}'
```

## Logs in Kibana

1. Open http://localhost:5601 and log in as `elastic`.
2. Go to **Discover** and pick the **User Management Logs** data view.
   If it's missing, go to Stack Management → Data Views and create `user-management-logs-*` with time field `@timestamp`.

Each event has `message`, `level`, `logger_name`, `app`, `requestId` and `user`.
The last two are on every line written during a request, so filtering by `requestId` shows everything one request did.

### User activity (one line per request)

Every page view, search and action is logged by `http.access`. Static files (CSS) and health checks are skipped.

| Field | Example |
|-------|---------|
| `user`, `roles`, `authenticated` | `superadmin`, `SUPER_ADMIN`, `true` (or `anonymous` / `false`) |
| `activity` | `view`, `search` (GET with a query string), `create`, `update`, `delete`, `login`, `logout` |
| `http_method`, `path`, `status`, `duration_ms` | `GET`, `/gym/payments`, `200`, `53` |
| `query` | the search or filter, e.g. `from=2026-12-01&to=2026-12-31`, `filter=active` |
| `params` | submitted form fields, e.g. `{firstName=Стефан, lastName=…, _csrf=***}` |
| `body` | JSON body of API calls, e.g. `{"memberId":1,"membershipId":2}` |
| `client_ip` | caller's IP |

Passwords and CSRF tokens are always replaced with `***`.

| Search | Shows |
|--------|-------|
| `logger_name : "http.access" and authenticated : true` | everything signed-in users did |
| `user : "superadmin"` | everything one user did |
| `activity : "search"` | all searches and filters, with the terms in `query` |
| `activity : ("create" or "update" or "delete")` | all changes, with the submitted data in `params` or `body` |
| `status >= 400` | denied or failed requests, e.g. a `MEMBER` trying to edit (403) |
| `gym_event : *` | every gym change |
| `gym_event : "payment_created"` | payments (also `member_created`, `member_updated`, `payment_rejected`, `trainer_*`, `membership_*`, …) |
| `memberId : 4` / `actor : "superadmin"` | everything about one member / done by one person |
| `logger_name : "security.audit"` | logins, failed logins, logouts |
| `message : "Role changed*"` | app-user admin actions |
| `level : "WARN" or level : "ERROR"` | problems |

## Infrastructure notes

- `es-setup` runs once at startup. It sets the `kibana_system` password and creates a
  write-only `logstash_internal` user for Logstash.
- Logstash uses host port **5044**, because macOS AirPlay Receiver uses port 5000. Inside Docker it's still 5000.
- Elasticsearch is bound to 127.0.0.1 and uses plain HTTP without TLS. That's fine for local development only.

## Project layout

```
src/main/java/com/example/usermgmt/
  config/       security (API + web login), first super admin
  controller/   app-user REST API
  web/          app-user web pages (login, register, dashboard, users)
  gym/          entity, repository, service, api (REST), web (pages)
  logging/      request/activity log (RequestLoggingFilter + AuthenticatedUserFilter), login/logout audit
src/main/resources/
  db/migration/ V1 users, V2 gym schema, V3 gym sample data
  templates/    Thymeleaf pages (gym/ for the gym module)
  static/css/   app.css
elk/            Logstash pipeline and Elasticsearch setup script
```
