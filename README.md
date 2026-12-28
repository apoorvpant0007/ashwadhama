<p align="center">
  <img src="docs/ashwadhama.svg" width="100%" alt="Ashwadhama — Family health history across three generations">
</p>

<p align="center">
  <a href="#try-the-demo">Try the demo</a> ·
  <a href="#run-the-api">Run the API</a> ·
  <a href="docs/architecture.md">Architecture</a> ·
  <a href="ashwadhama-backend/README.md">API reference</a> ·
  <a href="ashwadhama-backend/ml/MODEL.md">Model card</a>
</p>

# Ashwadhama

Ashwadhama turns scattered family health notes into a three-generation family tree and a short brief for a doctor's visit. Trace a condition back to the relatives who reported it, compare ages at onset, and collect questions to take to an appointment.

> [!IMPORTANT]
> This prototype uses fictional data. Recurrence labels describe the records entered. They cannot establish inheritance, diagnose illness, or estimate personal disease risk. Use synthetic examples only.

## Try the demo

Download and extract the repository, then open [index.html](index.html) in a modern browser. There is no installation or build step. Internet access loads Inter, Tailwind CSS and Lucide.

1. Choose **Try Demo Account** to open Aarav Sharma's sample workspace.
2. In **Family Tree**, filter by paternal or maternal side, then open a relative to see their conditions. Choose **Add Relative** to expand the tree. An onset age of 48 means the condition began at age 48. Leave the field blank if unknown.
3. Open **Patterns → Model review** and compare **Type 2 diabetes** with **Heart disease**. In a fresh demo, the first has a question about the paternal branch. The second has too little model support to suggest a question. Use the copy icon beside a discussion question to save it for your visit.
4. In **Screenings**, track a reminder or download a calendar file. Open **Doctor Summary** from the navigation or dashboard to copy the brief, download plain text, or print to PDF.

**Where data goes** — The demo saves changes in this browser. The Spring Boot API runs independently with its own users and PostgreSQL database. The two applications share a trained model, and there is no account or health record synchronization between them.

## Run the API

With Docker Compose and PowerShell available, run these commands from the repository root. Run the environment helper only on first setup.

```powershell
cd ashwadhama-backend
.\init-env.ps1
docker compose up --build
```

Visit [Swagger UI](http://localhost:8080/swagger-ui/index.html). Register a fictional account with `POST /api/auth/register`, copy its `accessToken` into **Authorize**, and call `GET /api/users/me`. The API starts with an empty database. The [API guide](ashwadhama-backend/README.md) includes example requests, macOS/Linux instructions and a Maven setup.

Use `docker compose down` in the backend directory to stop the services. PostgreSQL keeps its data in a named volume.

## How it works

| Component | Implementation | Purpose |
| --- | --- | --- |
| [Browser app](index.html) | HTML, JavaScript, Tailwind CSS, Lucide, SVG | Interactive pedigree, lineage comparison, reminders and printable summaries |
| [Web API](ashwadhama-backend/src/main/java/health/ashwadhama) | Java 21, Spring Boot 3.5.12, Maven, springdoc | Authenticated family data, analysis and reporting |
| [Storage](ashwadhama-backend/src/main/resources/db/migration/V1__family_history.sql) | PostgreSQL 16, Flyway, Spring Data JPA | Owner-scoped members, relationships and medical history |
| [Authentication](ashwadhama-backend/src/main/java/health/ashwadhama/user) | Spring Security, BCrypt, JWT | Password verification and time-limited API access |
| [Analysis](ashwadhama-backend/src/main/java/health/ashwadhama/analysis) | Deterministic rules and a 35-tree random forest | Count repeated conditions and select questions from the recorded evidence |
| [Optional AI](ashwadhama-backend/src/main/java/health/ashwadhama/ai) | Consent-gated, compatible external chat endpoint | Select approved topics from aggregate information. Disabled by default |

### What the model learned

The forest trained on **18,000 simulated family histories**. It looks for repeated conditions concentrated on one branch, similar reported onset ages, both, or neither. JavaScript and Java evaluate the same trees locally.

On 6,000 unseen synthetic histories, the model selected a label for **1,676 cases (27.9%)**. It matched the simulated scenario in **1,389 of those cases (82.9%)**. It withheld a label on the remaining 4,324 histories. These figures measure recognition of simulated patterns only.

[Read the evaluation and limitations](ashwadhama-backend/ml/MODEL.md) · [Inspect the metrics](ashwadhama-backend/ml/evaluation.json) · [Review the training code](ashwadhama-backend/ml/train.py)

## Developer guide

- **[Architecture and data flow](docs/architecture.md)** explains the two runtimes, database relationships, inference and reporting.
- **[API reference](ashwadhama-backend/README.md)** covers request bodies, routes, filtering, environment settings and error responses.
- **[Model card](ashwadhama-backend/ml/MODEL.md)** covers synthetic data generation, validation, stress evaluation and retraining.
- **[Local verification](docs/verification.md)** walks through the demo, API and model checks using fictional data.

Keep real family records, passwords, exports and local `.env` files out of the repository. The local demo is for evaluation only. See [deployment limitations](ashwadhama-backend/README.md#deployment-scope) before considering use beyond a prototype.
