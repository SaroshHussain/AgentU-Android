# AgentU Android backend API contract

**Status: Proposal for review by the Java Spring Boot team.** The operation names below identify Android configuration keys. The team must confirm the deployed URL, paths, authentication behavior, and JSON schema before enabling live access.

The backend serves the account-scoped `GET /api/dashboard` response. Android
uses `POST /api/sync` through `REFRESH_CLASSROOM` and `POST /api/jobs/sync`
through `REFRESH_JOBS` when connected to the Spring Boot backend.

The backend also exposes the Android notes flow at `POST /api/notes`,
`GET /api/notes/generation?operationId=<task-id>`, and
`POST /api/notes/drive-retry` with `{"noteId":"<uuid>"}`. The Drive adapter
returns a Drive link after a successful upload in the `google-oauth` profile.
The default profile reports demo saves as local-only.

## Client configuration

Supply these settings in `agentu.local.properties` at the Android project root or as Gradle properties in the build environment. Gradle properties take precedence.

| Property | Expected value |
| --- | --- |
| `agentuBackendUrl` | Approved HTTPS base URL ending in `/`, including the API prefix if applicable |
| `agentuBackendRoutes` | Optional override for the included Spring Boot route map. Use semicolon-separated `OPERATION=relative/path` entries |
| `agentuGoogleServerClientId` | Approved **public** Google OAuth web application client ID for Spring Boot |
| `agentuGoogleScopes` | Optional override for the included Google scopes. Use space-separated, approved scopes including `openid` |

Routes use relative path segments composed of letters, digits, underscores and hyphens. Confirm routes with that shape or update the mapper after agreement. Leading slashes, URL overrides, query text and dot segments are rejected. Each configured key must be supplied once. Android requires routes for exchange, sign-out, dashboard, job refresh, and note generation and retry. A debug build opens the connection preview when live configuration is incomplete. The Retrofit client uses HTTPS, ignores redirects, does not replay mutation requests automatically, and applies a per-call timeout.

Demo mode uses its original Room database. The live repository holds an account-scoped snapshot in memory and retains its last successful response while that process and session remain active. Closing a live session or restarting the process discards the snapshot and bearer. The Android app keeps Google codes and backend access tokens out of SharedPreferences and Room.

## Proposed authentication and session operations

| Configuration key | Method | Request | Success |
| --- | --- | --- | --- |
| `AUTH_EXCHANGE` | POST | JSON `{"serverAuthCode":"<one-time Google code>"}` | 200 with `{"accessToken":"<server-issued bearer>","expiresAt":"2027-01-01T12:00:00Z","userId":"<stable opaque user id>"}` |
| `SESSION` | GET | Bearer header | 200 with the session model above. The token may be omitted for this operation |
| `SIGN_OUT` | POST | Bearer header | 204. Revoke the AgentU session and detach its device registrations |

Use `Authorization: Bearer <server-issued bearer>` for every operation after exchange. Google Play services obtains consent for the approved scopes and returns a one-time code for the configured server client ID. Spring Boot exchanges it, validates the Google identity and approved scopes, and issues its own short-lived session. Confirm issuer, audience, expiry, subject binding, consent behavior and account-switching behavior with the backend and Google project owners. Spring Boot owns Google refresh tokens, client secrets and Google API access. Session expiry or HTTP 401 returns the Android app to sign-in. The client clears its session immediately on sign-out and attempts server revocation if reachable.

## Proposed dashboard and list operations

Dates use ISO 8601 UTC instants. IDs are nonempty opaque strings, stable across syncs. Lists are JSON arrays, including an empty array when no records are available.

| Configuration key | Method | Request | Success |
| --- | --- | --- | --- |
| `DASHBOARD` | GET | Bearer header | 200 with `{ "refreshedAt": null, "jobs": [], "courses": [], "assignments": [], "materials": [], "notes": [] }` |
| `JOBS` | GET | Bearer header | 200 with an array of Job objects |
| `REFRESH_JOBS` | POST | Bearer header | 204 after accepting a Gmail refresh |
| `COURSES` | GET | Bearer header | 200 with an array of Course objects |
| `ASSIGNMENTS` | GET | Bearer header | 200 with an array of Assignment objects |
| `MATERIALS` | GET | Bearer header | 200 with an array of Lecture Material objects |
| `NOTES` | GET | Bearer header | 200 with an array of Note objects |

The current live repository uses the complete dashboard response to update the three tabs together. Refresh on Home or Assignments requests Classroom sync when the required scopes and route are configured, then fetches the snapshot. Refresh on Jobs requests extraction, then fetches the latest available snapshot. The separate list interfaces support agreed future pagination or incremental updates. Confirm payload limits, pagination and job-refresh completion semantics before activation. Return `refreshedAt` as the last successful server sync or JSON null before the first sync.

| Object | Fields |
| --- | --- |
| Job | `id`, `title`, `company`, `type`, `receivedAt`; optional `location`, `summary`, `skills`, `originalEmail` as display text, and `applyUrl` as HTTPS or null |
| Course | `id`, `name`. Keep display names unique within the user’s snapshot for the current course filter |
| Assignment | `id`, `title`, `courseId`, `dueAt` as timestamp or null, and `submitted` as a JSON boolean. Android computes overdue and due-soon status from the deadline |
| Lecture Material | `id`, `courseId`, `fileName`, `title`, `mimeType`. The supported types are `application/pdf` and `application/vnd.openxmlformats-officedocument.presentationml.presentation` |
| Note | `id`, `title`, `courseId`, `sourceFile`, `createdAt`, `content` object, `driveStatus` as `LOCAL`, `FAILED`, or `SAVED`, and optional HTTPS `driveUrl` |
| Note content | `overview`, `concepts`, `definitions`, `example`, and `summary` as display text |

All referenced course IDs must exist in the dashboard’s course list. Spring Boot must scope reads and mutations to the authenticated user.


## Assignment details and solution documents

All assignment paths require the same AgentU bearer as the dashboard. The backend checks that the assignment belongs to the authenticated student.

| Method | Path | Success |
| --- | --- | --- |
| GET | `/api/assignments/{id}` | Instructions, Classroom link, and attachments for that assignment |
| POST | `/api/assignments/{id}/solution` | Start or resume generation, or return the status of an existing solution |
| GET | `/api/assignments/{id}/solution` | `{ "status": "QUEUED" }`, `RUNNING`, `DONE`, or `FAILED` |
| GET | `/api/assignments/{id}/solution/document` | Word document when generation is complete |

The detail response includes `id`, `instructions`, optional `attachmentText`, optional `classroomUrl`, and an `attachments` array whose entries contain `title`, `contentType`, and `url`. The app resolves these paths under the configured `ASSIGNMENTS` route. Opening details does one request. Pressing Generate solution starts the background task, and a ready document opens Android’s file picker.

## Proposed note and device operations

| Configuration key | Method | Request | Success |
| --- | --- | --- | --- |
| `GENERATE_NOTES` | POST | `{"materialId":"<lecture id>"}` | 200 or 202 with a Generation object |
| `GENERATION_STATUS` | GET | Query parameter `operationId` | 200 with the current Generation object |
| `RETRY_DRIVE` | POST | `{"noteId":"<note id>"}` | 200 with the updated Note object |
| `REGISTER_DEVICE` | POST | `{"token":"<FCM registration token>","platform":"ANDROID","enabled":true}` | 204 for idempotent upsert. `enabled:false` removes or disables the association for the authenticated session |

A Generation object has `status` of `QUEUED`, `RUNNING`, `SUCCEEDED`, or `FAILED`, an `operationId` while queued or running, and a full `note` on success. The Android client polls while a user-initiated request is active, with a bounded polling window. A timeout leaves server work potentially running. Confirm polling limits, cancellation, and server-side handling of overlapping generation requests for the same user and lecture. The retry operation must be safe to repeat.

Keep FCM auto-initialization off for demo mode. Supply the approved Firebase Android configuration through the normal Google Services build setup when enabling live push. The Android app requests and sends a token only during a live session with reminders enabled and OS permission granted. Use data-only messages containing `type=assignment_reminder` and `userId=<recipient id>`. Android checks the active user and opt-in before posting a generic reminder. Spring Boot owns the FCM sending credentials, device association, retries and notification scheduling.

## Automatic study notes

`GET /api/courses/{courseId}/automatic-notes` returns the active student's rule and 10 most recent runs for that course. `PUT` to the same path sets the rule with `{"enabled":true}` or `{"enabled":false}`. Both methods require the AgentU bearer and return `enabled`, `googleConnected`, and `runs`. A run returns `courseId`, `title`, `status`, `noteId` when available, and `queuedAt`. The dashboard also returns up to five recent runs as `automationRuns`. Older servers can omit the field.

Enabling applies to supported lecture materials discovered on subsequent Classroom syncs. Existing files and assignment attachments stay on the manual workflow. Disabling skips queued work. Work already started may finish. The notes generation and Drive services reuse the existing note and file when the same material is processed twice. Background sync uses the existing Classroom freshness window. Google grants stay server-side and must be reconnected after server restarts.

## Errors and contract approvals

Proposed error envelope: `{"code":"<stable machine code>","message":"<human-readable message>","requestId":"<correlation id>"}`. Use 400 or 422 for invalid inputs, 401 for absent or expired auth, 403 for missing access, 404 for missing resources, 409 for conflicting operations, 429 for throttling, and 5xx for transient server errors. Android currently treats the HTTP status as authoritative and does not display raw error bodies.

Before activation, confirm final paths and methods, JSON examples and timestamp rules, maximum dashboard size or pagination, OAuth client IDs and allowed scopes, sign-out and token revocation, asynchronous generation behavior, Drive retry, and FCM registration and delivery in a staging environment.

## Platform references

- [Android Google authorization and server auth codes](https://developer.android.com/identity/authorization)
- [Firebase Cloud Messaging for Android](https://firebase.google.com/docs/cloud-messaging/android/get-started)
- [Retrofit 3.0.0 release](https://github.com/square/retrofit/releases/tag/3.0.0)
