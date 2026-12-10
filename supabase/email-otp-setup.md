# Supabase email OTP setup

The registration screen sends email OTPs through Supabase Auth and SMS OTPs through Firebase Phone Auth.

## Firebase phone OTP

1. In **Firebase Console → Authentication → Sign-in method**, enable **Phone**.
2. In **Firebase Console → Project settings → Your apps → Android app**, add the SHA-256 fingerprint for the signing key used to build the APK. Add SHA-1 too if Firebase requests it.
3. For development, add a Firebase test phone number and fixed code under Authentication phone settings. Test numbers do not send a real SMS and avoid SMS quota throttling.
4. Use E.164 phone format in the app, for example `+919876543210`.

## Supabase dashboard

1. In **Authentication → Providers**, make sure **Email** sign-ups are enabled and email confirmation is enabled.
2. In **Authentication → SMTP Settings**, configure a custom SMTP sender for messages to real users.
3. In **Authentication → Email Templates → Confirm signup**, include `{{ .Token }}` in the email body so the user receives the numeric OTP.
4. Keep the email OTP length at 6 digits unless the app's validation and UI are updated to match.
5. Copy the Project URL and Publishable key into `local.properties` as `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY`.

Supabase's built-in email sender is limited to addresses belonging to the project organization and currently has a low send quota. A custom SMTP provider is needed for normal app users.
