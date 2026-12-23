# TrackKaro 27.20.0 MVP — release checklist

What ships: Google sign-in (required), cloud backup to your Firebase project, CAS statement
import by **picking or sharing the PDF**, account deletion, smoother UI. "Find in Gmail" is
hidden in release builds until Google verifies the Gmail scope (see the end).

Do the steps in order. Steps 1–3 take about 20 minutes.

## 1. Firebase console (same project the app already uses)

1. **Authentication → Get started → Sign-in method → Google → Enable → Save.**
2. **Firestore Database → Create database** → location **asia-south1 (Mumbai)** → production mode.
   Then **Rules** → paste [`firestore.rules`](../firestore.rules) → **Publish**.
3. **Project settings → Your apps → com.ss.wealthtracker → Add fingerprint.** Add the SHA-1 of:
   - your debug key (`./gradlew signingReport`),
   - your upload key (the keystore in `keystore.properties`),
   - **Play App Signing key**: Play Console → *Test and release → App integrity → App signing*.
     Without this one, sign-in fails for everyone who installs from Play.
4. Download **google-services.json** again (it now includes the sign-in client ID) and replace
   `app/google-services.json`.
5. Optional, for CI builds with working sign-in: GitHub repo → Settings → Secrets → Actions →
   new secret `GOOGLE_SERVICES_JSON` with the file's contents.

## 2. Test on your phone (before uploading)

```bash
./gradlew installPlayDebug
```

- [ ] Fresh install → onboarding → country → **Continue with Google** works.
- [ ] Existing entries are uploaded: Firestore console shows `users/{uid}/investments`.
- [ ] Request a **Detailed** CAS from CAMS, share the PDF to TrackKaro, enter the password →
      holdings look right (names, units, values). If anything is off, send me the statement
      **text** (no PDF/password needed) and I'll adjust the parser.
- [ ] Sign out → data leaves the phone. Sign in again → it comes back.
- [ ] Second phone (or clear data) → sign in → data is restored.
- [ ] Settings → **Delete account & data** → Firestore docs and the user in Authentication are gone.

## 3. Website (GitHub Pages)

Merge this branch (or at least the `docs/` folder) into the branch GitHub Pages publishes from,
then check these load:
- https://shailendernarang.github.io/TrackKarle/privacy-policy.html (shows 23 Dec 2026)
- https://shailendernarang.github.io/TrackKarle/delete-account.html

## 4. Play Console → App content

**Privacy policy:** URL above (unchanged address, new content).

**App access:** "All or some functionality is restricted" → instructions:
*"Sign in with any Google account on the first screen. No other credentials are needed."*

**Data safety** — update these answers (keep your existing ads/analytics answers):

| Question | Answer |
|---|---|
| Does your app collect or share user data? | Yes |
| Personal info → **Name, Email address, User IDs** | Collected, not shared. Required. Purpose: **Account management**, **App functionality** |
| Financial info → **Other financial info** (investment entries) | Collected, not shared. Required. Purpose: **App functionality** |
| Is data encrypted in transit? | Yes |
| Can users request deletion? | Yes |
| Account creation | Users can create an account with **OAuth (Sign in with Google)** |
| Delete account URL | https://shailendernarang.github.io/TrackKarle/delete-account.html |
| Can users delete data without deleting their account? | Yes — deleting entries in the app deletes them from the backup |

Firebase (Google) stores the backup as your service provider, so this is **collected**, not
**shared**.

**Financial features declaration:** re-check it still describes the app (portfolio tracking,
no transactions).

## 5. Build and roll out

```bash
./gradlew bundlePlayRelease
```

1. Upload `app/build/outputs/bundle/playRelease/*.aab` to **Internal testing** first.
2. Install from the Play internal testing link and repeat the sign-in and import checks
   (this is the build signed with the Play key, which step 1.3 covers).
3. Promote to **Production** with a **staged rollout** (e.g. 10% → 50% → 100%), watching
   Crashlytics for new crashes.

Existing users: after updating they'll see sign-in once; their local entries are uploaded to
their new account automatically.

## Later: "Find in Gmail"

The `gmail.readonly` scope is restricted. To offer it publicly: Google Cloud console → OAuth
consent screen → add the scope, publish the app, and submit for verification (privacy policy,
demo video, scope justification). Until approved, debug builds (or
`./gradlew assemblePlayRelease -PgmailImport=true` for test users you list) can use it.

## Known gap

`RatingPromptManagerTest` (instrumented) doesn't compile against the current rating code, so CI
doesn't build instrumented tests; the new database 5→6 migration test runs once that's fixed.
