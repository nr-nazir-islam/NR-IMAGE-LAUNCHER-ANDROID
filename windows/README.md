# NR Android-Windows connection

## Vercel deployment
1. Import this repository and deploy from the main branch.
2. Connect an Upstash Redis database to the Vercel project so `UPSTASH_REDIS_REST_URL` and `UPSTASH_REDIS_REST_TOKEN` are available.
3. Set `RELAY_PAIRING_CODE` to a long, one-time setup code. Do not commit it.
4. Redeploy. Root URL displays the service page; API is `POST /api/relay`.

## Backend URL
The default backend URL is:
`https://nr-image-launcher-android.vercel.app`

The Android app and Windows launcher use this URL by default. If you need a different deployment, the Windows launcher also accepts a custom base URL.

## Pairing and use
- Android app and Windows client pair with the same one-time pairing code; the backend issues a random device token.
- Keep the token private. Do not paste it into chats or commit it.
- Windows with default backend: `nr.cmd DEVICE_ID DEVICE_TOKEN`.
- Windows with custom backend: `nr.cmd BASE_URL DEVICE_ID DEVICE_TOKEN`.
- The Android app must remain open in foreground to poll. Every location or picked-file metadata request requires an explicit approval on the phone.
- The file action returns metadata for the image selected in the app, not arbitrary filesystem browsing or file contents.
- The location action returns a foreground location only after Android permission and per-request approval.

This is a narrow, consent-based request relay, not a remote shell. No arbitrary commands, background tracking, silent file access, root, or privilege escalation are supported.
