[English](README.md) | **Македонски**

# Фитнес центар (Spring Boot + PostgreSQL + ELK)

Веб-апликација во Spring Boot 3.4 / Java 21 за водење на мал фитнес центар: евиденција на
членови, видови членарини, уплати и тренери. Секоја промена се запишува во Elasticsearch, за да
може да се прегледа во Kibana.

- **Веб-интерфејс**: Thymeleaf страници со најава, светла и темна тема, работи и на телефон
- **REST API**: истите можности преку HTTP Basic
- **PostgreSQL**: шемата се управува со Flyway
- **Две улоги во апликацијата**: `SUPER_ADMIN` (целосен пристап) и `MEMBER` (само преглед)
- **Логови**: апликација → Logstash (TCP/JSON) → Elasticsearch → Kibana, со најава во Kibana

Базата за фитнес центарот е според проектната задача „Систем за управување со фитнес центар“
(види [Модул за фитнес центар](#модул-за-фитнес-центар)).

## Брз почеток

Потребен е Docker Desktop. Лозинките се читаат од `.env`. Ако ја нема, копирајте ја `.env.example`
и пополнете ги вредностите.

```bash
docker compose up -d --build
```

| Што | Адреса | Најава |
|-----|--------|--------|
| Апликација | http://localhost:8080 | `superadmin` / `ChangeMe123!`, или регистрирајте член |
| Kibana (логови) | http://localhost:5601 | `elastic` / `ELASTIC_PASSWORD` од `.env` |
| Elasticsearch | http://localhost:9200 | `elastic` / `ELASTIC_PASSWORD` |
| PostgreSQL | localhost:5432 | `usermgmt` / `usermgmt` |

Првиот `SUPER_ADMIN` се креира при првото стартување, од вредностите `SUPER_ADMIN_*` во `.env`.

По промена на кодот или стилот, повторно изградете ја само апликацијата:

```bash
docker compose up -d --build app
```

Сесиите се чуваат во меморија, па по рестарт на апликацијата треба повторно да се најавите.

### Стартување на апликацијата надвор од Docker

```bash
docker compose up -d postgres elasticsearch es-setup logstash kibana
mvn spring-boot:run
```

### Почеток со празна база

Ова ги брише сите податоци, вклучително редовите во Postgres и логовите во Elasticsearch:

```bash
docker compose down -v
```

## Веб-интерфејс

| Страница | MEMBER | SUPER_ADMIN |
|----------|--------|-------------|
| `/login`, `/register` | јавно (регистрацијата креира `MEMBER`) | |
| `/` почетна | свој профил | свој профил, број на корисници, линкови до корисници и Kibana |
| `/gym` преглед | преглед | преглед |
| `/gym/members` и `/gym/members/{id}` | преглед | додавање, измена, бришење, внесување и бришење уплати |
| `/gym/payments` | преглед | преглед |
| `/gym/memberships`, `/gym/trainers` | преглед | додавање, измена, бришење |
| `/admin/users` | нема пристап | листа, додавање, промена на улога, вклучување/исклучување, бришење на најави |

Горната лента има **Gym**, а за супер-администраторите и **Users** и **Logs (Kibana)**.
Последниот `SUPER_ADMIN` не може да се симне, исклучи или избрише, и не можете да ја менувате
својата сметка од страницата за корисници.

**Стил:** сè е во `src/main/resources/static/css/app.css`.
- Боите се CSS променливи на почетокот на датотеката. Темната тема ги менува и го следи поставувањето на оперативниот систем.
- Фонтот Inter се вчитува од Google Fonts. Без интернет се користи системскиот фонт.

## Модул за фитнес центар

**Преглед:** членови, колку имаат активна членарина, тренери, приход за последните 30 дена
и вкупно, уплати по вид членарина, и членарини кои истекуваат во следните 7 дена.

**Членови:**
- Листата го покажува статусот на секој член: *Активна до …*, *Истечена* или *Нема уплати*. Може да се филтрираат само активните членови.
- Страницата на секој член ги покажува неговите уплати и формулар **Внеси уплата**.
- Формуларот ги пополнува износот и датумот „важи до“ според избраниот вид членарина. Двата може да се променат.

**Уплати:** сите уплати во избран период, со вкупниот износ.

**Видови членарини / Тренери:** измена директно во редот.

Правила:
- Член што има уплати не може да се избрише. Секоја уплата мора да припаѓа на член.
- Вид членарина што има уплати не може да се избрише.
- Базата одбива уплата чиј датум „важи до“ е пред датумот на уплата. Интерфејсот ја прикажува пораката од тригерот.

### Како проектната задача е поврзана со кодот

| Дел од задачата | Каде |
|---|---|
| 5.1 табели `members`, `trainers`, `memberships`, `payments` | `db/migration/V2__gym_schema.sql` |
| 5.2 пример-податоци | `db/migration/V3__gym_sample_data.sql` |
| 5.3 прашања (вкупен приход, уплати по вид членарина) | `PaymentRepository`, страница Преглед |
| 6.1 поглед `payment_details` | страница Уплати, `GET /api/gym/payments` |
| 6.2 индекс `idx_payments_date` | пребарување уплати по датум |
| 6.3 функција `is_member_active()` | статус на страницата на членот, `GET /api/gym/members/{id}/active` |
| 6.4 тригер `trg_check_payment_dates` | ја проверува секоја INSERT и UPDATE операција на `payments` |
| 6.5 трансакции | секоја промена во `GymService` се извршува во една трансакција |
| 6.6 улога `gym_readonly` | `SELECT` само на табелите за фитнес центарот, не и на табелата `users` |
| 7.1 прашање за активни членови | Членови → „Active only“, `GET /api/gym/members?activeOnly=true` |

## REST API (HTTP Basic)

### Корисници на апликацијата

| Метод | Патека | Кој |
|-------|--------|-----|
| POST   | `/api/auth/register` | јавно, креира `MEMBER` |
| GET    | `/api/me` | двете улоги |
| GET    | `/api/admin/users`, `/api/admin/users/{id}` | SUPER_ADMIN |
| POST   | `/api/admin/users` | SUPER_ADMIN, креирање со која било улога |
| PATCH  | `/api/admin/users/{id}/role` | SUPER_ADMIN, тело `{"role":"MEMBER"}` |
| PATCH  | `/api/admin/users/{id}/enable`, `/disable` | SUPER_ADMIN |
| DELETE | `/api/admin/users/{id}` | SUPER_ADMIN |

### Фитнес центар

Двете улоги можат да користат `GET`. За `POST`, `PUT` и `DELETE` е потребен `SUPER_ADMIN`.

| Метод | Патека | Забелешка |
|-------|--------|-----------|
| GET | `/api/gym/report` | бројки за прегледот |
| GET | `/api/gym/members?activeOnly=true` | `activeOnly` не е задолжително |
| GET | `/api/gym/members/{id}` | |
| GET | `/api/gym/members/{id}/active` | ја повикува `is_member_active()` |
| GET | `/api/gym/members/{id}/payments` | |
| POST, PUT, DELETE | `/api/gym/members`, `/api/gym/members/{id}` | тело `firstName, lastName, email, phone, joinDate` |
| GET, POST, PUT, DELETE | `/api/gym/trainers[/{id}]` | тело `firstName, lastName, specialty` |
| GET, POST, PUT, DELETE | `/api/gym/memberships[/{id}]` | тело `name, durationDays, price` |
| GET | `/api/gym/payments?from=2026-12-01&to=2026-12-31` | стандардно последните 30 дена |
| POST | `/api/gym/payments` | тело `memberId, membershipId`, и по желба `paymentDate, amount, validUntil` |
| DELETE | `/api/gym/payments/{id}` | |

```bash
curl -u superadmin:'ChangeMe123!' localhost:8080/api/gym/report
```

```bash
curl -u superadmin:'ChangeMe123!' -X POST localhost:8080/api/gym/payments \
  -H 'Content-Type: application/json' -d '{"memberId":1,"membershipId":2}'
```

## Логови во Kibana

1. Отворете http://localhost:5601 и најавете се како `elastic`.
2. Одете во **Discover** и изберете го прегледот на податоци **User Management Logs**.
   Ако го нема, одете во Stack Management → Data Views и креирајте `user-management-logs-*` со временско поле `@timestamp`.

Секој запис има `message`, `level`, `logger_name`, `app`, `requestId` и `user`.
Последните две ги има на секоја линија запишана во текот на едно барање, па филтрирање по `requestId` покажува сè што направило тоа барање.

### Активност на корисниците (една линија по барање)

Секој преглед на страница, пребарување и акција се запишува од `http.access`. Статичните датотеки (CSS) и проверките на состојбата се прескокнуваат.

| Поле | Пример |
|------|--------|
| `user`, `roles`, `authenticated` | `superadmin`, `SUPER_ADMIN`, `true` (или `anonymous` / `false`) |
| `activity` | `view`, `search` (GET со параметри во адресата), `create`, `update`, `delete`, `login`, `logout` |
| `http_method`, `path`, `status`, `duration_ms` | `GET`, `/gym/payments`, `200`, `53` |
| `query` | пребарувањето или филтерот, на пр. `from=2026-12-01&to=2026-12-31`, `filter=active` |
| `params` | испратени полиња од формулар, на пр. `{firstName=Стефан, lastName=…, _csrf=***}` |
| `body` | JSON телото на API повиците, на пр. `{"memberId":1,"membershipId":2}` |
| `client_ip` | IP адреса на повикувачот |

Лозинките и CSRF токените секогаш се заменуваат со `***`.

| Пребарување | Покажува |
|-------------|----------|
| `logger_name : "http.access" and authenticated : true` | сè што направиле најавените корисници |
| `user : "superadmin"` | сè што направил еден корисник |
| `activity : "search"` | сите пребарувања и филтри, со термините во `query` |
| `activity : ("create" or "update" or "delete")` | сите промени, со испратените податоци во `params` или `body` |
| `status >= 400` | одбиени или неуспешни барања, на пр. `MEMBER` што се обидува да менува (403) |
| `gym_event : *` | секоја промена во фитнес центарот |
| `gym_event : "payment_created"` | уплати (исто така `member_created`, `member_updated`, `payment_rejected`, `trainer_*`, `membership_*`, …) |
| `memberId : 4` / `actor : "superadmin"` | сè за еден член / сè што направило едно лице |
| `logger_name : "security.audit"` | најави, неуспешни најави, одјави |
| `message : "Role changed*"` | администраторски акции врз корисниците |
| `level : "WARN" or level : "ERROR"` | проблеми |

## Белешки за инфраструктурата

- `es-setup` се извршува еднаш при стартување. Ја поставува лозинката за `kibana_system` и креира
  корисник `logstash_internal` за Logstash, кој може само да запишува.
- Logstash ја користи портата **5044** на компјутерот, бидејќи macOS AirPlay Receiver ја користи портата 5000. Внатре во Docker сè уште е 5000.
- Elasticsearch е достапен само на 127.0.0.1 и користи обичен HTTP без TLS. Тоа е во ред само за локален развој.

## Структура на проектот

```
src/main/java/com/example/usermgmt/
  config/       безбедност (API + најава на веб), прв супер-администратор
  controller/   REST API за корисниците на апликацијата
  web/          веб-страници за корисниците (најава, регистрација, почетна, корисници)
  gym/          entity, repository, service, api (REST), web (страници)
  logging/      лог на барања/активност (RequestLoggingFilter + AuthenticatedUserFilter), лог на најави/одјави
src/main/resources/
  db/migration/ V1 корисници, V2 шема за фитнес центар, V3 пример-податоци
  templates/    Thymeleaf страници (gym/ за модулот за фитнес центар)
  static/css/   app.css
elk/            Logstash pipeline и скрипта за поставување на Elasticsearch
```
