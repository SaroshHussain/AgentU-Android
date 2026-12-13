# AgentU — AI Classmate Who Does Boring Work
```bash
./gradlew assembleDebug
adb install -r --user 10 app/build/outputs/apk/debug/app-debug.apk
```
AgentU is a native Android student productivity app. It organizes job opportunities, assignment deadlines and study notes in a single dashboard. The default build uses sample university data stored on the device.

## Run the demo

1. Open the project root in Android Studio and let Gradle sync. Install Android SDK 37 if prompted. The app supports Android 8.0 (API 26) and later.
2. Select the `app` run configuration and launch it on a device or an emulator.
3. Select **Continue in demo mode**. No Google account, Firebase configuration or backend URL is required.
4. Select **Connect accounts** to review the Gmail, Classroom and Drive permissions. Demo mode keeps those services disconnected.
5. Search Jobs by title or company, filter jobs by opportunity type, open an assignment for its course materials, combine course and status filters in Assignments, and generate Study Notes from a sample PDF or PowerPoint file. Select the sample ZIP to see file validation. The Home bell lets you opt in to reminders and send a local test reminder.
6. Turn off connectivity and reopen the app to see the offline banner and cached demo data. Your demo session, demo notes and reminder preference persist across restarts.

## Run with Google Workspace

1. Enable Gmail, Classroom, and Drive in the Google Cloud project. Configure the OAuth consent screen and register the Android application ID `com.agentu.app` with the SHA-1 of the certificate signing your Android build. Add your Google account as a test user if the consent screen is in testing.
2. Run the Spring Boot backend with its `google-oauth` profile and make it available to the device over trusted HTTPS.
3. Create `agentu.local.properties` in the Android project root and add the two settings below. Use the public OAuth **Web application** client ID for the same Google Cloud project as the Android client. For CI, supply the same values as Gradle properties.

   ```properties
   agentuBackendUrl=https://your-backend.example/
   agentuGoogleServerClientId=your-web-client-id.apps.googleusercontent.com
   ```

4. Rebuild and run the app. On the sign-in screen, select **Continue with Google**, review **Connect accounts**, and grant the permissions you want. Check the connection status from the profile icon on Home under **Connected Google Services**.
5. Use **Refresh** on Home or Assignments to import Classroom data, and refresh Jobs to scan Gmail. The backend saves generated notes to Drive when Drive permission is granted. Use the note's retry action to retry a failed save.
6. AgentU encrypts the backend bearer with Android Keystore and validates it on the next launch. Sessions last eight hours by default; signing out removes the saved bearer.

The default routes target the Spring Boot backend. Override
`agentuBackendRoutes` or `agentuGoogleScopes` for deployments with different
paths or permissions. The notes generator currently uses sample output.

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
| Implemented on-device | Native splash, encrypted live-session restoration and sign-out, dashboard navigation, job and note search, assignment filters and deadline calculations, Markdown-rendered study notes, input validation, Room storage, offline indicators and Android test reminders. |
| Demo data and simulations | Sample Gmail opportunities and email text, Classroom courses and assignments, lecture files, study note generation, and Google Drive save status and retry. Demo refresh updates the local refresh timestamp. |
| Ready for configuration | Android Google consent, Gmail job sync, Classroom import, and Drive note upload through the Spring Boot backend. |
| Pending live integration | Firebase registration and push delivery, background sync preferences, and production AI note generation. |

The UI uses Java, XML, Material Design 3, ViewBinding, Activities and Fragments. ViewModels expose LiveData, the job, assignment and note lists use dedicated ListAdapters with DiffUtil, and the demo repository persists records in Room. SharedPreferences stores local session and reminder flags.

See the [requirements tracker](docs/REQUIREMENTS_TRACKER.md) for the MAD and SCD verification record and the [backend contract](docs/BACKEND_API_CONTRACT.md) for the integration handoff.