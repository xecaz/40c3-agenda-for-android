# 40C3 agenda for Android

A small native Android app for the 40th Chaos Communication Congress (Hamburg, 27–30 December 2026):
browse the Fahrplan, star sessions, and get a notification before each starred session starts.

Unofficial. Not made by or affiliated with the CCC. Written in a hotel room on Day 0; expect rough edges.

<img src="screenshot.png" alt="The schedule for Day 2 in the app, filtered to the main halls, with one session opened to show its map link" width="300">

## Install

Download [`c3agenda.apk`](c3agenda.apk) on your phone and open it. Android will ask you to allow installing
from that source. Needs Android 8.0 or newer.

Or scan this with the phone:

<img src="qr-download.png" alt="QR code with the download link for c3agenda.apk" width="260">

The APK is signed with a debug key, so Play Protect may warn about an unknown developer.

**Battery savers:** on Samsung, Xiaomi, Huawei, OnePlus and similar phones the battery saver may delay or
drop the reminders. If you rely on them, set the app's battery use to "Unrestricted" (or "No restrictions")
in Settings > Apps > 40C3 agenda > Battery, and try "Test reminder" on the Reminders screen with the app
closed. Only tested on a Pixel and the emulator.

## What it does

- All sessions per day, with search and filters for room, track and language.
- Star a session to put it in "My agenda"; clashes between starred sessions are marked.
- A reminder 5, 10, 15 or 30 minutes before each starred session (default 10), also when the app is closed
  and after a reboot.
- Fetches the official Fahrplan from `api.events.ccc.de` when opened and every two hours in the background.
  If a starred session moved, the reminder moves with it and you get a notification. The background check
  stops after the Congress ends.
- "Show on map" on every session, on the "Next" line and in the reminder: opens the room on
  [c3nav](https://40c3.c3nav.de/), the venue map, in the browser or in the c3nav app. Each room also shows its
  hall and floor. The room list is built in (`assets/rooms.json`, made by `tools/rooms.py` on 28 December);
  a room that is not in it opens the map's start page.
- Opens on the current Congress day.
- Works offline with the schedule built in at build time (506 sessions, 26 December) until the first update.

No accounts, no analytics, no ads. The only network requests are the schedule downloads from
`api.events.ccc.de` and `fahrplan.events.ccc.de`; the map opens outside the app. Stars stay on the phone.

## Permissions

| Permission | Why |
|---|---|
| Internet, network state | Download the schedule; the background job needs to know there is a connection |
| Notifications | The reminders |
| Exact alarms | Fire the reminder at the right minute |
| Run at startup | Set the reminders again after a reboot |
| Vibrate | The reminder notification |

## Build

Plain Java, no Gradle, no libraries. Needs the Android SDK (build-tools 36.0.0, platform android-35) and a
JDK 17 or newer:

    ANDROID_HOME=~/Android/Sdk JAVA_HOME=/path/to/jdk VC=10 VN=1.9 ./build.sh

This writes `c3agenda.apk`, signed with your own `~/.android/debug.keystore`. A build signed with another key
does not install over this repository's APK; uninstall first.

## Tested

On an Android 17 emulator and one Pixel: first start, reminders (also with the app closed and after a
reboot), manual and background schedule updates. Not tested: other phone brands, whose battery savers may
delay or drop reminders, and a starred session actually being moved.

## Licence

Code: MIT, see [LICENSE](LICENSE). The session data in `assets/schedule.json` comes from the 40C3 Fahrplan
and belongs to the CCC and the speakers; it is not covered by the MIT licence.
