# AgentU development plan

The [MAD proposal](ProjectProposal_GroupNo08_AgentU.pdf) defines the Android experience. Sections 7–9 specify the core functions, mandatory Android requirements and eight wireframes. The [SCD report](Assignment_3_Theory%20(1).docx) defines FR1–FR10 and the Google API, AI strategy and reminder responsibilities of the separate backend.

| Phase | Deliverable | Acceptance |
| --- | --- | --- |
| 1. Foundation | Native splash, demo session, Material theme, four destinations and repository-backed Home | Launch in Android Studio, enter demo, refresh, switch tabs, rotate, sign out and verify relaunch behavior. Pause for visual approval. |
| 2. Agent interfaces | Job list/details, assignment tracker, notes library, lecture selection and viewer | Exercise lists, search, course/status filtering, supported and unsupported file selection, simulated generation and detail/back navigation. |
| 3. Android functionality | Room metadata and last sync, lifecycle/state restoration, connectivity and notification channels | Verify restart/offline cache, filters after recreation, failure feedback and permission handling. |
| 4. Backend preparation | Retrofit contracts and environment, source switching, OAuth and FCM preparation | Confirm schemas, auth/scopes, pagination, statuses, generation and retry semantics with Spring Boot team before live activation. |
| 5. Final verification | Debug build, unit tests, lint and device QA | Exercise small and wide screens, enlarged type, orientation changes, offline data and live flows where configured. |

The proposal's dashboard establishes the order of the Home screen: greeting, sync, counters, agent links, then recent items. The login retains the three agent introductions and privacy notice. Job Details, assignment filters, notes search, lecture selection and structured note viewing follow the remaining wireframes in Phase 2.

Backend agreements include token exchange and session expiry, least-privilege scopes, dashboard/refresh semantics, jobs and original message links, course and assignment states including missing deadlines, lecture MIME types, asynchronous note generation, Drive retry and FCM token registration. The backend owns API keys, Google service calls, scheduled synchronization and AI processing.
