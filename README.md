# Payment Gateway (Java / Spring Boot)

An API that lets a merchant process card payments through an acquiring bank (simulated) and
retrieve the details of a previous payment. Built for the Checkout.com engineering assessment.

## How it works

```mermaid
sequenceDiagram
    participant M as Merchant
    participant G as Gateway
    participant B as Acquiring bank
    M->>G: POST /payments
    G->>G: Validate request
    alt invalid
        G-->>M: 400 Rejected, bank not called
    else valid
        G->>B: Authorize, expiry as MM/YYYY
        alt bank answers
            B-->>G: authorized true or false
            G->>G: Store payment, last four digits only
            G-->>M: 201 Authorized or Declined
        else bank error or timeout
            G-->>M: 502, nothing stored
        end
    end
    M->>G: GET /payments/{id}
    G-->>M: 200 payment, or 404
```

## Requirements
- JDK 21
- Docker (for the bank simulator)

## Run

With Gradle (simulator in Docker, gateway on your machine):

```
docker-compose up -d        # bank simulator on http://localhost:8080
./gradlew bootRun           # gateway on http://localhost:8090
```

Or everything in containers:

```
docker-compose --profile app up --build
```

Swagger UI: http://localhost:8090/swagger-ui/index.html

## Test

```
./gradlew test
```

No Docker needed for the tests: the bank is stubbed at HTTP level (`MockRestServiceServer`) or
mocked. The suite has these layers:

- **Unit tests:** request validation rules and the bank request mapping.
- **Bank client tests:** the bank contract (request format, authorized, unauthorized, 503, timeout,
  incomplete reply) against a stubbed HTTP server.
- **Controller tests:** the API contract for every outcome, with the bank client mocked.
- **Observability tests:** health endpoint, correlation ids and metrics.
- **Integration tests:** the whole application with only the bank's HTTP endpoint stubbed,
  including a check that card numbers and CVVs never reach the logs.

## API

### `POST /payments`

```
curl -X POST http://localhost:8090/payments \
  -H 'Content-Type: application/json' \
  -d '{
        "card_number": "2222405343248877",
        "expiry_month": 4,
        "expiry_year": 2030,
        "currency": "GBP",
        "amount": 100,
        "cvv": "123"
      }'
```

| Outcome | HTTP | Body |
|---|---|---|
| Authorized | 201 | payment details, `"status": "Authorized"`, `Location` header |
| Declined | 201 | payment details, `"status": "Declined"`, `Location` header |
| Rejected (invalid request, bank not called) | 400 | `{"status": "Rejected", "errors": ["..."]}` |
| Bank unreachable / error / timeout | 502 | `{"message": "Acquiring bank unavailable"}` |

Success body:

```
{
  "id": "6f1c3f3e-...",
  "status": "Authorized",
  "card_number_last_four": "8877",
  "expiry_month": 4,
  "expiry_year": 2030,
  "currency": "GBP",
  "amount": 100
}
```

Validation rules (all fields are required):

- Card number: 14-19 digits
- Expiry month: 1-12
- Expiry year: four digits; month and year together must not be in the past
- Currency: one of USD, GBP, EUR
- Amount: a positive integer in minor units (1050 = 10.50)
- CVV: 3-4 digits

### `GET /payments/{id}`

Returns the same fields as above for a previously processed payment (Authorized or Declined).
`404` with `{"message": "Payment not found"}` if the id is unknown, `400` if the id is not a UUID.

### Trying it against the simulator

Reuse the `POST /payments` request above and change only the last digit of `card_number`:

| Card number | Result |
|---|---|
| `2222405343248877` (ends in an odd digit) | 201, `Authorized` |
| `2222405343248878` (ends in an even digit) | 201, `Declined` |
| `2222405343248870` (ends in 0) | Bank returns 503, gateway returns 502 |
| `123` (invalid) | 400, `Rejected`, bank not called |

Then fetch a payment with the `id` from a 201 response:

```
curl -i http://localhost:8090/payments/<id>
```

## Observability

- **Correlation id.** Every request gets an id, taken from the `X-Correlation-Id` header when it is
  a simple safe value and generated otherwise. It is returned in the response header and printed in
  every log line (`[<id>]`), so one request can be followed through the logs.
- **Logs.** Each processed payment logs its id, status and the bank's authorization code, which
  support can use to trace the payment with the bank. Rejected requests log only an error count.
  A bank failure is logged once, with its stack trace. Card numbers and CVVs are never logged
  (covered by a test).
- **Metrics** at `/actuator/metrics`:
  - `payments.processed`, tagged by `status` (Authorized, Declined, Rejected): approval and
    rejection rates. Example: `/actuator/metrics/payments.processed?tag=status:Declined`
  - `payments.bank.unavailable`: how often the bank gave no usable answer
  - the standard JVM and HTTP metrics (`http.server.requests`)
- **Health** at `/actuator/health`, with liveness and readiness probes at
  `/actuator/health/liveness` and `/actuator/health/readiness`.
- Only `health` and `metrics` are exposed; metric tags never contain card data.

## Packaging and hosting

- **Image:** the `Dockerfile` builds the jar with the Gradle wrapper, then runs it on a small JRE 21
  image as a non-root user.
- **Local stack:** `docker-compose --profile app up --build` starts the simulator and the gateway
  together. A plain `docker-compose up` starts only the simulator, so `./gradlew bootRun` still works.
- **Configuration** comes from environment variables, so the same image runs anywhere:

| Variable | Meaning | Default |
|---|---|---|
| `ACQUIRING_BANK_URL` | Bank authorize endpoint | `http://localhost:8080/payments` |
| `ACQUIRING_BANK_CONNECT_TIMEOUT` | Connect timeout | `2s` |
| `ACQUIRING_BANK_READ_TIMEOUT` | Read timeout | `5s` |
| `SERVER_PORT` | HTTP port | `8090` |

- **Hosting:** point the platform's liveness and readiness probes at the health endpoints above.
  Payments are held in memory, so run a single instance until storage is moved to a database.
- **CI:** `.github/workflows/ci.yml` runs `./gradlew build` (tests included) on JDK 21 and builds the
  container image on every push.

## Design decisions

- **Layers:** controller (HTTP) -> service (flow) -> `AcquiringBankClient` (bank HTTP) ->
  `PaymentsRepository` (in-memory store). Kept deliberately small; no extra abstractions.
- **Domain model separate from API models.** The repository stores a `Payment` record (domain).
  `PostPaymentResponse` and `GetPaymentResponse` are built from it, so each endpoint's contract
  can change without touching storage or the other endpoint.
- **The bank client speaks only the bank's language.** `AcquiringBankClient` takes a
  `BankPaymentRequest` and returns a `BankPaymentResponse`. The service translates the merchant's
  request with `BankPaymentRequest.from(...)`, which also produces the bank's single `expiry_date`
  (`MM/YYYY`). The merchant API and the bank API can change independently.
- **Validation is declarative.** Bean Validation annotations on `PostPaymentRequest` cover the
  field rules; one small custom constraint (`@ValidExpiry`) covers the cross-field expiry rule.
  Spring validates before the service runs, so a Rejected request can never reach the bank.
- **Card number and CVV are Strings**, not numbers, to keep leading zeros and avoid overflow.
- **Sensitive data:** only the last four digits are stored and returned. The CVV is never stored
  or returned. `toString()` of request objects omits card number and CVV, and nothing logs them.
  Payment responses carry `Cache-Control: no-store`.
- **Bank failures are not "Declined".** A 503, error response, timeout, empty reply, or a reply
  without the `authorized` flag means the outcome is unknown, so the gateway returns 502 and stores
  nothing. Declined is reserved for an explicit "not authorized" from the bank.
- **Non-integer amounts are rejected** (`accept-float-as-int=false`), otherwise Jackson would
  silently turn `10.5` into `10`.
- **In-memory storage** uses a `ConcurrentHashMap`, as the brief allows a test double.
- **Typed, validated configuration.** Bank URL and timeouts live in `AcquiringBankProperties`
  (`acquiring-bank.*`) and are validated at startup. Timeouts default to 2s connect / 5s read,
  shorter than the template's 10s, so a slow bank cannot hold request threads for long.
- **One consistent error strategy.** `CommonExceptionHandler` extends
  `ResponseEntityExceptionHandler`, so framework errors (405, 415, bad id type) keep their
  correct status codes. A catch-all returns a generic 500 without leaking internals.

## Assumptions

These are not specified by the brief:

1. REST conventions: plural resource path (`POST /payments`, `GET /payments/{id}`), `201 Created`
   with a `Location` header for new payments, and `snake_case` JSON in both requests and responses.
2. Supported currencies are USD, GBP and EUR (the brief says validate against no more than three),
   uppercase only.
3. The current month is still valid for an expiry date (a card is valid through the end of its
   expiry month). Expiry is evaluated in UTC.
4. The expiry year must have four digits, because the bank expects `MM/YYYY`.
5. Amount must be greater than zero.
6. Rejected requests return HTTP 400 with a list of all validation errors. A malformed body,
   missing body, or wrongly typed field is also treated as Rejected.
7. Authorized and Declined both return HTTP 201 because in both cases a payment record was created
   (it can be fetched via the `Location` header).
8. A bank error, timeout or incomplete reply returns HTTP 502 and the payment is not stored.
9. Payment ids are random UUIDs.
10. The bank URL and timeouts are configurable via `acquiring-bank.*` (defaults: URL
    `http://localhost:8080/payments`, connect timeout 2s, read timeout 5s).
11. No card-number checksum (Luhn) is applied: the brief does not list it, and the simulator picks
    its outcome from the last digit, which a checksum would constrain.
12. The bank's `authorization_code` is logged for support but not stored or returned to the
    merchant, because the brief does not list it in the response.

## Known limitations and what I would do next

Out of scope here: real database, authentication, capture/refund, 3D Secure, persistence across
restarts.

Production concerns I deliberately did not build:

- **Idempotency.** If the bank times out or the gateway returns 502, the bank may already have
  authorized the payment, and a merchant retry could charge twice. I would add an
  `Idempotency-Key` header with stored results, and a reconciliation job for unknown outcomes.
  The bank contract has no idempotency key, so the gateway does not retry bank calls itself.
- **Framework version.** The template pins Spring Boot 3.1.5, which no longer receives open-source
  security fixes. I kept it to stay aligned with the template; the first production step would be
  upgrading to a supported release, then moving from `RestTemplate` to `RestClient` and enabling
  virtual threads for the blocking bank call.
- **Money type.** `amount` is an `int` of minor units (about 21 million major units maximum); use
  `long` for production.
- **Compliance and security.** The gateway receives raw card numbers (PCI DSS scope), so it needs
  TLS, authentication, rate limiting and audit logging.
- **Deeper observability.** Distributed tracing, dashboards and alerts on the approval rate, and
  structured (JSON) logs.
- **Stricter JSON typing.** Jackson accepts `"amount": "100"` (a string) as 100; strict coercion
  could be switched on.
- **Error format.** I kept the `Rejected` body shape because the assessment names that status.
  RFC 7807 Problem Details would conflict with it.

## Template structure

src/ - The Spring Boot application

test/ - Unit and integration tests

imposters/ - contains the bank simulator configuration. Don't change this

.editorconfig - don't change this. It ensures a consistent set of rules for submissions when reformatting code

docker-compose.yml - configures the bank simulator (and, with `--profile app`, the gateway)
