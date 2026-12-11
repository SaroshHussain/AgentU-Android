# AgentU — AI Classmate Who Does Boring Work

AgentU is a native Android student productivity app. It organizes job opportunities, assignment deadlines and study notes in a single dashboard. The default build uses sample university data stored on the device.

## Run the demo

1. Open the project root in Android Studio and let Gradle sync. Install Android SDK 37 if prompted. The app supports Android 8.0 (API 26) and later.
2. Select the `app` run configuration and launch it on a device or an emulator.
3. Select **Continue in demo mode**. No Google account, Firebase configuration or backend URL is required.
4. Select **Connect accounts** to review the Gmail, Classroom and Drive permissions. Demo mode keeps those services disconnected.
5. Search Jobs by title or company, filter jobs by opportunity type, open an assignment for its course materials, combine course and status filters in Assignments, and generate Study Notes from a sample PDF or PowerPoint file. Select the sample ZIP to see file validation. The Home bell lets you opt in to reminders and send a local test reminder.
6. Turn off connectivity and reopen the app to see the offline banner and cached demo data. Your demo session, demo notes and reminder preference persist across restarts.

## Build and test

From the project root on Windows with Android Studio's compatible JDK selected:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:lintDebug
```

Connect one device or start an emulator before running instrumentation. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Implementation status

| Status | Functionality |
| --- | --- |
| Implemented on-device | Native splash, session persistence and sign-out, dashboard navigation, job and note search, assignment filters and deadline calculations, input validation, Room storage, offline indicators and Android test reminders. |
| Demo data and simulations | Sample Gmail opportunities and email text, Classroom courses and assignments, lecture files, study note generation, and Google Drive save status and retry. Demo refresh updates the local refresh timestamp. |
| Ready for configuration | Retrofit and DTOs, contract-gated repository selection, app-side Google authorization code exchange and Firebase device token registration. |
| Pending live integration | Approved Spring Boot staging URL and routes, configured Google client, Firebase project, and end-to-end Gmail, Classroom, notes generation, Drive, scheduled reminders and push delivery. |

The UI uses Java, XML, Material Design 3, ViewBinding, Activities and Fragments. ViewModels expose LiveData, the job, assignment and note lists use dedicated ListAdapters with DiffUtil, and the demo repository persists records in Room. SharedPreferences stores local session and reminder flags.

See the [requirements tracker](docs/REQUIREMENTS_TRACKER.md) for the MAD and SCD verification record and the [backend contract](docs/BACKEND_API_CONTRACT.md) for the integration handoff.