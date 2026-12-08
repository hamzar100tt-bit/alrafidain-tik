# Google sign-in setup — الرافدين تيك

The Android app uses Credential Manager to show Google's native account picker, then exchanges the Google ID token with the existing Supabase Auth project. Email/password authentication and the current local Supabase session format remain supported.

## Google Cloud setup

1. Configure the OAuth consent screen / Google Auth Platform branding and audience.
2. Create a **Web application** OAuth client. Its Web Client ID is supplied to the Android build as `GOOGLE_WEB_CLIENT_ID`.
3. Create an **Android** OAuth client for package name `com.alrafidain.tik`. Add the SHA-1 signing fingerprints for the debug build used for testing and the release signing key used for production.
4. Keep the Web Client ID and Android Client ID(s). Do not put the Google Client Secret in the Android app.

## Supabase setup

1. Open project `gxzbgwgovtejjsmkouuv` in Supabase Dashboard.
2. Go to **Authentication → Providers → Google** and enable Google.
3. Add the Web Client ID first, followed by the Android OAuth Client ID(s), separated by commas, in the Client IDs field.
4. Add the Google **Web application Client Secret** in the Supabase Dashboard only. Leave **Skip Nonce Check** disabled.

## Build configuration

For a local build, add this to `native-android/gradle.properties`:

```properties
GOOGLE_WEB_CLIENT_ID=your-web-client-id.apps.googleusercontent.com
```

For GitHub Actions, add a repository Actions secret named `GOOGLE_WEB_CLIENT_ID`. The Android build workflow passes it to Gradle at build time.

If the Web Client ID is not configured, the app still builds and email/password sign-in still works, but tapping the Google button displays a setup message.
