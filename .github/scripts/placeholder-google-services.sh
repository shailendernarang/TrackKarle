#!/usr/bin/env bash
# Writes app/google-services.json for CI. Uses the GOOGLE_SERVICES_JSON secret
# when set (real Firebase project); otherwise a placeholder that lets the app
# compile and run, without working sign-in or backup.
set -e
if [ -n "$GOOGLE_SERVICES_JSON" ]; then
  echo "$GOOGLE_SERVICES_JSON" > app/google-services.json
  echo "Using GOOGLE_SERVICES_JSON secret"
  exit 0
fi
cat > app/google-services.json <<'JSON'
{
  "project_info": {
    "project_number": "000000000000",
    "project_id": "trackkarle-ci-placeholder",
    "storage_bucket": "trackkarle-ci-placeholder.appspot.com"
  },
  "client": [
    {
      "client_info": {
        "mobilesdk_app_id": "1:000000000000:android:0000000000000000",
        "android_client_info": { "package_name": "com.ss.wealthtracker" }
      },
      "oauth_client": [
        { "client_id": "000000000000-placeholder.apps.googleusercontent.com", "client_type": 3 }
      ],
      "api_key": [ { "current_key": "AIzaSyA-placeholder-key-for-ci-builds-00" } ],
      "services": {
        "appinvite_service": {
          "other_platform_oauth_client": [
            { "client_id": "000000000000-placeholder.apps.googleusercontent.com", "client_type": 3 }
          ]
        }
      }
    }
  ],
  "configuration_version": "1"
}
JSON
echo "Using placeholder google-services.json (no GOOGLE_SERVICES_JSON secret)"
