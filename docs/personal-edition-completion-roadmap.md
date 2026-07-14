# ResumePro Personal Edition Completion Roadmap（历史规划）

> 本文档记录早期阶段的规划与差距分析，部分内容已经实现、取消或改变方向。当前状态请以 [功能状态](feature-status.md) 为准。

## 1. Purpose and scope

This document turns the remaining gaps identified in the current project into an implementable delivery plan. It is the supplement to `personal-edition-implementation-plan.md`: that document describes the target product, while this one records the verified current state, remediation order, delivery boundaries, and acceptance criteria.

The goal is a trustworthy personal job-search workspace. A page, button, or mock response does not count as a delivered feature. A feature is complete only when it has a server-owned data model (where persistence is required), authorization, user-visible error handling, and automated verification.

### Explicitly out of scope

The following must not be implemented by this project or represented as available in its UI:

- Job crawling, scheduled job collection, or recruitment-site scraping.
- Multi-platform automatic application, automatic form filling, or automatic submission.
- Automatic application-status synchronization from email, recruitment sites, or other third parties.
- Commercial edition, teams, subscription, billing, payment, or entitlement management.
- MFA, Redis token blacklist, automatic backups, high-availability Redis/MySQL, and commercial deployment packages.

The permitted alternative is manual data entry. The browser extension, if delivered, may only save the job currently visible to the user after an explicit confirmation; it must not automate interaction with recruitment sites.

## 2. Verified baseline

### Delivered foundation

- Authentication UI, protected routes, refresh-based session restoration, and `GET /api/auth/me` are wired to the backend.
- Resume, application, dashboard, reminder, API-key, and model-configuration flows have backend endpoints and partial frontend integration.
- Application reminders support CRUD and are cascade-deleted with an application.
- API-key list responses are desensitized; encrypted key material is not returned to the browser.
- The rewrite, expansion, compression, and translation paths can call an OpenAI-compatible gateway through the backend.
- Frontend production build and backend test suite passed at the prior verification point.

### Architecture currently in use

```text
Vue pages -> Pinia app store -> mixed API layer
                               |- HTTP backend API for core domains
                               `- legacy localStorage implementation for many advanced domains

Spring Boot -> REST controllers -> services -> JPA/H2
             -> encrypted API keys + model configuration -> LLM provider
```

The mixed API layer is the central remaining architectural risk: server-backed and browser-local records can describe the same business domain without sharing a source of truth.

## 3. Gap inventory and priority

| Priority | Gap | Current evidence | Required outcome |
|---|---|---|---|
| P0 | AI resume analysis is simulated | `AiService.analyze` creates a random score and fixed suggestions | Real provider result with schema validation, deterministic fallback rules, and safe suggestion application |
| P0 | Connection tests are simulated | `ModelConfigService.test` and `ApiKeyService.test` generate success values locally | Real, bounded provider connectivity check with safe error mapping |
| P0 | Chat bypasses the backend | `app.ts` stores conversation locally and directly calls the model helper | Server-owned conversation, SSE streaming, retry/cancel behavior, no browser-side provider secret |
| P0 | PDF export is not a download | `ResumeService.export` returns a mock URL; frontend also uses browser print | Server-rendered PDF download with escaping, template selection, and export metadata |
| P0 | Resume import is browser-only PDF text extraction | No server upload, DOCX processing, file validation, or OCR degradation notice | Validated PDF/DOCX upload, extraction, persistent source document, and user confirmation flow |
| P1 | Advanced product modules remain local-only | Cover letter, versions, ATS, interview, offer, customization, A/B, review, skill-gap, translation, and data tools use legacy local storage | Incremental server migration for each domain, with user isolation and history |
| P1 | No local-data migration | Existing business records remain in browser storage | Idempotent import wizard and a post-import cleanup choice |
| P1 | Reminder experience is incomplete | CRUD exists but dashboard aggregation and notifications are absent | Due/overdue dashboard block and optional in-page Web Notifications |
| P1 | Browser extension is a legacy bridge page | `ExtensionBridge.vue` writes application data to local storage | Manifest V3 extension with explicit review and authenticated backend save endpoint |
| P2 | Test coverage is incomplete | No frontend unit/E2E framework or full cross-domain regression suite | Vitest, Playwright, backend integrations, and provider fakes |

## 4. Delivery principles

1. **Server data wins.** After a domain is migrated, `localStorage` may retain only UI preferences, unsaved drafts, or a migration staging payload. It must not remain the domain database.
2. **Do not convert a mock into a silent failure.** When no provider key is configured or a provider fails, use clearly labelled deterministic checks where possible; otherwise preserve input and show a retryable error.
3. **Every resource is user-scoped.** Service/repository queries must constrain by the authenticated user. Numeric primary keys cannot serve as authorization.
4. **AI results are suggestions, not commands.** Store source resume/version, model metadata, prompt version, timestamp, and user confirmation. Never let model JSON replace a resume record without an allow-listed field path.
5. **Introduce one durable domain at a time.** A large rewrite of `src/api/index.ts` is prohibited. Add an HTTP module, migrate one store action and page path, test it, then remove the old persistence for that domain.

## 5. Implementation sequence

```mermaid
flowchart LR
  A[Foundation already delivered] --> B[Real AI analysis and connection checks]
  B --> C[Server SSE chat]
  C --> D[Document import and PDF export]
  A --> E[Data migration and advanced-domain persistence]
  E --> F[Reminder dashboard and extension]
  D --> G[Full regression suite]
  F --> G
```

### Slice 1: Replace simulated AI behavior

**Objective:** All AI-labelled outcomes are either real provider results or clearly labelled rule-based results.

#### Backend changes

- Extend `LlmGatewayService` with a structured completion method that accepts a schema name and returns parsed JSON only after validation.
- Add a provider capability abstraction. OpenAI-compatible providers use `/chat/completions`; providers with a different API contract require a separate adapter rather than a misleading compatibility assumption.
- Replace `AiService.analyze` fixed/random suggestions with an analysis response schema:

```json
{
  "score": 0,
  "summary": "string",
  "suggestions": [
    {
      "id": "uuid",
      "priority": "high|medium|low",
      "title": "string",
      "reason": "string",
      "targetPath": "allowed JSON path or null",
      "proposedText": "string or null"
    }
  ]
}
```

- Validate score bounds, enum values, maximum suggestion count, text limits, and `targetPath` against an allow-list. Reject invalid model output as `AI_RESPONSE_INVALID`; never apply it.
- Persist analysis snapshots in `resume_analyses` with `resume_id`, `user_id`, source version/hash, response JSON, provider/model, status, and created time.
- Redesign `applySuggestion`: input is an analysis ID and suggestion ID. It loads the stored analysis for the current user, verifies the allowed path, copies the original resume to a new version or applies an explicit user-selected edit, then records the action.
- Implement a provider health probe used by both model-config and API-key tests. It must use the selected key/config, apply a short timeout, return measured latency, and expose only normalized outcomes: `AUTH_FAILED`, `RATE_LIMITED`, `UNAVAILABLE`, `TIMEOUT`, `INVALID_RESPONSE`, or `SUCCESS`.
- Remove `ThreadLocalRandom` from AI results, API-key tests, and model tests.

#### Frontend changes

- Show source information beside an analysis: provider/model, generated time, and "AI suggestion; review before applying".
- Change suggestion application UX to preview original/proposed text and require confirmation.
- Surface normalized provider errors with a retry button; do not claim that a request succeeded on a local mock.

#### Acceptance criteria

- A configured fake provider returns a schema-valid analysis that appears in the workspace.
- Invalid provider JSON does not alter a resume and presents a readable error.
- An API key never appears in local/session storage, API responses, browser error text, or application logs.
- A user cannot apply another user's analysis or suggestion by changing an ID.

### Slice 2: Move chat to backend SSE

**Objective:** Conversational AI has one session history and a streaming contract owned by the service.

#### Data model

```text
ai_conversations: id, user_id, resume_id nullable, title, created_at, updated_at
ai_messages: id, conversation_id, role, content, status, provider, model, created_at
```

`role` is `user`, `assistant`, or `system`; `status` is `complete`, `cancelled`, or `failed`. Persist only the bounded context window selected by model configuration.

#### API contract

| Method | Path | Behavior |
|---|---|---|
| POST | `/api/ai/chat/stream` | Creates/continues a conversation and sends SSE events |
| GET | `/api/ai/conversations` | Lists the user's conversations |
| GET | `/api/ai/conversations/{id}` | Returns messages for that conversation |
| DELETE | `/api/ai/conversations/{id}` | Deletes a user-owned conversation |

SSE events are `meta`, `delta`, `done`, and `error`. `meta` includes a server conversation ID before deltas begin. On cancellation or disconnect, save partial output as `cancelled` and never resend it as a new assistant message.

#### Frontend changes

- Replace `localStorage` chat initialization and direct model calls in the store with an SSE consumer using `fetch` + `ReadableStream` (Authorization header support is required; native `EventSource` is insufficient here).
- Disable duplicate sends, render partial assistant output, support cancellation with `AbortController`, and retry only the failed user message after explicit user action.
- Use the selected `resumeId` only when the user explicitly chooses to attach resume context.

#### Acceptance criteria

- Refreshing the browser restores conversation history from the backend.
- Cancelling a stream retains the visible partial reply and does not duplicate the user message on retry.
- A provider failure emits `error`, preserves user input, and leaks no provider response secrets.

### Slice 3: Complete document import and export

**Objective:** Resume source files and exports are real server-controlled documents.

#### Import

- Add `POST /api/documents/resume-imports` as `multipart/form-data`, accepting only PDF and DOCX up to 10 MB.
- Validate extension, declared MIME type, magic bytes, and extracted-content limits. Store using a generated UUID filename outside static web roots; retain original display name separately.
- Use PDFBox for text PDFs and Apache POI for DOCX paragraphs/tables/headings. Detect insufficient PDF text density and return `OCR_REQUIRED`; do not fabricate parsed content. OCR is a future optional local integration, not silently enabled.
- Return extraction preview and confidence warnings. The user must explicitly create or update a resume from the preview.
- Create `source_documents` metadata and clean physical files when their owning document is deleted.

#### Export

- Change `POST /api/resumes/{id}/export` to accept `templateId` and respond with a real `application/pdf` attachment (or an authenticated short-lived download endpoint).
- Render server-side HTML/CSS using a maintained PDF renderer. Escape all resume fields before HTML construction; embed fonts needed for Chinese text; test long-section pagination.
- Save export metadata only: resume/version/template, requested time, and checksum. Regenerate the binary on demand rather than retaining exports indefinitely.
- Remove browser `window.print()` as the product export implementation.

#### Acceptance criteria

- A valid DOCX and text PDF produce a user-confirmed import preview.
- A scanned PDF produces an OCR-required warning, not corrupt content.
- Invalid type, forged file header, and files over the limit are rejected.
- Downloaded PDF opens successfully, uses the selected template, and HTML-like resume text is rendered as plain text.

### Slice 4: Migrate local-only business domains

**Objective:** Every displayed personal-edition module stores user data on the backend or is explicitly marked unavailable.

Migrate in this order, because each step unlocks the next without broad API rewrites:

| Wave | Domains | Minimum server capabilities |
|---|---|---|
| 4A | Resume versions/templates, cover letters, ATS | CRUD, source resume snapshot, rule-based ATS, apply-as-new-version |
| 4B | Interview questions/reviews, offers | CRUD, filtering, transparent offer formula and manual inputs |
| 4C | Customization, A/B tests, skill gaps, resume reviews, translations | Analysis history, source linkage, delete/export, apply as a new resume/version |
| 4D | Data import/export | Authenticated complete export, validation report, idempotent import |

For each entity, require `id` (UUID for external APIs), `user_id`, source resource references, created/updated time, and a defined delete policy. Use DTOs rather than returning JPA entities for advanced modules.

#### Local-data migration

1. Detect legacy ResumePro storage keys after login.
2. Present record counts and a privacy notice. API keys are deliberately excluded.
3. Upload a size-limited JSON migration payload with a client-generated `migrationId`.
4. Validate server-side, import transactionally, return per-domain counts/warnings, and make duplicate migrations idempotent.
5. Ask the user whether to remove browser-local business records only after a successful import report.

#### Acceptance criteria

- Each migrated page reads, writes, refreshes, and re-authenticates against server data.
- Deleting an account-owned object cannot affect another account.
- Imported data does not produce duplicate records when the same `migrationId` is retried.
- No migrated business-domain API falls back to `localStorage` after successful migration.

### Slice 5: Complete reminders and constrained extension

**Objective:** Improve manual workflow support without introducing prohibited automation.

#### Reminders

- Add a dashboard query for pending reminders due today and overdue, excluding completed/cancelled records.
- Display reminder counts on application cards and a due/overdue panel on the dashboard.
- Offer Web Notification permission only from an explicit user action. Notifications are a best-effort page-open convenience; do not promise operating-system background reminders.

#### Extension

- Replace the legacy bridge page with a separate Manifest V3 extension package: popup, content script, service worker, and typed API client.
- Content script reads only user-visible job-page text after the popup command. Popup previews fields and permits editing/removal before save.
- Add a short-lived personal extension token flow; do not reuse website cookies and do not read recruitment-site cookies.
- Add `POST /api/personal/extension/jobs` with user scoping and a uniqueness rule on `user_id + normalized_job_url`.
- Permitted popup actions: Save job, Record manually applied, Check already saved. No background crawl, page navigation, form fill, or submit action.

#### Acceptance criteria

- Deleting an application deletes its reminders; completed reminders are excluded from overdue counts.
- The extension cannot save until the user reviews/accepts the preview.
- Extension requests carry only its own short-lived credential and never automate a recruitment website.

### Slice 6: Regression, security, and release readiness

| Layer | Required coverage |
|---|---|
| Backend unit tests | provider error mapping, schema validation, JSON-path allow-list, file validation, PDF escaping, reminder due calculation, offer formula |
| Backend integration tests | authentication refresh/logout, cross-user access denial, API-key desensitization, migration idempotency, upload/download, SSE error lifecycle |
| Frontend unit tests | HTTP token refresh/retry, form validation, SSE event parser, state transitions, reminder aggregation, calculation logic |
| E2E tests | register/login, create/import resume, configure fake model, analysis preview/apply, chat, application/reminder, PDF download, legacy migration |

All tests use a fake/local LLM provider. No automated test may call a billable external model.

## 6. Implementation notes by source area

| Source area | Required direction |
|---|---|
| `src/api/index.ts` | Keep legacy exports temporarily, but route migrated domains to small HTTP modules. Remove direct provider fetch helpers once chat and all AI actions are server-backed. |
| `src/api/localDb.ts` | Retain only migration discovery/staging and UI-only preferences. Delete sample business-data initialization from authenticated product flows. |
| `src/stores/app.ts` | Migrate store actions in domain waves; remove business-storage reads after each successful migration. Chat must no longer serialize to browser storage. |
| `AiService.java` | Replace random/mock analysis and score-only apply behavior with persisted, validated analysis/suggestion workflow. |
| `ModelConfigService.java`, `ApiKeyService.java` | Delegate test behavior to a real bounded gateway probe; remove simulated latency/balance. |
| `ResumeService.java` | Replace mock export link with a real server PDF response and a document import service. |
| `ExtensionBridge.vue` | Deprecate after a dedicated extension and backend endpoint are delivered; it must not write business data locally. |

## 7. Data deletion and privacy rules

- Resume deletion removes dependent versions, AI analyses, customizations, reviews, translations, and ATS results according to an explicit transactional policy. Applications retain a title snapshot when historical tracking must survive a deleted resume.
- Application deletion cascades to status history and reminders, but not independent saved jobs.
- API-key deletion removes encrypted material immediately; audit history may retain provider and timestamp but never a key or authorization header.
- Full data export contains only the current authenticated user's durable records and excludes encrypted keys. Imports are size-limited and validated like any external input.
- Logs contain request IDs and normalized error codes, not full resume text, API keys, bearer credentials, or uploaded document bodies.

## 8. Definition of done

The personal edition is ready only when all of the following are true:

- Core and advanced modules no longer use browser-local business storage as their durable database.
- All AI-labelled results are provider-backed or explicitly rule-based; simulated random results are absent.
- Chat streams from the backend and has recoverable, user-owned history.
- PDF/DOCX import and template PDF export work as actual server-managed document flows.
- Manual reminders and the confirmed-save extension work without prohibited crawl, apply, or status-sync behavior.
- Authentication, ownership checks, key desensitization, uploads, exports, migration, and critical user journeys are covered by automated tests.
- The UI and documentation do not advertise commercial, subscription, payment, MFA, Redis blacklist, automatic backup, job crawling, auto-apply, or automatic status synchronization features.

## 9. Recommended first implementation batch

Start with **Slice 1**. It removes current false-success behavior in the most visible and security-sensitive area, establishes the gateway error contract needed by chat and document parsing, and can be fully tested with a local fake provider. Then deliver Slice 2 and Slice 3 before migrating the advanced domains.
