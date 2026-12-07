# rackMonitor.py

One script, one instance (one Pi). It simulates the four sensors, judges the readings, writes them to Firebase and raises alerts.

## Setup
```
pip install firebase-admin
```
Put your Firebase service account key next to the script as `serviceAccountKey.json`.
**Never commit this file.** Add `serviceAccountKey.json` to `.gitignore`.

## Run
| Command | What it does |
|---|---|
| `python3 rackMonitor.py` | monitor every rack in the database |
| `python3 rackMonitor.py RACK_ID [RACK_ID ...]` | monitor only these racks |
| `python3 rackMonitor.py --inject leak` | force a problem to demo alerts. Options: `leak`, `overcurrent`, `highcurrent`, `air` |
| `python3 rackMonitor.py --once` | run one cycle and stop |
| `python3 rackMonitor.py --interval 5` | change the seconds between cycles |

Environment variables (all optional): `SERVICE_ACCOUNT` (key file, default `serviceAccountKey.json`), `DATABASE_URL`, `INTERVAL_SEC` (default 10).

## What it writes every cycle (default every 10 seconds)
| Path | Content |
|---|---|
| `latest/{rackId}` | newest readings of all sensors + `status` (`condition`, `healthScore`, `issues`). Overwritten each cycle. |
| `history/{rackId}/{pushId}` | the same readings, one new entry per cycle |
| `logs/{logId}` and `racks/{rackId}/logs/{logId}` | a new alert (same entry in both places, one atomic update) |

A rack that was deleted in the app is skipped: nothing is written for it.
A new rack starts receiving data on the next cycle, without restarting the script.

## Alerts
- A problem becomes an alert only when it has no ACTIVE alert and the cooldown is over.
- The app marks an alert RESOLVED (`status`, `resolvedAt`, `resolvedBy`) in both places. After `COOLDOWN_SEC` (5 minutes) the same problem can alert again.
- An open door lowers the health score but never raises an alert.
- Every WARNING / CRITICAL alert also sends a phone notification (Firebase Cloud Messaging) to the topic `alerts_{locationId}`. The app joins the topic of each building the user belongs to and leaves them all on logout. The same service account key is used, nothing else to set up. A failed push is printed and the monitor keeps running.

| Issue | Condition | Points removed from 100 |
|---|---|---|
| LEAK (water sensor detects water) | critical | 50 |
| OVER_CURRENT (>= 10 A) | critical | 30 |
| POOR_AIR (AQI >= 4 or TVOC >= 400) | critical | 30 |
| HIGH_CURRENT (>= 8 A) | warning | 10 |
| ELEVATED_AIR (AQI 3 or TVOC >= 250) | warning | 10 |
| DOOR_OPEN | information only | 10 |

All numbers are at the top of `rackMonitor.py`. That is the only place they exist.
The app shows OFFLINE itself when `latest/{rackId}/timestamp` is older than 60 seconds, because a stopped script cannot report that.

## Log cleanup
While running continuously (not with `--once`), the script deletes finished log entries older than `LOG_RETENTION_DAYS` (30 days): once when it starts, then every 6 hours. Both copies (`logs/{id}` and `racks/{rackId}/logs/{id}`) go in one update.
- ACTIVE alerts are never deleted. A RESOLVED alert counts from its `resolvedAt`.
- Needs `"timestamp"` in the index under `logs` in the database rules: `".indexOn": ["locationId", "timestamp"]`. Without it the script prints a hint and reads every log once instead.
- In the app, "Clear my activity" deletes nothing: it only saves `users/{uid}/activityClearedAt` and hides older entries for that user.

## Real sensors
`read_sensors()` returns the readings. Replace the `sim_hall`, `sim_water`, `sim_current` and `sim_air` functions with real sensor reads and keep the same output fields.
