# ApnaGhar

ApnaGhar is an Android real estate app for discovering homes, saving favorites, and publishing property listings.

## Features

- Browse and search property listings
- Filter properties by type and price
- Save properties to favorites
- View property photos, room photos, and map locations
- Create an account with email and password or Google sign-in
- Verify a phone number from the profile before publishing a property
- Edit or delete your own listings
- Request a property owner’s contact details; the owner can approve or decline
- Receive notifications for new contact requests

## Built with

- Java and Android SDK
- Firebase Authentication
- Cloud Firestore
- Firebase Cloud Messaging and Cloud Functions
- Google Maps SDK for Android
- Supabase Storage for property images

## Requirements

- Android Studio with Android SDK 36
- Java 11 compatibility for the app
- Node.js 20 and Firebase CLI to deploy Cloud Functions
- Firebase and Supabase projects
- A Google Maps API key

The app supports Android 7.0 (API 24) and newer.

## Get the source

```bash
git clone https://github.com/patya2121/ApnaGhar.git
```

Open the cloned `ApnaGhar` folder in Android Studio and allow Gradle to sync.

## Firebase setup

1. Create or select a Firebase project.
2. Register an Android app with this package name:

   ```text
   com.example.apnaghar
   ```

3. Download that app’s `google-services.json` and place it here:

   ```text
   app/google-services.json
   ```

4. In Firebase Console, enable the sign-in providers the app uses: **Email/Password**, **Google**, and **Phone**.
5. Add the app’s SHA-1 and SHA-256 signing fingerprints under **Project settings → Your apps**. Add the debug fingerprints for local testing and the Play App Signing fingerprints for a Play Store release.
6. In **Authentication → Settings**, allow the SMS regions your users need.
7. Create a Cloud Firestore database.
8. Deploy the included Firestore security rules as described under **Deploy Firebase rules and notifications**.

Phone verification is optional during account creation. A user needs a verified phone number to publish a property. For development, configure a fictional test number and code in Firebase Authentication; Firebase won’t send an SMS for that number.

## Maps and image storage setup

The app reads its local configuration from the project’s `local.properties` file. Keep the existing `sdk.dir` line and add the following values:

```properties
MAPS_API_KEY=your_google_maps_api_key
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_PUBLISHABLE_KEY=your_supabase_publishable_key
SUPABASE_BUCKET=property-images
```

- Enable **Maps SDK for Android** for the Google Cloud project associated with your Maps key.
- In Supabase Storage, create the bucket named in `SUPABASE_BUCKET`. The default expected name is `property-images`.
- Configure bucket access policies for the app’s image upload and display behavior.
- Use a Supabase **publishable** key in the Android app. Never put a Supabase secret or service-role key in Android code.

`local.properties` and `google-services.json` are excluded by `.gitignore`. Each developer should configure their own local project values.

## Build and run

1. In Android Studio, choose **File → Sync Project with Gradle Files**.
2. Select the `app` run configuration and an Android device or emulator.
3. Click **Run**.

You can also build a debug APK from the project folder:

```bash
gradlew.bat assembleDebug
```

## Deploy Firebase rules and notifications

Install the Firebase CLI and sign in:

```bash
npm install --global firebase-tools
firebase login
```

From the project folder, select the Firebase project:

```bash
firebase use --add
```

Install the Cloud Functions dependencies and deploy the Firestore rules and functions:

```bash
npm --prefix functions install
firebase deploy --only firestore:rules,functions
```

The Cloud Function sends Firebase Cloud Messaging notifications when a property owner receives a contact request. Firebase may require a billing-enabled plan to deploy or run Cloud Functions.

## Main project locations

- `app/src/main/` — Android app source and resources
- `app/build.gradle.kts` — Android, Firebase, Maps, and local configuration
- `firestore.rules` — Firestore access rules
- `functions/` — Firebase Cloud Functions
- `firebase.json` — Firebase deployment configuration
