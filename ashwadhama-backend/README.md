# Ashwadhama API

Java 21, Spring Boot 3.5, PostgreSQL 16, Flyway, Spring Security, Spring Data JPA and springdoc. Both the API and the standalone browser demo now run the same trained random forest. Each uses its own accounts and data. No browser-local passwords or family records are imported.

## Trained model

Use **Try Demo Account → Health Insights → Model review** in the included index.html, or call the authenticated **GET /api/analysis/model** on this server. The model is bundled and runs locally without Python, network calls or a provider key. It is separate from the optional LLM below. [Training, evaluation and limitations](ml/MODEL.md) describes the experiment. The JSON export lives in [src/main/resources/ml/history-patterns.json](src/main/resources/ml/history-patterns.json).

Model topics describe documentation patterns. They do not determine risk tiers, propose screening schedules, or change family records. The doctor's JSON summary includes modelReview, and up to two suggested questions can appear in the printable brief. A null question means no model suggestion. Manually defined discussion prompts remain available.

## Run with Docker Compose

In this directory, generate the local settings once. The helper refuses to replace an existing .env file.

```powershell
.\init-env.ps1
docker compose up --build
```

On macOS/Linux, use this instead:

```sh
umask 077
test -e .env || sed -e "s|^DB_PASSWORD=$|DB_PASSWORD=$(openssl rand -hex 24)|" -e "s|^JWT_SECRET=$|JWT_SECRET=$(openssl rand -base64 32)|" .env.example > .env
docker compose up --build
```

Open [Swagger UI](http://localhost:8080/swagger-ui/index.html). OpenAPI JSON is at [/v3/api-docs](http://localhost:8080/v3/api-docs). Health is at [/actuator/health](http://localhost:8080/actuator/health). Stop with `docker compose down`. The database volume persists. The PostgreSQL service is reachable from the API container and has no published host port.

## Run without containers

Create an empty PostgreSQL database and a role that owns it. Supply DB_URL (default jdbc:postgresql://localhost:5432/ashwadhama), DB_USER (default ashwadhama), DB_PASSWORD and JWT_SECRET in the process environment. JWT_SECRET must be Base64 of at least 32 random bytes. Compose reads .env, standalone Java does not. In PowerShell you can load a locally generated .env using:

```powershell
Get-Content -LiteralPath .env | ForEach-Object {
  if ($_ -match '^([A-Z_]+)=(.*)$') { [Environment]::SetEnvironmentVariable($Matches[1],$Matches[2],'Process') }
}
mvn -B clean package
java -jar target/ashwadhama-api-1.0.0.jar
```

Use Maven 3.9+ and JDK 21. Flyway initializes the schema and Hibernate validates it on startup. Keep credentials outside the repository. Configure PORT for standalone Java or API_PORT for the Compose host mapping. Set DOCS_ENABLED=false to turn off public API documentation. CORS_ORIGIN accepts one trusted HTTP(S) frontend origin. Serve an API client over HTTP(S), do not enable the browser's null origin for a local HTML file.

If you downloaded the prebuilt JAR, skip Maven and supply the JAR's actual path to java -jar. The JAR still needs the same database and environment settings.

The security chain uses Spring's built-in bearer filter with an application-specific JwtDecoder. See [Spring Security's custom JWT support](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/index.html) and the [springdoc compatibility matrix](https://springdoc.org/v2/faq.html).

## First request in Swagger

1. POST /api/auth/register with a new email, fullName and a password of at least 10 characters, at most 72 UTF-8 bytes. Passwords are stored as BCrypt hashes. For example:

```json
{"fullName":"Aarav Sharma","email":"aarav@example.test","password":"local-example-2026!"}
```

2. Copy the returned accessToken value to **Authorize**. Swagger supplies the Bearer prefix. GET /api/users/me should show the registered profile. POST /api/auth/login accepts email and password. The browser must discard tokens on sign-out. Tokens expire after JWT_TTL (default PT30M). There is no server session or refresh token.
3. Create one member per person with POST /api/family/members. Use generation 1 for grandparents, 2 for parents and their siblings, 3 for you and siblings. Use SELF with relation Self or You for the profile owner. Siblings can use SELF with their distinct relation. Paternal and maternal branches use PATERNAL and MATERNAL.

```json
{"name":"Vikram Sharma","relation":"Father","generation":2,"lineage":"PATERNAL","birthDate":"1968-05-04","living":true,"notes":"Reported by family"}
```

4. Use the returned id for POST /api/family/members/{memberId}/records. Create a second relative on the same or another branch to see recurrence.

```json
{"conditionName":"Type 2 diabetes","category":"METABOLIC","onsetAge":48,"severity":"UNKNOWN","status":"MANAGED","notes":"Onset approximate"}
```

5. Link members with POST /api/family/relationships. Pass fromId, toId and kind. PARENT goes from parent to child and advances exactly one generation, so directed cycles are impossible. SPOUSE and SIBLING are undirected pairs within a generation. Remove and recreate a link to change it. Load both lists to reconstruct the pedigree. Deleting a member cascades to their records and links.

## API map

| Path | Operations |
|---|---|
| /api/auth/register, /api/auth/login | POST -> accessToken, tokenType, expiresAt, user |
| /api/users/me | GET |
| /api/family/members | GET with optional lineage, POST |
| /api/family/members/{id} | GET, PUT full replacement, DELETE |
| /api/family/relationships | GET, POST |
| /api/family/relationships/{id} | DELETE |
| /api/family/members/{memberId}/records | GET, POST |
| /api/family/members/{memberId}/records/{id} | GET, PUT full replacement, DELETE |
| /api/health/records | GET, optional category and lineage, e.g. ?category=METABOLIC&lineage=PATERNAL |
| /api/analysis/patterns | GET recurring conditions, category groups, generations and branch counts |
| /api/analysis/model | GET experimental topic suggestions, reported onset range, relative counts by lineage and model version |
| /api/reports/summary | GET structured brief |
| /api/reports/summary/print | GET standalone HTML download. Open it and choose Print / Save as PDF |
| /api/ai/insights | POST with consentToAggregateProcessing boolean |

All data queries derive the owner from the authenticated JWT subject. UUIDs are not authorization. References across accounts return 404 and composite database foreign keys enforce matching owners. Missing or invalid access tokens return 401, insufficient scope returns 403, validation errors return 400, conflicting links and duplicates return 409. Documents contain family health information. The brief omits free-text notes and birth dates.

## API errors

Controller errors and bearer authentication failures use the same JSON fields. Use the HTTP status for control flow. The details field is a map of field or constraint messages when available and null otherwise. For example, a registration request with a malformed email can return:

```json
{
  "timestamp": "2026-12-27T08:30:00Z",
  "status": 400,
  "error": "Validation Failed",
  "message": "One or more fields have invalid values",
  "details": { "email": "must be a well-formed email address" }
}
```

Invalid login credentials and invalid bearer tokens both return 401 with different messages. A token challenge includes the WWW-Authenticate header. Access denied returns 403. A missing or inaccessible member, relationship or medical record returns 404. Database integrity conflicts return 409. Unexpected failures return a generic 500 message.

## How to read the results

The engine counts distinct relatives, excluding the profile owner. It groups normalized condition names, non-OTHER categories and the combined cardiovascular/metabolic group. These groups can overlap, so their counts must not be added. Synonyms and spelling variants are not merged. All documented statuses count as history. Each finding carries branch counts and the actual generation numbers represented.

- LOW means no recurring group was observed, including when there is too little data.
- MODERATE means at least two relatives in a group.
- ELEVATED means at least three relatives spanning at least two generations.

These are illustrative recurrence thresholds for this prototype. They have no clinical calibration. The overall label is the highest observed recurrence tier. Consider relativesMapped and relativesWithRecords before interpreting incomplete histories. No individual probability, diagnosis or prescription is produced.

## Optional AI

AI_ENABLED defaults to false. For an approved Chat Completions-compatible service, set AI_ENABLED=true, AI_ENDPOINT to the complete HTTPS endpoint, AI_MODEL to the deployed model name, and AI_API_KEY to its credential. The endpoint must accept Bearer auth, JSON object response mode and max_tokens. No provider is contacted during startup.

```json
{"consentToAggregateProcessing":false}
```

Use true only when external aggregate processing is authorized. The endpoint sends distinct-relative and generation counts for representative pattern types, fixed type keys and a local list of discussion topics. It excludes all user-entered text, identifiers, names and raw medical records. The provider can select only approved IDs. Unknown IDs, malformed JSON, timeouts and unavailable providers fall back to local topics. The returned source is LOCAL, AI_SELECTED or LOCAL_FALLBACK. The model cannot change tiers or supply clinical text.

## Deployment scope

This configuration targets local development with synthetic records. It does not connect the existing standalone frontend. Before processing real patient data, define access policies, deploy behind HTTPS with rate limiting, restrict documentation, configure encrypted storage and backups, audit access and establish consent and retention procedures appropriate for the deployment.
