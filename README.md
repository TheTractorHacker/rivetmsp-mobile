# RivetMSP

[![Latest release](https://img.shields.io/github/v/release/TheTractorHacker/rivetmsp-mobile?include_prereleases&label=release)](https://github.com/TheTractorHacker/rivetmsp-mobile/releases/latest)
[![Build APK](https://github.com/TheTractorHacker/rivetmsp-mobile/actions/workflows/build.yml/badge.svg)](https://github.com/TheTractorHacker/rivetmsp-mobile/actions/workflows/build.yml)
![Platform](https://img.shields.io/badge/platform-Android-3ddc84)

> **By [TractorHacker](https://github.com/TheTractorHacker)** — the native Android companion for [RivetMSP](https://github.com/TheTractorHacker/RivetMSP).
> This is **not** the official ITFlow app and is not affiliated with or endorsed by ITFlow LLC.

Built with Kotlin + Jetpack Compose + Material 3.

---

## Screenshots

Captured on a Pixel 7 (Android 36) against a demo server with fictional data. Light and dark versions of every screen are in `docs/screenshots/`. See the [user guide](docs/USER-GUIDE.md) for a walkthrough.

<table>
<tr><td align="center" width="25%"><b>Sign in</b></td><td align="center" width="25%"><b>Home</b></td><td align="center" width="25%"><b>Tickets</b></td><td align="center" width="25%"><b>Ticket detail</b></td></tr>
<tr><td><img src="docs/screenshots/light/03_signin.png" width="100%" alt="Sign in"></td><td><img src="docs/screenshots/light/04_home.png" width="100%" alt="Home"></td><td><img src="docs/screenshots/light/05_tickets.png" width="100%" alt="Tickets"></td><td><img src="docs/screenshots/light/06_ticket_detail.png" width="100%" alt="Ticket detail"></td></tr>
</table>

<table>
<tr><td align="center" width="25%"><b>Clients</b></td><td align="center" width="25%"><b>Assets</b></td><td align="center" width="25%"><b>New ticket</b></td><td align="center" width="25%"><b>Home (dark)</b></td></tr>
<tr><td><img src="docs/screenshots/light/07_clients.png" width="100%" alt="Clients"></td><td><img src="docs/screenshots/light/09_assets.png" width="100%" alt="Assets"></td><td><img src="docs/screenshots/light/13_new_ticket.png" width="100%" alt="New ticket"></td><td><img src="docs/screenshots/dark/04_home.png" width="100%" alt="Home, dark theme"></td></tr>
</table>

---

## Features

- **Dashboard** — open ticket counts, recent activity, and system alerts at a glance
- **Tickets** — view, reply, change status, assign technicians, and add time charges
- **Assets** — browse client assets with full detail view; scan barcodes and QR codes to look up assets instantly
- **Clients** — full client list with contacts, locations, credentials, and contracts
- **Worksheets** — view and fill out worksheet responses from your phone
- **Global Search** — search across tickets, clients, and assets in one place
- **Push Notifications** — get notified on new tickets and assignments via Firebase
- **Appointments** — view and manage scheduled on-site and remote appointments

---

## Requirements

- Android Studio Hedgehog or newer
- Android SDK 35
- **RivetMSP** server running **v2.4.12+** ([TheTractorHacker/RivetMSP](https://github.com/TheTractorHacker/RivetMSP))
- `google-services.json` from your Firebase project for push notifications

---

## Setup

1. Clone the repo and open in Android Studio
2. Add your `google-services.json` to `app/`
3. Run the app — enter your ITFlow server URL on first launch
4. Log in with your ITFlow technician credentials

---

## Branches

| Branch | Purpose |
|--------|---------|
| `beta` | Active development — new features land here first |
| `release` | Stable builds only |

### Releasing

Write `docs/release-notes/vX.Y.Z.md`, raise the version in `app/build.gradle.kts`, then tag `vX.Y.Z` on `release`. The tag builds a **draft** GitHub release with the signed APK. It is not public yet:

1. Download it (needs write access): `gh release download vX.Y.Z -p '*.apk'`
2. Install it over the previous release and check sign-in, a running timer and offline data.
3. Publish it: `gh release edit vX.Y.Z --draft=false --latest`

Don't re-run the release job after publishing; it would turn the release back into a draft. `ios-v*` tags also make drafts.

---

### Beta signing

The beta (debug) build is signed with a private key when CI has these repository secrets, and with the public `app/debug.keystore` (password `android`) otherwise. Local builds and pull request builds always use the public key unless `BETA_KEYSTORE_*` is set. Beta APKs are still debuggable, so treat them as test builds.

Owner setup, once:

1. Create a new key, separate from the release key, and keep a backup outside the repository:
   `keytool -genkeypair -v -keystore beta.keystore -alias beta -keyalg RSA -keysize 4096 -validity 10000`
2. Add the secrets (each command after the first prompts for the value):
   `base64 -w0 beta.keystore | gh secret set BETA_KEYSTORE_BASE64`
   `gh secret set BETA_KEYSTORE_PASSWORD`, `gh secret set BETA_KEY_ALIAS`, `gh secret set BETA_KEY_PASSWORD`
3. Replace the beta fingerprint in the server's `assetlinks.json` with the new SHA-256 (`keytool -list -v -keystore beta.keystore -alias beta`).
4. Uninstall the old beta before installing the first one signed with the new key; Android will not update across keys.

The release job runs in the `production` environment. Under Settings, Environments, restrict it to `v*` tags, add a required reviewer, and keep the release signing secrets there rather than in repository secrets.

---

## Related

- Web app: [TheTractorHacker/RivetMSP](https://github.com/TheTractorHacker/RivetMSP)
- Upstream ITFlow: [itflow-org/itflow](https://github.com/itflow-org/itflow)
