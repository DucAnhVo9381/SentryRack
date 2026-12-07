#!/usr/bin/env python3
"""SentryRack rack monitor: ONE script, ONE instance (one Pi) for everything.

Every cycle, for every rack:
  1. read the four sensors (simulated for now, see read_sensors)
  2. judge the readings: issues, condition and health score
     (the ONLY place with thresholds, the 5 minute cooldown and the penalties)
  3. write latest/{rackId} (with a status block) and history/{rackId}
  4. raise alerts: one log entry in logs/{logId} AND racks/{rackId}/logs/{logId}
  5. send a phone notification (Firebase push) for every WARNING / CRITICAL alert

Run:   python3 rackMonitor.py                  all racks in the database
       python3 rackMonitor.py RACK_ID [...]    only these racks
       python3 rackMonitor.py --inject leak    force a problem (demo and screenshots)
       python3 rackMonitor.py --once           one cycle, then stop
See scripts/README.md.
"""
import argparse
import math
import os
import random
import secrets
import time

# ======================= RULES (thresholds, cooldown, penalties) =======================
CURRENT_CRITICAL_A = 10        # amps at or above: over-current (critical)
CURRENT_HIGH_A = 8             # amps at or above: high current (warning)
AQI_POOR = 4                   # air quality index at or above: poor air (critical)
AQI_ELEVATED = 3               # air quality index at or above: declining air (warning)
TVOC_POOR = 400                # TVOC at or above: poor air (critical)
TVOC_ELEVATED = 250            # TVOC at or above: declining air (warning)
COOLDOWN_SEC = 5 * 60          # after an alert is resolved, the same issue waits this long

# issue: (severity, points removed from the health score of 100)
ISSUES = {
    "LEAK": ("CRITICAL", 50),
    "OVER_CURRENT": ("CRITICAL", 30),
    "POOR_AIR": ("CRITICAL", 30),
    "HIGH_CURRENT": ("WARNING", 10),
    "ELEVATED_AIR": ("WARNING", 10),
    "DOOR_OPEN": ("HEALTHY", 10),   # information only: lowers the score, never raises an alert
}
SEVERITY_ORDER = {"CRITICAL": 0, "WARNING": 1, "HEALTHY": 2}
PUSH_SEVERITIES = ("CRITICAL", "WARNING")   # these alerts also send a phone notification
PUSH_TOPIC_PREFIX = "alerts_"               # + locationId, same as AlertPushController in the app

# Log cleanup - Krushna Patel 2026-12-07
LOG_RETENTION_DAYS = 30        # finished log entries older than this are deleted (ACTIVE alerts never)
CLEANUP_EVERY_SEC = 6 * 60 * 60  # while running, clean up once at start and then every 6 hours

# ======================= SETTINGS (environment variables or options) =======================
SERVICE_ACCOUNT = os.environ.get("SERVICE_ACCOUNT", "serviceAccountKey.json")
DATABASE_URL = os.environ.get("DATABASE_URL", "https://sentryrack-default-rtdb.firebaseio.com/")
INTERVAL_SEC = int(os.environ.get("INTERVAL_SEC", "10"))

db = None   # firebase_admin.db, set by connect()


def connect():
    import firebase_admin
    from firebase_admin import credentials
    from firebase_admin import db as firebase_db
    global db
    firebase_admin.initialize_app(credentials.Certificate(SERVICE_ACCOUNT),
                                  {"databaseURL": DATABASE_URL})
    db = firebase_db


# ======================= JUDGING THE READINGS (pure functions) =======================
def find_issues(readings):
    """All current problems of a rack, most serious first."""
    found = []
    if readings["waterLevel"]["leak"]:      # water sensor: only Normal or Leak
        found.append("LEAK")

    amps = readings["current"]["value"]
    if amps >= CURRENT_CRITICAL_A:
        found.append("OVER_CURRENT")
    elif amps >= CURRENT_HIGH_A:
        found.append("HIGH_CURRENT")

    aqi = readings["airQuality"]["aqi"]
    tvoc = readings["airQuality"]["tvoc"]
    if aqi >= AQI_POOR or tvoc >= TVOC_POOR:
        found.append("POOR_AIR")
    elif aqi >= AQI_ELEVATED or tvoc >= TVOC_ELEVATED:
        found.append("ELEVATED_AIR")

    if readings["door"]["open"]:
        found.append("DOOR_OPEN")
    return sorted(found, key=lambda issue: SEVERITY_ORDER[ISSUES[issue][0]])


def condition_of(issues):
    """CRITICAL, WARNING or HEALTHY: the worst severity among the issues."""
    severities = [ISSUES[issue][0] for issue in issues]
    if "CRITICAL" in severities:
        return "CRITICAL"
    if "WARNING" in severities:
        return "WARNING"
    return "HEALTHY"


def health_score(issues):
    """100 minus the penalty of every issue, never below 0."""
    return max(0, 100 - sum(ISSUES[issue][1] for issue in issues))


def issues_to_raise(issues, logs, now_ms):
    """Which issues need a NEW alert now?

    Not when the same issue already has an ACTIVE alert, and not until the cooldown is over
    since that issue was last resolved. Information-only issues (door open) never alert.
    """
    alerts = [entry for entry in (logs or {}).values()
              if isinstance(entry, dict) and entry.get("type") == "ALERT"]
    to_raise = []
    for issue in issues:
        if ISSUES[issue][0] == "HEALTHY":
            continue
        same = [alert for alert in alerts if alert.get("issue") == issue]
        if any(alert.get("status") == "ACTIVE" for alert in same):
            continue
        last_resolved = max([alert.get("resolvedAt", 0) for alert in same
                             if alert.get("status") == "RESOLVED"], default=0)
        if last_resolved and now_ms - last_resolved < COOLDOWN_SEC * 1000:
            continue
        to_raise.append(issue)
    return to_raise


def build_alert(rack_id, rack, issue, now_ms):
    """The log entry of a new alert."""
    return {
        "type": "ALERT",
        "rackId": rack_id,
        "rackName": rack.get("name", ""),
        "locationId": rack.get("locationId", ""),   # who may see it (access rules use this)
        "issue": issue,
        "severity": ISSUES[issue][0],
        "status": "ACTIVE",
        "timestamp": now_ms,
        "source": "script",
    }


# ======================= SENSORS (simulated: replace the sim_* functions with real readings) =======================
def clamp(v, lo, hi):
    return max(lo, min(hi, v))


def new_state():
    return {"door_open": False, "amps": 4.0, "eco2": 450, "tvoc": 20, "leak": False}


def sim_hall(state, ts):
    if random.random() < 0.1:
        state["door_open"] = not state["door_open"]
    x = (20 if state["door_open"] else 900) + random.uniform(-30, 30)
    y = random.uniform(-40, 40)
    z = random.uniform(-40, 40)
    return {
        "x": round(x, 1), "y": round(y, 1), "z": round(z, 1),
        "magnitude": round(math.sqrt(x * x + y * y + z * z), 1),
        "unit": "uT",
        "doorOpen": state["door_open"],
        "timestamp": ts,
    }


def sim_water(state, ts):
    """Water sensor under the rack: only says whether there is a leak."""
    return {"leak": state["leak"], "timestamp": ts}


def sim_current(state, ts):
    state["amps"] = clamp(state["amps"] + random.uniform(-0.4, 0.4), 0.5, 12)
    amps = round(state["amps"], 2)
    return {"amps": amps, "powerWatts": round(amps * 120, 1),   # assumes 120 V
            "overCurrentAlert": amps >= CURRENT_CRITICAL_A, "timestamp": ts}


def sim_air(state, ts):
    state["eco2"] = int(clamp(state["eco2"] + random.randint(-25, 25), 400, 2000))
    state["tvoc"] = int(clamp(state["tvoc"] + random.randint(-10, 10), 0, 600))
    aqi = 1 + min(4, state["eco2"] // 500)
    return {"eco2": state["eco2"], "tvoc": state["tvoc"], "aqi": aqi,
            "airQualityAlert": aqi >= AQI_POOR or state["tvoc"] >= TVOC_POOR, "timestamp": ts}


def apply_injection(state, inject):
    """Forces one problem on the simulated sensors (for demos and screenshots)."""
    if inject == "leak":
        state["leak"] = True
    elif inject == "overcurrent":
        state["amps"] = 11.0
    elif inject == "highcurrent":
        state["amps"] = 9.0
    elif inject == "air":
        state["eco2"] = 2000
        state["tvoc"] = 450


def read_sensors(state, ts, inject=None):
    """All four sensors of one rack, in the shape the app reads from latest/{rackId}."""
    apply_injection(state, inject)
    hall = sim_hall(state, ts)
    water = sim_water(state, ts)
    current = sim_current(state, ts)
    air = sim_air(state, ts)
    return {
        "timestamp": ts,
        "hall": hall,
        "door": {"open": hall["doorOpen"]},
        "waterLevel": water,
        "current": {"value": current["amps"], "powerW": current["powerWatts"]},
        "airQuality": {"aqi": air["aqi"], "tvoc": air["tvoc"], "eco2": air["eco2"]},
    }


# ======================= DATABASE =======================
def raise_alert(rack_id, entry):
    """Saves one alert in both places in a single update: logs/{id} and racks/{rackId}/logs/{id}."""
    log_id = f"{entry['timestamp']}-{secrets.token_hex(3)}"
    db.reference("/").update({
        f"logs/{log_id}": entry,
        f"racks/{rack_id}/logs/{log_id}": entry,
    })
    return log_id


def send_push(rack, entry, log_id):
    """Phone notification for everyone in the rack's building (topic alerts_{locationId}).
    Only data is sent: the app writes the text in the phone's language. A failed push
    never stops the monitor, the alert is already saved."""
    if entry["severity"] not in PUSH_SEVERITIES or not entry["locationId"]:
        return
    from firebase_admin import messaging

    def name_of(table, key):
        return (db.reference(f"{table}/{key}/name").get() or "") if key else ""

    try:
        messaging.send(messaging.Message(
            topic=PUSH_TOPIC_PREFIX + entry["locationId"],
            data={
                "logId": log_id,
                "issue": entry["issue"],
                "severity": entry["severity"],
                "rackName": entry["rackName"],
                "floorName": str(name_of("floors", rack.get("floorId"))),
                "roomName": str(name_of("rooms", rack.get("roomId"))),
            },
            android=messaging.AndroidConfig(priority="high"),   # delivered right away, even in Doze
        ))
    except Exception as error:
        print(f"  push failed: {error}")


def is_old_log(entry, cutoff_ms):
    """True for a finished log entry older than the cutoff. ACTIVE alerts are never old:
    acknowledging on the Alerts screen stays the only way to clear an alert."""
    if not isinstance(entry, dict):
        return False
    if entry.get("type") == "ALERT":
        return (entry.get("status") == "RESOLVED"
                and 0 < (entry.get("resolvedAt") or 0) < cutoff_ms)
    return 0 < (entry.get("timestamp") or 0) < cutoff_ms


def cleanup_old_logs(now_ms):
    """Deletes finished log entries older than LOG_RETENTION_DAYS, both copies
    (logs/{id} and racks/{rackId}/logs/{id}) in one update. Keeps the database small,
    so the app and this script download less. - Krushna Patel 2026-12-07"""
    cutoff_ms = now_ms - LOG_RETENTION_DAYS * 24 * 60 * 60 * 1000
    logs_ref = db.reference("logs")
    try:
        # Only entries created before the cutoff. Needs ".indexOn": ["locationId", "timestamp"] under "logs".
        candidates = logs_ref.order_by_child("timestamp").end_at(cutoff_ms).get() or {}
    except Exception as error:
        print(f"Cleanup: add \"timestamp\" to .indexOn under logs in the database rules ({error}). "
              "Reading every log once instead.")
        candidates = logs_ref.get() or {}

    updates = {}
    for log_id, entry in candidates.items():
        if is_old_log(entry, cutoff_ms):
            updates[f"logs/{log_id}"] = None
            if entry.get("rackId"):
                updates[f"racks/{entry['rackId']}/logs/{log_id}"] = None   # no-op if the rack is gone
    if updates:
        db.reference("/").update(updates)
    print(f"Cleanup: deleted {sum(1 for path in updates if path.startswith('logs/'))} log entries "
          f"older than {LOG_RETENTION_DAYS} days")


def monitor_rack(rack_id, states, now_ms, inject=None):
    """One cycle for one rack. Returns False when the rack no longer exists."""
    rack = db.reference(f"racks/{rack_id}").get()
    if rack is None:                     # deleted in the app: stop writing for it
        states.pop(rack_id, None)
        return False

    state = states.setdefault(rack_id, new_state())
    readings = read_sensors(state, now_ms, inject)

    issues = find_issues(readings)
    readings["status"] = {
        "condition": condition_of(issues),
        "healthScore": health_score(issues),
        "issues": issues,                # Firebase keeps no empty list: missing means no issues
    }
    db.reference(f"latest/{rack_id}").set(readings)
    db.reference(f"history/{rack_id}").push(readings)

    for issue in issues_to_raise(issues, rack.get("logs"), now_ms):
        entry = build_alert(rack_id, rack, issue, now_ms)
        log_id = raise_alert(rack_id, entry)
        send_push(rack, entry, log_id)
        print(f"  ALERT {issue} on {rack.get('name', rack_id)} ({log_id})")

    print(f"{rack.get('name', rack_id)}: {readings['status']['condition']} "
          f"score={readings['status']['healthScore']} issues={issues}")
    return True


def racks_to_monitor(selected):
    if selected:
        return selected
    return list((db.reference("racks").get(shallow=True) or {}).keys())


def main():
    parser = argparse.ArgumentParser(description="SentryRack rack monitor")
    parser.add_argument("racks", nargs="*", help="rack ids (default: every rack in the database)")
    parser.add_argument("--interval", type=int, default=INTERVAL_SEC, help="seconds between cycles")
    parser.add_argument("--inject", choices=["leak", "overcurrent", "highcurrent", "air"], help="force a problem")
    parser.add_argument("--once", action="store_true", help="run one cycle and stop")
    args = parser.parse_args()

    connect()
    print(f"Monitoring {', '.join(args.racks) if args.racks else 'all racks'} "
          f"every {args.interval}s (Ctrl+C to stop)")
    states = {}
    last_cleanup = 0   # log cleanup only in a continuous run, not with --once - Krushna Patel 2026-12-07
    try:
        while True:
            now_ms = int(time.time() * 1000)
            if not args.once and time.time() - last_cleanup >= CLEANUP_EVERY_SEC:
                try:
                    cleanup_old_logs(now_ms)
                except Exception as error:   # a failed cleanup never stops the monitor
                    print(f"Cleanup failed: {error}")
                last_cleanup = time.time()
            for rack_id in racks_to_monitor(args.racks):
                monitor_rack(rack_id, states, now_ms, args.inject)
            if args.once:
                break
            time.sleep(args.interval)
    except KeyboardInterrupt:
        print("Stopped.")


if __name__ == "__main__":
    main()
