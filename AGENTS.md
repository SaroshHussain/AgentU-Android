# AgentU development instructions

- Use Java, XML, Material Components, ViewBinding and Gradle Kotlin DSL. Keep `com.agentu.app` and minSdk 26.
- Follow the MAD proposal for the mobile flows and the SCD report for backend behavior. See `docs/DEVELOPMENT_PLAN.md` and `docs/REQUIREMENTS_TRACKER.md`.
- Keep presentation in Activities, Fragments and adapters, UI state in ViewModels with LiveData, and data access in repositories backed by mock data, Room or Retrofit. Observe with the fragment view lifecycle and release binding in `onDestroyView` if retained.
- Store non-sensitive preferences in SharedPreferences. Keep OAuth credentials and server secrets out of the app. Live services require approved contracts, per-user data isolation and HTTPS.
- Label demo data and authentication honestly. Keep Spring Boot, Google API orchestration, AI processing and scheduled deadline checks on the backend.
- Use string, color and dimension resources. Check system insets, font scaling, touch targets and back navigation for every screen.
- Run `gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` after each major change. Verify on-device when available and record verification gaps in the tracker.
