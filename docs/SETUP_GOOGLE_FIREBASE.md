# Setting up Google sign-in, backup and Gmail import

TrackKarle needs a Firebase project before sign-in, backup and statement import work.
Without it the app still builds. The login screen just says it isn't set up.

Takes about 20 minutes. You do this once.

> **Before you start: the package name.** The app id is `com.example.wealthtracker`.
> Google Play doesn't accept `com.example.*` ids, and Firebase ties its config to
> the id. If you plan to publish, change `applicationId` in `app/build.gradle`
> (e.g. `in.trackkarle.app`) **first**, then use that id below.

## 1. Create the Firebase project

1. Go to https://console.firebase.google.com and click **Add project** (e.g. "TrackKarle").
   Google Analytics is optional.
2. Click the Android icon to **add an Android app**.
   - Package name: the `applicationId` from `app/build.gradle`.
   - SHA-1: run this from the project root and copy the SHA-1 of the `debug` variant:
     ```bash
     ./gradlew signingReport
     ```
     Add the **release** SHA-1 too (from your keystore). If you publish with Play App
     Signing, also add the SHA-1 shown in Play Console → *Setup → App signing*.
     Google sign-in fails with "developer error" for any build whose SHA-1 is missing.

## 2. Turn on Google sign-in

1. Firebase console → **Build → Authentication → Get started**.
2. **Sign-in method → Google → Enable**, pick a support email, **Save**.
   This creates the *Web client ID* the app uses.

## 3. Download the config file

1. Project settings (gear icon) → *Your apps* → **google-services.json** → download.
   Download it *after* step 2, otherwise it lacks the web client ID.
2. Put it at `app/google-services.json`.
   It's in `.gitignore`, so it won't be committed to your public repo.

## 4. Create the Firestore database

1. Firebase console → **Build → Firestore Database → Create database**.
2. Location: **asia-south1 (Mumbai)** keeps data in India. This can't be changed later.
3. Start in **production mode**.
4. **Rules** tab → paste the contents of [`firestore.rules`](../firestore.rules) → **Publish**.
   (Or with the Firebase CLI: `firebase deploy --only firestore:rules`.)

Data layout: `users/{uid}/investments/{remoteId}`. Each user can only reach their own documents.

## 5. Enable Gmail reading (for "Find in Gmail")

The share / pick-PDF import works without this step.

1. Open https://console.cloud.google.com and select the **same project** Firebase created.
2. **APIs & Services → Library → Gmail API → Enable**.
3. **APIs & Services → OAuth consent screen** (Google Auth Platform):
   - User type **External**, fill in app name, support email, developer email.
   - **Data access / Scopes → Add** `https://www.googleapis.com/auth/gmail.readonly`.
   - **Audience → Test users**: add the Gmail addresses that will test (up to 100).
   - Leave the publishing status as **Testing** for now.

While in *Testing*, only the test users you listed can grant Gmail access. Anyone else
gets an "access blocked" screen for that step (sign-in itself still works).

### Going public with Gmail reading

`gmail.readonly` is a **restricted** scope. Before anyone outside your test list can use
"Find in Gmail", Google must verify the app:

- A public privacy policy and homepage on a domain you own.
- A demo video of the Gmail flow, and a justification for the scope.
- If Gmail data is ever stored or sent through your own servers, an annual third-party
  security assessment (CASA) is also required. TrackKarle reads email only on the phone
  and stores only the resulting holdings, which keeps you on the lighter path. Google decides
  the final requirement during review.

Until then, ship with the share / pick-PDF import, which needs no Gmail permission.

## 6. Build and run

```bash
./gradlew installDebug
```

First launch → **Continue with Google** → any entries already on the phone are uploaded to
Firestore. Menu (⋮) → **Import CAS statement**.

## Getting a CAS to test with

Request a **Detailed** Consolidated Account Statement by email and set a password:

- CAMS: https://www.camsonline.com/Investors/Statements/Consolidated-Account-Statement
- KFintech: https://mfs.kfintech.com/investor/General/ConsolidatedAccountStatement

Summary statements and NSDL/CDSL depository statements aren't parsed yet.

## Before publishing on Play

- Update the Play Console **Data safety** form: you now collect email/name (account) and
  financial info (investments), stored in Firebase and encrypted in transit.
- Publish a privacy policy that covers Firebase storage and Gmail access, and how users can
  delete their data. India's DPDP Act also applies to this data.
