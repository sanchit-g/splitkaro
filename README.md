# SplitKaro

[![CI](https://github.com/sanchit-g/splitkaro/actions/workflows/ci.yml/badge.svg)](https://github.com/sanchit-g/splitkaro/actions/workflows/ci.yml)

Shared expenses for groups of friends, in the style of Splitwise. Record who paid for what, and
SplitKaro works out who owes whom and suggests a short list of payments that settles everyone.

Built with **Java 21, Spring Boot 4, MySQL 8.4 and React**. The backend is the focus: money that
never loses a paisa, rules that hold when requests race each other, and business logic with no
framework in it.

## What it does

Asha pays ₹100 for dinner for three. Bharat pays ₹60 for a taxi for himself and Chetan. This is the
API's answer to `GET /api/groups/1/balances`:

```json
{
  "balances": [
    { "userId": 1, "net": "66.66",  "member": true },
    { "userId": 2, "net": "-3.33",  "member": true },
    { "userId": 3, "net": "-63.33", "member": true }
  ],
  "payments": [
    { "fromUserId": 3, "toUserId": 1, "amount": "63.33" },
    { "fromUserId": 2, "toUserId": 1, "amount": "3.33" }
  ]
}
```

₹100 split three ways became 33.34 + 33.33 + 33.33, so nothing was lost to rounding. Chetan never
pays Bharat: his taxi debt is folded into one payment to Asha. And if Chetan tries to leave now, the
answer is `409`: *"user#3 still owes ₹63.33 in group#1; settle up first"*.

| Feature | API | Web screens |
|---|---|---|
| Google sign-in | ✅ | ✅ |
| Groups, members, invite links | ✅ | ✅ |
| Expenses, split equally, by exact amounts, by percentage or by shares | ✅ | Not yet |
| Balances, suggested payments, recording settlements | ✅ | Not yet |
| Activity feed, per group and across groups | ✅ | Not yet |

## Architecture

```mermaid
flowchart LR
    browser([Browser]) -->|HTTPS| nginx["nginx<br/>TLS and React build"]
    nginx -->|/api| web

    subgraph backend [Spring Boot]
        web["web<br/>controllers"] --> app["application<br/>use cases, ports"]
        app --> domain["domain<br/>plain Java"]
        infra["infrastructure<br/>JPA, security"] -.->|implements ports| app
    end

    infra --> mysql[(MySQL)]
    infra --> google([Google sign-in])
```

A hexagonal design. The domain (money, split rules, balances) imports no Spring, JPA or Jackson,
and an [ArchUnit test](backend/src/test/java/com/splitter/ArchitectureTest.java) fails the build if
it ever does.

## Design decisions worth a look

- **Money is a `long` of paise**, never a `double`. Splitting hands out the leftover paise
  deterministically, so shares always add up to the total.
  [`Money`](backend/src/main/java/com/splitter/domain/Money.java)
- **Split rules are strategies.** Each is one class, and all four must pass the same abstract
  contract test. [`domain/split`](backend/src/main/java/com/splitter/domain/split)
- **Suggested payments use a greedy algorithm**, needing at most n−1 payments for n people. Finding
  the true minimum is NP-hard.
  [`DebtSimplifier`](backend/src/main/java/com/splitter/domain/settlement/DebtSimplifier.java)
- **Balances are computed on read, not stored**, so they cannot drift from the expenses. A group's
  balances must sum to zero, or the request fails loudly.
- **A row lock prevents write skew.** Without it, someone could leave a group in the same instant an
  expense makes them owe money. A test forces that interleaving with real threads.
  [`GroupLockIT`](backend/src/test/java/com/splitter/GroupLockIT.java)
- **Edits use optimistic locking.** A stale edit gets a `409` instead of silently overwriting
  someone else's.
- **The feed entry commits in the same transaction as the change**, so history cannot miss one.
- **No tokens in the browser.** The server completes the Google flow and issues an `HttpOnly`
  session cookie, with CSRF protection.
- **Outsiders get `404`, never `403`**, so nobody can find out which groups exist.

## Run it

You need Java 21, Node 22, Docker, and a Google OAuth client with the redirect URI
`http://localhost:5173/login/oauth2/code/google`.

```bash
cp .env.example .env          # then fill in GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET
docker compose up -d          # MySQL

cd backend && ./mvnw spring-boot:run
```

In a second terminal:

```bash
cd frontend && npm ci && npm run dev
```

Open <http://localhost:5173>. The API can be explored at <http://localhost:8080/swagger-ui.html>.

## Tests

```bash
cd backend && ./mvnw verify   # unit, architecture and integration tests (needs Docker)
cd frontend && npm test
```

There are 486 backend tests. 412 run without Docker; the other 74 use a real MySQL 8.4 in
Testcontainers, and cover races between requests, lock timeouts and the production Docker image.

## Deployment

[`docker-compose.prod.yml`](docker-compose.prod.yml) runs nginx, the backend and MySQL on one small
server, with certificates from Let's Encrypt. [`docs/deploy-aws.md`](docs/deploy-aws.md) covers
setting it up on AWS.

## Not built yet

- Web screens for expenses, balances and the activity feed
- Rate limiting, metrics and structured logs
- More than one backend instance: sessions are in memory, and would move to Redis first
- Currencies other than INR
