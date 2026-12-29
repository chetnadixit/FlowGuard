# FlowGuard

A Spring Boot backend that reads an OpenAPI 3 file and reports security issues, each with a severity, reason, suggested fix and OWASP category, plus an overall risk score.

This is a portfolio project. The owner is a Java developer with about 1 year of experience and must be able to explain every part in interviews. Teach while building, in simple language.

## How to work

- Build one phase at a time. After each phase: run the tests, explain what was built and why, ask 3 interview questions, suggest a commit message, then STOP and wait.
- Let the owner make the commits unless they ask otherwise.
- In phase 5, build the `SecurityRule` interface, the scan engine and one example rule (HTTP server URL). The owner writes the other 4 rules; then review their code. Do not write those rules for them.
- Do not add features outside this file. No microservices, Kafka, AI or frontend. A React frontend comes after version 1, so keep the API clean and ready for it, but do not build it.

## Status

- [x] Phase 1: setup
- [x] Phase 2: auth
- [x] Phase 3: projects and upload
- [x] Phase 4: discovery
- [ ] Phase 5: scan rules
- [ ] Phase 6: report
- [ ] Phase 7: Docker and CI
- [ ] Phase 8: README

## Commands

Docker Desktop must be running for the tests and the database.

```shell
cp .env.example .env           # first time only, then set your own values
docker compose up -d           # start PostgreSQL on localhost:5433
./mvnw spring-boot:run         # start the app on localhost:8080
./mvnw verify                  # build and run all tests
./mvnw test -Dtest=ClassName   # run one test class
```

On Windows PowerShell use `.\mvnw.cmd`.

Promote an admin after they register. They must log in again, because the role is stored in the token:

```shell
docker compose exec db psql -U flowguard -d flowguard -c "UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com'"
```

## Versions

| Tool | Version |
|---|---|
| Java | 21 |
| Spring Boot | 4.1.4 |
| springdoc-openapi | 3.2.0 |
| swagger-parser (`swagger-parser-v3`) | 2.1.49 |
| PostgreSQL image | `postgres:18-alpine` |

- springdoc and swagger-parser must use the same swagger-core version (now 2.2.55). springdoc 3.2.1 and later need swagger-core 3, which swagger-parser 2.1.49 does not use. This is why the project is on Boot 4.1 and not 4.2. Upgrade them together.
- Use the Alpine PostgreSQL image. The Debian one rejects the old time zone name `Asia/Calcutta`, which Java sends on some Windows machines.
- Spring Boot manages all other versions. Do not set them by hand.

## Architecture

One Spring Boot application, packaged by feature under `com.flowguard`:

- `auth`: register, login, users, JWT, security configuration
- `project`: projects, ownership check
- `discovery`: file upload, safe parsing, following references, endpoint extraction. Depends on `project`, never the other way round
- `scan`: scan engine, score calculator, scans, findings. `scan.rule` holds `SecurityRule` and the rules
- `report`: report API
- `common`: global exception handler, shared errors

Conventions:

- Within a feature: controller, service, repository, entity, dto. Add only what is needed.
- Use DTOs at the API boundary (never return entities), constructor injection, input validation and one global exception handler.
- Errors use `ProblemDetail`. Throw `BadRequestException` (400), `NotFoundException` (404) or `ConflictException` (409) from `common`. `common` never imports a feature package.
- Get the caller with `CurrentUser.from(jwt)`. Check access with `ProjectService.findReadable` (owner or ADMIN) or `findWritable` (owner only). Do not repeat ownership checks elsewhere.
- Lists take `PageQuery` and return `PageResponse`.
- Flyway owns the schema and Hibernate only validates it. Each phase adds its own migration. Never edit a migration that has been committed.
- Every rule is its own class implementing `SecurityRule`. Spring injects all of them into the scan engine, so a new rule needs no engine change.
- Rules run on the parsed OpenAPI document from `api_specs`, not on the endpoint tables, because those do not store input limits or response schemas.

## Security

- Analyse the uploaded file only. Never call the scanned API or fetch a remote reference.
- Accept only `.json`, `.yaml` and `.yml` up to 2 MB, and check that the content is OpenAPI 3.0 or 3.1. swagger-parser 2.1.49 cannot read 3.2.
- Reject a file with any `$ref` that does not start with `#/`, and keep the parser's own reference resolving off.
- Follow internal references (`#/components/...`), including nested schemas and circular ones. Track visited references so that a circular schema cannot loop forever. Use `RefResolver`: `resolve` for one reference, `resolveAll` for a schema and everything nested in it.
- `OpenApiParser` is the only way to parse a file. `DocumentChecker` limits the size after YAML aliases are expanded ("billion laughs"), and swagger-parser gets the checked data, not the original text.
- Do not skip parts of a file silently. Report them in `ParsedSpec.warnings`.
- Hash passwords with BCrypt. Public registration always creates a USER.
- Login gives one 1-hour JWT and no refresh token. Use Spring Security's own JWT support, not a separate library.
- Someone else's project, scan or report returns 404, not 403, so its existence is not revealed.
- ADMIN has read-only access to all projects, scans and reports, and gets 403 when changing someone else's project. The first admin is promoted with a SQL command documented in the README.
- `JWT_SECRET` signs the tokens: at least 32 random bytes in Base64. It has no default, so the app will not start without it. Tests use their own value in `src/test/resources/config/application.yml`.
- Secrets live in environment variables. Commit `.env.example`, never `.env`.

## Database

| Table | Main columns |
|---|---|
| `users` | id, email (unique, lower case), password_hash, role, created_at |
| `projects` | id, owner_id, name, description, created_at |
| `api_specs` | id, project_id, file_name, content, uploaded_at |
| `endpoints` | id, spec_id, path, method, auth_requirement (`REQUIRED`, `OPTIONAL`, `NONE`) |
| `endpoint_parameters` | id, endpoint_id, name, location, type, required |
| `scans` | id, spec_id, risk_score, created_at |
| `findings` | id, scan_id, endpoint_id (nullable), rule_id, severity, reason, suggested_fix, owasp_category |

Each upload adds an `api_specs` row and a scan uses the latest one, so old reports stay accurate. `endpoint_id` is null when a finding is about the whole API.

## API

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Create a USER |
| POST | `/api/auth/login` | Get a JWT |
| POST | `/api/projects` | Create a project |
| GET | `/api/projects` | List my projects (all projects for an ADMIN), paginated |
| GET | `/api/projects/{id}` | View one project |
| POST | `/api/projects/{id}/spec` | Upload an OpenAPI file |
| GET | `/api/projects/{id}/endpoints` | View extracted endpoints |
| POST | `/api/projects/{id}/scans` | Run a scan; returns its id and score |
| GET | `/api/projects/{id}/scans` | List past scans, paginated |
| GET | `/api/scans/{id}/report` | Read the report, paginated, optional `severity` filter |

## Rules and score

| Rule | Severity | OWASP API Security Top 10 (2023) |
|---|---|---|
| Endpoint has no authentication | HIGH | API2 Broken Authentication |
| Server URL uses HTTP | HIGH | API8 Security Misconfiguration |
| API key in the query string | MEDIUM | API2 Broken Authentication |
| Inputs without limits or validation | MEDIUM for a body, LOW for parameters | API4 Unrestricted Resource Consumption |
| Response exposes sensitive fields | HIGH | API3 Broken Object Property Level Authorization |

Risk score = min(100, 10 × HIGH + 4 × MEDIUM + 1 × LOW)

Known limits to document: large APIs reach 100 more easily, and endpoints that are public on purpose, such as login, are still flagged for no authentication. The reason text asks the user to confirm that it is intentional.

## Testing

- JUnit tests for every rule: one case that finds the issue and one that does not.
- Mockito tests for services.
- Testcontainers tests for login, ownership and the full scan flow. Import `TestcontainersConfiguration`.
