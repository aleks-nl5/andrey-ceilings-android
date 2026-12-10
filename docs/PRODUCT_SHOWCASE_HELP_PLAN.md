# Libellaro — Product Showcase & Help

## P11B handoff (10.12.2026)

Reminder permission setup/refusal/retry and conditional manufacturer guidance accepted in P11B; reuse these flows in the separately authorized optional first-run stage, not a second permission implementation. No OEM settings shortcut. P11B final runtime ccb72c8d, PR #218 pending owner merge. The Help stage itself is not implemented.

Owner accepted concept; [issue #212](https://github.com/aleks-nl5/andrey-ceilings-android/issues/212). Planning only, separate implementation authorization.

## In-app guide

- Settings → Help & learning; optional 5–7 minute Quick Start; brief task-based topics with actual screenshots; contextual help only where needed.
- Demonstration workflow: client/project → measurement/contour → materials/elements → estimate/PDF → calendar. Use synthetic demo data under approved reset/demo contract; never reset real data silently.
- Cover objects/clients, measurements/drawing, calculator/catalog, confirmed vs potential work, estimates, calendar/reminders, backup/restore and privacy/app lock.
- Offline core content; localization-ready existing CMP components; no forced onboarding. Maintain one content source where practical.

## Approved first-run setup (10.12.2026)

Owner approved optional initial setup as part of this pre-release in-app Help stage, before R8 G; separate implementation authorization still required. P11B handles only reminder permission sequence and OEM troubleshooting; reuse those components here rather than duplicating them.

- After ordinary startup, a concise localized screen introduces notifications/reminders, backup folder and background reliability; allow Skip/Later, and return via Settings/Help. No mandatory tutorial, launch-blocking prompt chain or unnecessary startup work.
- Explicit user action starts only missing notification/exact-alarm/channel prerequisites; separate Android confirmations remain user-controlled. Explain refusal/retry; no system calendar permissions until integration selected.
- Optional backup folder via existing Storage Access Framework; no all-files/broad storage permission. Do not enable a backup mode or initiate backup without its valid folder/password and existing consent.
- Explain manufacturer restrictions; Xiaomi/Redmi/POCO background autostart first, text-only manual Settings → Apps → Background autostart (optionally Permissions) guidance, battery policy as secondary troubleshooting. P11B removed unreliable OEM settings deep links at owner request; do not reintroduce them during first-run setup. Do not claim to read or enable OEM autostart automatically, require battery exemption, or guarantee delivery. Explain normal process removal vs Force stop and long-inactivity restrictions as relevant.
- Verify Skip/Later, denied/regranted permissions, existing settings and already-configured users, UK/EN, phone/tablet, both themes, and no cold-start regression. No new permanent service or broadened data access.

## Before installation

- Lightweight responsive presentation website: capabilities, real phone/tablet screenshots, app-generated sample PDF, version history, verified download/update information and privacy policy.
- Clickable screenshot-based guided simulation; clearly labelled, no real data, account or full browser port; accessible navigation and static fallback.
- Optional short captioned recordings (overview 60–90s; task clips 30–60s) and 2–4 page PDF quick reference. No mandatory media downloads.
- Static hosting preferred; GitHub Pages candidate only, verify private-repo constraints and separate public hosting if needed. No mandatory backend, paid service or analytics. Official download links only to verified signed releases; channel choice remains separate. No unsupported privacy/offline/security claims.

## Timing and acceptance

After Adaptive UI and branding; coordinate with demo data, App Lock and distribution choice. Final visual assets, privacy disclosures and download instructions on release candidate. Exact sequencing/hosting and optional media scope to decide when authorized. Verify accuracy, responsive/accessibility usability, offline help, safe demo and sample PDFs, verified links and privacy. No elaborate tutorial engine or speculative tests. N3 unaffected.
