
#!/usr/bin/env python3
"""
SentryRack Interactive Rack Monitor

Features:
- Retrieves rack IDs and names from Firebase.
- Allows rack selection using numbered CLI options.
- Allows manual sensor event creation.
- Runs monitoring in the background.
- No random sensor events or repetitive status messages.
- Preserves Firebase alerts, history, health scores and notifications.

Run:
    python3 rackMonitor.py

Optional:
    python3 rackMonitor.py --interval 10
    python3 rackMonitor.py RACK_ID RACK_ID_2
"""

import argparse
import math
import os
import secrets
import threading
import time

# ============================================================
# RULES
# ============================================================

CURRENT_CRITICAL_A = 10
CURRENT_HIGH_A = 8

AQI_POOR = 4
AQI_ELEVATED = 3

TVOC_POOR = 400
TVOC_ELEVATED = 250

COOLDOWN_SEC = 5 * 60

ISSUES = {
    "LEAK": ("CRITICAL", 50),
    "OVER_CURRENT": ("CRITICAL", 30),
    "POOR_AIR": ("CRITICAL", 30),
    "HIGH_CURRENT": ("WARNING", 10),
    "ELEVATED_AIR": ("WARNING", 10),
    "DOOR_OPEN": ("HEALTHY", 10),
}

SEVERITY_ORDER = {
    "CRITICAL": 0,
    "WARNING": 1,
    "HEALTHY": 2,
}

PUSH_SEVERITIES = ("CRITICAL", "WARNING")
PUSH_TOPIC_PREFIX = "alerts_"

# ============================================================
# SETTINGS
# ============================================================

SERVICE_ACCOUNT = os.environ.get(
    "SERVICE_ACCOUNT", "serviceAccountKey.json"
)

DATABASE_URL = os.environ.get(
    "DATABASE_URL",
    "https://sentryrack-default-rtdb.firebaseio.com/"
)

INTERVAL_SEC = int(os.environ.get("INTERVAL_SEC", "10"))

db = None

# Protects simulated sensor states shared by the menu and monitor.
state_lock = threading.Lock()

# Signals the background monitor to stop.
stop_event = threading.Event()


# ============================================================
# FIREBASE CONNECTION
# ============================================================

def connect():

    import firebase_admin

    from firebase_admin import credentials
    from firebase_admin import db as firebase_db

    global db

    if not firebase_admin._apps:

        firebase_admin.initialize_app(
            credentials.Certificate(SERVICE_ACCOUNT),
            {
                "databaseURL": DATABASE_URL
            }
        )

    db = firebase_db


def get_racks(selected_ids=None):

    """Retrieve rack information directly from Firebase."""

    racks = db.reference("racks").get() or {}

    if selected_ids:
        racks = {
            rack_id: racks[rack_id]
            for rack_id in selected_ids
            if rack_id in racks
        }

    return {
        rack_id: rack
        for rack_id, rack in racks.items()
        if isinstance(rack, dict)
    }


# ============================================================
# SENSOR STATE
# ============================================================

def new_state():

    """Normal sensor readings for a newly initialized rack."""

    return {
        "door_open": False,
        "amps": 4.0,
        "eco2": 450,
        "tvoc": 20,
        "leak": False,
    }


# Each rack maintains its own independent sensor state.
states = {}


# ============================================================
# SENSOR READING GENERATION
# ============================================================

def read_sensors(state, timestamp):

    """Generate sensor readings from the manually controlled state."""

    x = 20 if state["door_open"] else 900
    y = 0
    z = 0

    magnitude = math.sqrt(
        x * x + y * y + z * z
    )

    hall = {
        "x": round(x, 1),
        "y": round(y, 1),
        "z": round(z, 1),
        "magnitude": round(magnitude, 1),
        "unit": "uT",
        "doorOpen": state["door_open"],
        "timestamp": timestamp,
    }

    water = {
        "leak": state["leak"],
        "timestamp": timestamp,
    }

    amps = round(state["amps"], 2)

    current = {
        "value": amps,
        "powerW": round(amps * 120, 1),
    }

    eco2 = state["eco2"]
    tvoc = state["tvoc"]

    aqi = 1 + min(4, eco2 // 500)

    air = {
        "aqi": aqi,
        "tvoc": tvoc,
        "eco2": eco2,
    }

    return {
        "timestamp": timestamp,
        "hall": hall,
        "door": {
            "open": state["door_open"]
        },
        "waterLevel": water,
        "current": current,
        "airQuality": air,
    }


# ============================================================
# ISSUE DETECTION
# ============================================================

def find_issues(readings):

    found = []

    if readings["waterLevel"]["leak"]:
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

    return sorted(
        found,
        key=lambda issue: SEVERITY_ORDER[
            ISSUES[issue][0]
        ]
    )


def condition_of(issues):

    severities = [
        ISSUES[issue][0]
        for issue in issues
    ]

    if "CRITICAL" in severities:
        return "CRITICAL"

    if "WARNING" in severities:
        return "WARNING"

    return "HEALTHY"


def health_score(issues):

    return max(
        0,
        100 - sum(
            ISSUES[issue][1]
            for issue in issues
        )
    )


# ============================================================
# ALERT MANAGEMENT
# ============================================================

def issues_to_raise(issues, logs, now_ms):

    alerts = [
        entry
        for entry in (logs or {}).values()
        if isinstance(entry, dict)
        and entry.get("type") == "ALERT"
    ]

    to_raise = []

    for issue in issues:

        if ISSUES[issue][0] == "HEALTHY":
            continue

        same = [
            alert
            for alert in alerts
            if alert.get("issue") == issue
        ]

        if any(
            alert.get("status") == "ACTIVE"
            for alert in same
        ):
            continue

        last_resolved = max(
            [
                alert.get("resolvedAt", 0)
                for alert in same
                if alert.get("status") == "RESOLVED"
            ],
            default=0
        )

        if (
            last_resolved
            and now_ms - last_resolved < COOLDOWN_SEC * 1000
        ):
            continue

        to_raise.append(issue)

    return to_raise


def build_alert(rack_id, rack, issue, now_ms):

    return {
        "type": "ALERT",
        "rackId": rack_id,
        "rackName": rack.get("name", ""),
        "locationId": rack.get("locationId", ""),
        "issue": issue,
        "severity": ISSUES[issue][0],
        "status": "ACTIVE",
        "timestamp": now_ms,
        "source": "script",
    }


# ============================================================
# FIREBASE ALERT STORAGE
# ============================================================

def raise_alert(rack_id, entry):

    log_id = (
        f"{entry['timestamp']}-"
        f"{secrets.token_hex(3)}"
    )

    db.reference("/").update({

        f"logs/{log_id}": entry,

        f"racks/{rack_id}/logs/{log_id}": entry,

    })

    return log_id


# ============================================================
# PUSH NOTIFICATIONS
# ============================================================

def send_push(rack, entry, log_id):

    if (
        entry["severity"] not in PUSH_SEVERITIES
        or not entry["locationId"]
    ):
        return

    from firebase_admin import messaging

    def name_of(table, key):

        return (
            db.reference(f"{table}/{key}/name").get() or ""
        ) if key else ""

    try:

        messaging.send(
            messaging.Message(

                topic=(
                    PUSH_TOPIC_PREFIX
                    + entry["locationId"]
                ),

                data={
                    "logId": log_id,
                    "issue": entry["issue"],
                    "severity": entry["severity"],
                    "rackName": entry["rackName"],

                    "floorName": str(
                        name_of("floors", rack.get("floorId"))
                    ),

                    "roomName": str(
                        name_of("rooms", rack.get("roomId"))
                    ),
                },

                android=messaging.AndroidConfig(
                    priority="high"
                ),
            )
        )

    except Exception as error:

        print(f"\nPush notification failed: {error}")


# ============================================================
# MONITORING ONE RACK
# ============================================================

def monitor_rack(rack_id):

    rack = db.reference(
        f"racks/{rack_id}"
    ).get()

    if rack is None:

        return

    # Copy readings while holding the lock so that the CLI
    # cannot change them halfway through a monitoring cycle.

    with state_lock:

        if rack_id not in states:
            states[rack_id] = new_state()

        readings = read_sensors(
            states[rack_id],
            int(time.time() * 1000)
        )

    now_ms = readings["timestamp"]

    issues = find_issues(readings)

    readings["status"] = {

        "condition": condition_of(issues),

        "healthScore": health_score(issues),

        "issues": issues,

    }

    # Update latest sensor readings.
    db.reference(
        f"latest/{rack_id}"
    ).set(readings)

    # Save historical sensor readings.
    db.reference(
        f"history/{rack_id}"
    ).push(readings)

    # Generate alerts when required.
    for issue in issues_to_raise(
        issues,
        rack.get("logs"),
        now_ms
    ):

        entry = build_alert(
            rack_id,
            rack,
            issue,
            now_ms
        )

        log_id = raise_alert(
            rack_id,
            entry
        )

        send_push(
            rack,
            entry,
            log_id
        )

        print(
            f"\nALERT: {issue} on "
            f"{rack.get('name', rack_id)}"
        )


# ============================================================
# BACKGROUND MONITORING
# ============================================================

def monitoring_loop(rack_ids, interval):

    """
    Runs continuously in the background.

    The CLI remains available while monitoring is running.
    No repetitive status messages are printed.
    """

    while not stop_event.is_set():

        for rack_id in list(rack_ids):

            if stop_event.is_set():
                break

            try:

                monitor_rack(rack_id)

            except Exception as error:

                print(
                    f"\nMonitoring error for {rack_id}: {error}"
                )

        stop_event.wait(interval)


# ============================================================
# SENSOR EVENT CONTROLS
# ============================================================

def apply_event(rack_id, option):

    """Apply an event only to the selected rack."""

    with state_lock:

        state = states[rack_id]

        if option == 1:

            state["leak"] = True
            message = "Water leak activated."

        elif option == 2:

            state["amps"] = 9.0
            message = "High current activated (9A)."

        elif option == 3:

            state["amps"] = 11.0
            message = "Over-current activated (11A)."

        elif option == 4:

            state["eco2"] = 2000
            state["tvoc"] = 450
            message = "Poor air quality activated."

        elif option == 5:

            state["eco2"] = 1200
            state["tvoc"] = 300
            message = "Elevated air quality activated."

        elif option == 6:

            state["door_open"] = True
            message = "Rack door opened."

        elif option == 7:

            state["door_open"] = False
            message = "Rack door closed."

        elif option == 8:

            states[rack_id] = new_state()
            message = "All events reset. Sensors returned to normal."

        else:

            return

    print(f"\nSUCCESS: {message}")

    print(
        "The new readings will be processed "
        "during the next monitoring cycle."
    )


# ============================================================
# DISPLAY SENSOR READINGS
# ============================================================

def display_status(rack_id):

    with state_lock:

        state = states[rack_id].copy()

    aqi = 1 + min(
        4,
        state["eco2"] // 500
    )

    print("\n========== SENSOR READINGS ==========")

    print(f"Rack ID:       {rack_id}")

    print(
        f"Water Leak:    "
        f"{'DETECTED' if state['leak'] else 'NORMAL'}"
    )

    print(f"Current:       {state['amps']:.2f} A")

    print(f"Power:         {state['amps'] * 120:.1f} W")

    print(f"Air Quality:   AQI {aqi}")

    print(f"eCO2:          {state['eco2']} ppm")

    print(f"TVOC:          {state['tvoc']} ppb")

    print(
        f"Door:          "
        f"{'OPEN' if state['door_open'] else 'CLOSED'}"
    )

    print("=====================================\n")


# ============================================================
# RACK EVENT MENU
# ============================================================

def rack_menu(rack_id, rack):

    rack_name = rack.get("name", "Unnamed Rack")

    while True:

        print("\n======================================")
        print("          SENTRYRACK CONTROL")
        print("======================================")

        print(f"Selected Rack: {rack_name}")
        print(f"Firebase ID:   {rack_id}")

        print("--------------------------------------")

        print("1. Simulate Water Leak")
        print("2. Simulate High Current")
        print("3. Simulate Over Current")
        print("4. Simulate Poor Air Quality")
        print("5. Simulate Elevated Air Quality")
        print("6. Open Rack Door")
        print("7. Close Rack Door")
        print("8. Reset All Events")
        print("9. View Sensor Readings")

        print("--------------------------------------")

        print("0. Back to Rack Selection")

        print("======================================")

        choice = input("Enter selection: ").strip()

        if choice == "0":

            break

        elif choice in ("1", "2", "3", "4", "5", "6", "7", "8"):

            apply_event(
                rack_id,
                int(choice)
            )

        elif choice == "9":

            display_status(rack_id)

        else:

            print("\nInvalid selection. Please try again.")


# ============================================================
# MAIN RACK SELECTION MENU
# ============================================================

def rack_selection_menu(rack_ids):

    while not stop_event.is_set():

        try:

            racks = get_racks(rack_ids)

        except Exception as error:

            print(f"\nUnable to retrieve racks: {error}")

            input("Press Enter to retry...")

            continue

        if not racks:

            print("\nNo racks were found in Firebase.")

            print("Check that your database contains a racks/ node.")

            input("\nPress Enter to try again...")

            continue

        print("\n======================================")
        print("           SENTRYRACK")
        print("======================================")

        print("Monitoring service is running.")

        print("\nAvailable Racks:")

        rack_list = list(racks.items())

        for index, (rack_id, rack) in enumerate(
            rack_list,
            start=1
        ):

            print(
                f"{index}. "
                f"{rack.get('name', 'Unnamed Rack')} "
                f"(ID: {rack_id})"
            )

        print("\n--------------------------------------")

        print("R. Refresh Rack List")
        print("0. Exit")

        print("======================================")

        choice = input("Select a rack: ").strip().lower()

        if choice == "0":

            break

        elif choice == "r":

            print("\nRefreshing rack list...")

            continue

        try:

            selected_index = int(choice) - 1

            if not 0 <= selected_index < len(rack_list):

                raise ValueError

        except ValueError:

            print("\nInvalid selection.")

            continue

        rack_id, rack = rack_list[selected_index]

        # Initialize this rack's independent sensor state.
        with state_lock:

            if rack_id not in states:
                states[rack_id] = new_state()

        rack_menu(
            rack_id,
            rack
        )


# ============================================================
# MAIN
# ============================================================

def main():

    parser = argparse.ArgumentParser(
        description="SentryRack Interactive Monitor"
    )

    parser.add_argument(
        "racks",
        nargs="*",
        help="Optional Firebase rack IDs to monitor"
    )

    parser.add_argument(
        "--interval",
        type=int,
        default=INTERVAL_SEC,
        help="Monitoring interval in seconds"
    )

    args = parser.parse_args()

    if args.interval < 1:

        parser.error("--interval must be at least 1")

    print("\nConnecting to Firebase...")

    try:

        connect()

        racks = get_racks(args.racks)

    except Exception as error:

        print(f"\nFirebase connection failed: {error}")

        return

    if not racks:

        print("\nNo matching racks found in Firebase.")

        return

    rack_ids = list(racks.keys())

    # Initialize the independent state for every selected rack.
    with state_lock:

        for rack_id in rack_ids:

            states[rack_id] = new_state()

    print("\n======================================")
    print("       SENTRYRACK CONNECTED")
    print("======================================")

    print("Firebase connection successful.")

    print(f"Racks loaded: {len(rack_ids)}")

    print("Monitoring service started.")

    print("Sensor events can now be controlled from the menu.")

    print("======================================")

    # Start background monitoring.
    monitor_thread = threading.Thread(
        target=monitoring_loop,
        args=(rack_ids, args.interval),
        daemon=True
    )

    monitor_thread.start()

    try:

        rack_selection_menu(rack_ids)

    except KeyboardInterrupt:

        print("\nExiting SentryRack...")

    finally:

        stop_event.set()

        monitor_thread.join(timeout=args.interval + 5)

        print("\nSentryRack monitoring stopped.")


if __name__ == "__main__":

    main()
