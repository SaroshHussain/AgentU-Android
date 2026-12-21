# AgentU requirements tracker

The MAD proposal supplies the mobile requirements. SCD FR1–FR10 describe the system behavior. Phase 5 completes the Android demo and verifies its behavior on an API 37 emulator. Live integrations require approved backend, Google and Firebase configuration.

| Requirement | Phase and implementation | Verification |
| --- | --- | --- |
| MAD 1 and SCD FR1. Splash, login, session, sign-out, Activities, four Fragments and correct navigation | Phase 1 implements native splash, local demo session and primary destinations. Phase 2 adds Job Details, Generate Notes and Notes Viewer with fragment back-stack navigation. Phase 4 adds a configuration-gated Google authorization and server exchange path. | Device checks cover entry, relaunch, tab state, Back and sign-out. |
| Home dashboard. Greeting, profile, notification entry, manual refresh, timestamp, counters, upcoming and recent items | Phase 1 uses DashboardViewModel and MockDashboardRepository. The notification entry opens reminder preferences and can post a local test notification. | Unit tests cover dashboard selection and local refresh. Device checks cover rendering and actions. |
| SCD FR2–FR3. Detect Gmail opportunities and show extracted company, title, requirements, summary, skills, location and application link | Phase 2 implements title/company search, refresh, job details, sample email viewing and HTTPS careers links with missing-link feedback. Live job data and refresh are wired through Retrofit when the approved backend is configured. | Unit and device checks cover search and list/detail navigation. |
| SCD FR4–FR6 and FR10. Google Classroom course/assignment sync, deadline status, automated FCM reminders and scheduled checks | Phase 2 implements course and status filters, course-scoped counters and deadline sorting. A three-day window classifies due-soon work. Phase 3 adds the local reminder channel and the Firebase receiver. The server owns scheduled checks. | Unit tests cover deadline boundaries. Device tests cover course/status combinations. |
| SCD FR7–FR9. Lecture discovery, supported-file selection, structured notes generation and Google Drive save/open/retry | Phase 2 implements a searchable library, course and file selection, PDF/PPTX validation, simulated generation and a structured viewer. Drive status and retry are simulated. Generated notes and their demo Drive state persist in Room. | Unit and device tests cover validation, generation success/failure and demo Drive retry. |
| MAD 2. Input handling and validation | Phase 2 implements job and notes search, course and status filters, and lecture validation. | Covered by unit and device tests. |
| MAD 3. Persistent storage | Phase 3 persists jobs, assignments, complete notes and last refresh in Room. SharedPreferences stores the demo session and reminder opt-in. | Database reopen and offline relaunch are covered by Phase 3 checks. |
| MAD 4. RecyclerView with independent ListAdapter, ViewHolder and DiffUtil per module | Separate Jobs, Assignments and Notes adapters bind immutable demo records through DiffUtil. | Lists exercised on-device. |
| MAD 5. Device and external API features | Phase 2 adds browser-safe HTTPS actions. Phase 3 adds connectivity monitoring, Android notification permission and channel handling, a local test reminder, and a Firebase data-only message receiver. | Phase 4 adds gated Firebase token registration and account-scoped delivery. Firebase project configuration and live delivery tests remain pending. |
| MAD 6. Responsive Android layouts | Phase 1 uses scroll containers, width constraints, dp/sp styling, system insets and reusable cards. Phase 5 makes the filter header scroll independently to reserve room for results in short windows. | Device and visual checks tracked below. |
| MAD 7. Activity and Fragment lifecycle | Phase 1 retains selected tab and ViewModels across rotation and observes using the view lifecycle. Phase 2 saves selections. Phase 3 restores filters from Activity state, binds connectivity monitoring to the active lifecycle, and serializes Room I/O off the UI thread. | Device recreation checks tracked below. |
| Non-functional. Security and privacy | Demo uses local fixtures. Live integration requires HTTPS, least-privilege OAuth, secure token handling, per-user isolation and server-side secrets. | Phase 4 contract and configuration review. |
| Non-functional. Performance, reliability, usability and maintainability | Repository-backed presentation, consistent Material hierarchy, local demo refresh and session failure feedback in Phase 1. Phase 3 adds cached offline data, loading and retry feedback. Phase 4 handles backend errors and retains the active live session’s last successful snapshot in memory. | Build and lint in each phase. Test cached and degraded conditions in Phase 3 onward. |
| Non-functional. Scalability and scheduled work | Redis, queues, Spring Async and scheduling belong to the backend team. | Validate Android handling of asynchronous responses once the API is available. |

## Phase 1 verification

- Android Studio Gradle sync and `:app:assembleDebug` passed. The APK is in `app/build/outputs/apk/debug/`.
- `:app:testDebugUnitTest` passed all 3 tests. Coverage includes pending counts, date-ordered previews and the mock refresh timestamp.
- `:app:connectedDebugAndroidTest` passed all 3 tests on Medium Phone API 37. Coverage includes destination selection, Activity recreation, Back to Home, the visible job counter and refresh feedback.
- `:app:lintDebug` passed with 0 errors and 21 warnings. Remaining warnings cover newer dependency versions, framework attributes on older API levels, drawable compatibility and unused starter resources.
- Emulator smoke checks passed for demo sign-in, all three dashboard counters, refresh, the notification entry, agent navigation, Back, force-stop/relaunch, sign-out and signed-out relaunch. Refresh and the Notes preview also worked with airplane mode on and Wi-Fi off.
- The Home layout was checked at the emulator’s default size and at 840 × 1850 pixels with the same density. The compact check covered the greeting, agent section and all three counters.
- API 26 is the configured minimum. Runtime verification in this phase used API 37.


## Phase 2 verification

- Android Studio Gradle sync, debug resource linking, APK assembly and lint passed.
- All 10 JVM tests and 8 instrumentation tests passed on the API 37 emulator. Coverage includes job/notes filtering, assignment deadline boundaries, list/detail Back behavior, lecture selection after recreation, file rejection, generation success/failure and simulated Drive retry.
- Lint reported 0 errors and 15 warnings. Remaining warnings concern dependency updates and unused starter resources.
- The demo generation and Drive state are held in memory until Room is added. Live Gmail, Classroom, Google Drive, Firebase and Spring Boot integration are outside this phase.
- Emulator UI smoke checks passed for job search, Job Details, sample email viewing, combined assignment filters, ZIP rejection, and opening newly generated notes after switching to a supported PDF.

## Phase 3 implementation notes

- Room seeds the demo records atomically once, then reads SQLite on subsequent launches. Refresh records the time of the local demo refresh. Notes content, deadline dates, and simulated Drive statuses survive a cold start.
- Connectivity checks distinguish a validated network from offline mode. The app shows local data in both cases. Cached data stays visible during refresh and when a refresh fails.
- Notifications are opt-in from Home. The device can post a local test reminder without Firebase configuration. Phase 3 introduced the FCM service and disabled Firebase auto-init. Phase 4 requires an active live session and a matching recipient for remote reminders. The local test reminder works in demo mode.

## Phase 3 verification

- Android Studio Gradle sync and the debug APK build passed. All 10 JVM tests and 9 instrumentation tests passed on the API 37 emulator. The Room test closed and reopened a separate SQLite file and checked jobs, assignment deadlines, note content, demo Drive status, and the refresh timestamp.
- The final build, JVM suite and lint passed after updating the network callback to use the reported capabilities. Lint reported 0 errors and 16 warnings for dependency versions and starter resources.
- On the emulator, disabling Wi-Fi and mobile data displayed the offline banner. Force-stopping and relaunching AgentU while offline preserved the demo session, last refresh time and a newly generated IPv4 Subnetting note.
- The Android permission prompt and local notification delivery passed. The assignment reminder channel posted the test message after permission was granted, and the reminder opt-in persisted after a process restart. Live FCM delivery awaits configuration.

## Phase 4 preparation

- [Backend API contract](BACKEND_API_CONTRACT.md) lists proposed wire formats and required operations. Base URL, routes, public Google client ID and scopes are explicit build settings. Live testing depends on the Spring Boot team confirming the contract and provisioning a staging configuration.
- Demo builds use the Room-backed sample repository. A successful configured Google code exchange selects the Retrofit-backed repository for that process-scoped session. Live records and access tokens stay in memory and are discarded on sign-out or process restart.
- Firebase auto-init stays off. Device registration requires Firebase configuration, a live session, reminder opt-in and Android notification permission. A data-only push is displayed only if its recipient matches the active user. Pushes are ignored whenever there is no active live session, including after a process restart until the user signs in again.

## Phase 4 verification

- Debug APK assembly, all 14 JVM tests, all 9 API 37 instrumentation tests, and lint passed. Lint reported 0 errors and 17 warnings for dependency versions and starter resources.
- Fixture-based Retrofit tests verified required HTTPS routing, configuration rejection, JSON request/response mapping, 401 handling, and retention of the last successful live snapshot after a failed refresh.
- The emulator smoke check verified that Google authorization is disabled without configuration and demo sign-in opens the Room-backed job list.
- Live Google consent, Spring Boot requests and Firebase delivery require approved configuration. They were excluded from the fixture-based verification.

## Phase 5 verification

Reviewed the eight MAD proposal wireframes and mapped the SCD report's functional requirements to the demo and the backend contract.

| MAD requirement | Verification evidence |
| --- | --- |
| 1. Activities, Fragments and navigation | API 37 tests cover demo entry, primary destinations, list-to-detail navigation, Back and restored tab selection. |
| 2. Input handling and validation | JVM and device tests cover job and note search, combined assignment filters, empty results, unsupported ZIP, unreadable lecture errors and successful generation. |
| 3. Persistent local storage | The Room test reopens the SQLite file and checks jobs, assignments, generated notes, the last refresh and demo Drive status. |
| 4. RecyclerView adapters and ViewHolders | The three separate ListAdapter, ViewHolder and DiffUtil implementations are exercised by the on-device jobs, assignments and notes workflows. |
| 5. Device features and API integration | Connectivity and local Android reminders run on-device. Retrofit request and response handling is tested against fixtures. Live delivery and Google services await configuration. |
| 6. Responsive layouts | A device regression asserts that a 220 dp window leaves room for results below the scrollable search and filter controls. Emulator checks covered rotation, landscape scrolling, a 1600 × 2400 wide window and 1.3× font scale without clipped counters or overlapping controls. |
| 7. Activity and Fragment lifecycle | The device suite recreates the Activity, restores the selected tab and verifies that navigation and saved input still work. Manual checks covered rotation and process restart. |

Final Phase 5 verification:

- `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:connectedDebugAndroidTest` and `:app:lintDebug` all passed. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`.
- All 14 JVM tests and all 10 API 37 instrumentation tests passed. Lint reported 0 errors and 10 warnings, all for newer available dependency versions.
- Two defects found during Phase 5 verification were fixed. The Home counter cards used `match_parent` height inside a `wrap_content` row, so a freshly rendered counter could measure 0 px; they now use `wrap_content` with a 120 dp minimum. The refresh device test also raced the first layout pass, so it now waits for the counter TextViews to be laid out before asserting and clicking.
- Emulator smoke checks passed for demo sign-in, all four destinations, job and note list/detail with Back, combined assignment filters, notes generation and ZIP rejection, reminders, sign-out and signed-out relaunch, rotation, landscape scrolling, a 1600 × 2400 wide window, 1.3× font scale and airplane-mode offline caching.
- The assignment reminder opt-in persisted and the local test reminder posted to the notification channel after the Android 13+ notification permission was granted.
- Verification gaps: the approved Spring Boot staging configuration, Google consent, Firebase project and live FCM delivery were not available, so those paths remain fixture-tested only. Runtime checks used API 37; API 26 was not exercised on a device. File-picker rejection and generation paths are covered by instrumentation rather than a manual document-picker walkthrough, and TalkBack was not audited.

## Native visual redesign

- UI retains Java, XML, Material Design 3, and the existing session, Room and repository layers. Main destinations appear in the order Home, Assignments, Notes and Jobs.
- Dashboard statistics use repository data. Generate AI Notes opens the existing generation flow. Assignment Details shows the due date, computed status and available course-level material and notes. The current data model has no assignment-to-attachment relationship.
- Connect Accounts previews the scopes and service purposes. Demo continues with sample data. Google consent runs only when the project has configured OAuth and backend settings.
- Jobs combine the existing title/company search with an opportunity filter populated from repository results.
- The gradient U mark is a native vector. The generated [mascot](../app/src/main/res/drawable-nodpi/agentu_mascot.png) is reused in splash, login and dashboard. Built-in image generation prompt requested a friendly, isolated 3D white ceramic robot with a dark visor, cyan eyes, lavender details, a wave and a transparent background.
- Emulator walkthrough covered splash, login, account permissions, Home, assignments and their details, the notes library, generation, the viewer, jobs and their details, sample email and reminder settings. The compact check used an 840 × 1850 display override with 1.3× font scaling. An offline cold start retained the demo session and cached notes.
- Debug APK assembly, 14 JVM tests and 10 instrumented API 37 tests passed. Android lint reported 0 errors and 10 dependency update notices.

## Note tables and live coursework access

- Note viewer uses scrollable Markdown tables with wrapping cells. Older snapshots that lost the blank line before a table are covered by JVM regression tests.
- The Android debug build was installed on a Pixel 8. Live assignment verification depends on a Google exchange that returns the student coursework scope. The latest completed exchange during diagnosis reported courses, materials, and announcements access without coursework.
- Debug lint is blocked by existing API 28 font variation declarations in `dashboard_home.xml` with min SDK 26.

### Assignment details and solution download verification

- Transport tests cover scoped attachment metadata, solution start and polling routes, and validation of the DOCX download response.
- The live file picker and solution generation on a signed-in Android device require a backend with the assignment solution routes and a configured model.

### Live dashboard session selection (2026-12-16)

- A Google-ready build ignores saved demo sessions. Unconfigured debug builds label the sample dashboard before entry.
- Debug assembly and 24 JVM tests passed. On a Pixel 8 work profile, an in-place update from a demo session opened Google sign-in. The installed APK hash matched the build.
- Live verification remains open. The dashboard endpoint returned HTTP 530 (Cloudflare 1033). Once the tunnel is online, verify the new debug certificate registration, Google authorization, Classroom deadlines, Gmail jobs and saved notes. Lint still reports 13 existing API 28 font attribute errors with minSdk 26.

### ChatGPT email in Jobs (2026-12-19)

- Verified on the Pixel work profile that Home and Jobs omit the legacy ChatGPT application advice email. The opportunity count changed from 10 to 9 after the in-place update.
- Debug assembly, 25 JVM tests and debug lint passed. The backend source fix passed 97 tests on the backend branch and on the deployed revision with the fix applied.
- Live database removal and deployment remain pending because the backend restart invalidates active sessions. A live Gmail sync after deployment is still unverified.

### Generated table rendering (2026-12-19)

- Verified the saved Operating Systems “Assignment 1” note on the Pixel work profile. The table shows header and cell text, row backgrounds fill wrapped rows, wide tables scroll horizontally, and prose after the table appears outside the grid.
- Debug assembly, JVM tests, lint and the focused on-device table regression test passed. The full instrumentation suite could not compile because the existing `AgentWorkflowsTest` references removed `material` and `viewNotes` resource IDs.

### Excluded Classroom courses (2026-12-19)

- The remote dashboard omits Quran Seerah Fest (Fall 2025) and Qur’anic Studies (Quiz) & Seerah (Quiz), including assignments, materials and notes linked by course ID.
- The backend change skips per-course Google Classroom requests for these titles and filters older dashboard records. Debug assembly, JVM tests, lint and backend verification passed.
- Installed the updated APK on the Pixel work profile after wireless ADB reconnected. Verified that both courses are absent from the Assignments course picker and Notes folder list. Home showed 10 open tasks, matching 3 pending, 2 due soon and 5 overdue in Assignments.
- Live backend deployment remains pending.

### Automatic study notes

- Added a live-account setting in each course folder and recent automation activity on Home. The Spring Boot worker queues new supported lecture materials for opted-in courses and uses the existing note, PDF, Drive and notification flows.
- The Android build, JVM checks and lint pass. The backend integration test exercises opt-in, account isolation, repeat sync, skipped assignment attachments and automatic PDF save using the mock Classroom and Drive adapters.
- The automation APK is installed on the Pixel work profile. The live backend was restarted with the automation endpoints, and local and public health checks passed. Google requires the user to review its test-app warning before on-device automation and live Drive checks can finish.

### Saved note navigation and live bell

- Notes in a lecture folder open in the app viewer regardless of Drive save status. The viewer keeps its Open in Drive action.
- The signed-in Android app fetches notes-ready events from the backend bell and checks every 30 seconds while open. Each event opens the relevant note. Closed-app FCM delivery still requires Android Firebase configuration and a backend sender.
- Debug assembly, 29 JVM tests and lint passed. ADB verified that the updated APK is installed on the Pixel work profile. Interactive checks remain pending while the phone is locked.
