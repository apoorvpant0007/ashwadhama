# Architecture

[Project overview](../README.md) · [API guide](../ashwadhama-backend/README.md) · [Verification](verification.md)

## Two independent runtimes

The demo runs entirely in the browser. Swagger UI or another HTTP client talks to the API. Both use the same exported forest. The shared artifact contains split thresholds and leaf counts, with no patient records.

```mermaid
flowchart TB
  Train["Python training on synthetic families"] --> Forest["history-patterns.json"]
  Forest -->|embed.py| Web
  Forest -->|classpath resource| API
  subgraph Browser["Browser demo"]
    Web["index.html"] <--> Store["Local browser storage"]
    Web --> Files["Calendar, text and print exports"]
  end
  subgraph Service["Server"]
    Client["Swagger UI or API client"] -->|HTTP + bearer token| API["Spring Boot API"]
    API <--> DB[("PostgreSQL 16")]
    API --> Reports["JSON and printable HTML"]
    API -.->|Optional aggregate request with consent| Provider["External topic selector"]
  end
```

### Browser app

[The single HTML file](../index.html) contains the view templates, event handlers, model evaluator and styles. Hash routing lets users move between Dashboard (`#dashboard`), Family Tree (`#family`), Patterns (`#insights`), Screenings (`#screenings`) and Doctor Summary (`#summary`). The browser renders the family connectors in SVG. CSS keyframes and counters respect the system's reduced-motion preference.

A workspace holds people, their condition records and reminders. The demo starts with fictional records. New browser accounts have separate storage keys. The app reads session state from `sessionStorage` and can remember a session locally. When browser storage is unavailable, the in-memory fallback lasts only for the current page.

The local account verifier uses Web Crypto PBKDF2 with SHA-256 and a salt. Browser records remain readable in local storage. Demo sign-in provides no server-enforced access control. Use fictional names and disposable passwords.

### API request lifecycle

1. A client registers or signs in. The [user module](../ashwadhama-backend/src/main/java/health/ashwadhama/user) uses BCrypt for passwords and issues HS256 JWTs. The default token lifetime is 30 minutes.
2. [Spring Security](../ashwadhama-backend/src/main/java/health/ashwadhama/common/config/SecurityConfig.java) verifies the bearer token and requires the workspace scope on protected API routes. There is no server session.
3. Controllers validate incoming DTOs. Services derive ownership from the authenticated user. Member, link and record lookups are scoped to that owner.
4. Spring Data JPA persists changes in PostgreSQL. Flyway applies the [schema migration](../ashwadhama-backend/src/main/resources/db/migration/V1__family_history.sql) on startup and Hibernate validates the mapping.
5. The [analysis module](../ashwadhama-backend/src/main/java/health/ashwadhama/analysis) aggregates history for the current account. The [report module](../ashwadhama-backend/src/main/java/health/ashwadhama/report) builds structured JSON and a printable HTML brief.

## Data model

```mermaid
erDiagram
    APP_USERS ||--o{ FAMILY_MEMBERS : owns
    FAMILY_MEMBERS ||--o{ RELATIONSHIPS : source
    FAMILY_MEMBERS ||--o{ RELATIONSHIPS : target
    FAMILY_MEMBERS ||--o{ MEDICAL_RECORDS : has
    APP_USERS {
        uuid id PK
        string full_name
        string email UK
        string password_hash
        timestamp created_at
    }
    FAMILY_MEMBERS {
        uuid id PK
        uuid owner_id FK
        string name
        string relation
        int generation
        string lineage
        date birth_date
        boolean living
        string notes
    }
    RELATIONSHIPS {
        uuid id PK
        uuid owner_id FK
        uuid from_id FK
        uuid to_id FK
        string kind
    }
    MEDICAL_RECORDS {
        uuid id PK
        uuid owner_id FK
        uuid member_id FK
        string condition_name
        string category
        int onset_age
        string severity
        string status
        string notes
    }
```

- **Ownership** — Composite foreign keys pair each member ID with an owner ID. A record or relationship cannot reference another owner's member. Deleting a family member cascades to their links and records.
- **Generations** — 1 represents grandparents, 2 represents parents and their siblings, and 3 represents the subject and their siblings. `PARENT` points to a child one generation later. `SIBLING` and `SPOUSE` are unordered same-generation pairs stored once.
- **Lineage** — `PATERNAL` and `MATERNAL` identify the two branches. `SELF` can also describe siblings. Relation distinguishes the subject from siblings.
- **Conditions** — A case-insensitive unique index prevents duplicate trimmed condition names per member. A missing age is null. Zero is a valid age. The database accepts onset ages through 125, while the forest's training range ends at 95.

## Three different kinds of analysis

| Mechanism | Inputs | Output |
| --- | --- | --- |
| [Recurrence rules](../ashwadhama-backend/src/main/java/health/ashwadhama/analysis/PatternEngine.java) | Distinct relatives and their generations | Counts by branch, recurrence tiers and fixed discussion topics |
| [Local forest](../ashwadhama-backend/src/main/java/health/ashwadhama/analysis/HistoryModel.java) | Eight features about family counts, branches, generations and onset ages | A topic for a recurring condition, or an explanation of why a question was withheld |
| [Optional provider](../ashwadhama-backend/src/main/java/health/ashwadhama/ai/ControlledInsights.java) | Approved topic IDs and aggregate counts | A selection of prewritten discussion topics |

The browser counts repeated condition names. The API also groups non-OTHER categories and combines cardiovascular and metabolic records. One relative can occur in several groups, so totals across groups can overlap. The subject is excluded. A group with two relatives is `MODERATE`. Three or more relatives spanning two or more generations make it `ELEVATED`. `LOW` indicates that no group repeated and can also occur with missing records.

The forest was trained with Python's standard library. The highest average class vote must reach 0.65 and pass the applicable evidence checks. This threshold controls when a prompt is displayed. The rule-based tier is computed independently. See the [model card](../ashwadhama-backend/ml/MODEL.md) for the exact features, abstention behavior and sensitivity to changes in the simulator.

The external provider requires both `AI_ENABLED=true` and consent in the request. Names, notes, raw condition text and identifiers are excluded. Returned topic IDs must match the local list. An invalid reply or provider failure uses local wording.

## From a recorded condition to a visit brief

In the [fictional example](verification.md#api), Dev, Mira and Jay have a record for the same condition. Their onset ages are 48, 34 and 56. The three relatives cover two generations on the paternal side. The API reports the following evidence in an entry of `modelReview.reviews`.

```json
{
  "relatives": 3,
  "paternal": 3,
  "maternal": 0,
  "shared": 0,
  "generations": 2,
  "knownOnsets": 3,
  "earliest": 34,
  "latest": 56
}
```

The onset span is 22 years. The three pairwise gaps are 8, 14 and 22 years, so the median gap is 14. The forest also uses information about the whole mapped family, including relatives without this condition. Adding relatives to the tree can therefore change a model suggestion while leaving these nine evidence fields unchanged.

The [report service](../ashwadhama-backend/src/main/java/health/ashwadhama/report/ReportService.java) combines the results in a single brief.

| JSON field | What it contains |
| --- | --- |
| `generatedOn`, `mappedMembers`, `medicalRecords` | Generation date and counts for the current account |
| `byLineage` | Rows grouped first by branch and then by condition. A row includes the person's name, relation, generation, living status, onset age, severity and condition status. |
| `analysis` | Recurrence findings, the overall tier and explanatory text |
| `modelReview` | Model version, condition reviews, evidence and a disclaimer. A withheld question is represented by `null`. |
| `questions` | Up to two model questions followed by rule-based topics and a general follow-up question. Duplicate wording is removed. |

The [print endpoint](../ashwadhama-backend/src/main/java/health/ashwadhama/report/ReportController.java) renders the brief as downloadable HTML. The browser handles PDF conversion through its print dialog. Both outputs can contain names and health details. They omit the free-text notes and dates of birth.

## Runtime configuration

| Setting | Meaning |
| --- | --- |
| `DB_USER`, `DB_PASSWORD`, `DB_URL` | PostgreSQL access. Compose sets the internal database URL. |
| `JWT_SECRET`, `JWT_TTL` | Base64 secret of at least 32 random bytes and ISO 8601 token lifetime |
| `API_PORT`, `PORT` | Compose host port and standalone Java port respectively |
| `CORS_ORIGIN` | Single allowed browser origin for an HTTP client |
| `DOCS_ENABLED` | Swagger UI and OpenAPI exposure |
| `AI_ENABLED`, `AI_ENDPOINT`, `AI_MODEL`, `AI_API_KEY` | Optional HTTPS provider configuration |

[Compose](../ashwadhama-backend/compose.yaml) publishes the API on loopback and keeps the database on the container network. Generate local secrets from the [environment template](../ashwadhama-backend/.env.example) using [init-env.ps1](../ashwadhama-backend/init-env.ps1). Never commit the generated file.

For a future web client backed by the API, serve the client over HTTP(S), configure the exact origin and map UI state to the authenticated routes. Screening reminders and calendar export currently belong to the browser. A shared reminder service would need its own persistence and API.
