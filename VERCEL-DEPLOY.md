# Vercel HTTPS Relay

This repository includes a small Vercel serverless relay. It queues only a fixed allowlist of requests. It is not a remote shell.

## Required Vercel setup

1. Import this GitHub repository into Vercel.
2. Create an Upstash Redis database and connect it to the Vercel project.
3. Add the environment variable RELAY_API_SECRET with a long random secret.
4. Deploy. The API endpoint is https://YOUR-VERCEL-DOMAIN/api/relay.

## API behavior

POST JSON with Authorization: Bearer <RELAY_API_SECRET>.

Allowed actions: PING, DEVICE_STATUS, REQUEST_LOCATION, LIST_PICKED_FILES.
Modes: enqueue, poll, result, get_result.

The Android client must remain visibly open/foregrounded to poll, and must show an approval screen before accessing location or user-selected files. Location and file data must never be collected silently.

## Important limitations

- This relay is a transport queue only; it does not itself access an Android device.
- The Android app and Windows CMD client still need matching client-side implementations and per-device authentication before end-to-end use.
- Do not put RELAY_API_SECRET in a public client app or commit it to GitHub. Use separate per-device credentials for production.
- Use HTTPS only. Never expose arbitrary shell commands, file writes, app installation, or privilege escalation through this relay.
