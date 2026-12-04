// Connects the page to Firebase Realtime Database and redraws it in real time.
// The Android app writes to /analytics (see AnalyticsRepository.java); this page only reads.
// @author Anvesh Rachakonda  @date 2026-12-02
import { initializeApp } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-app.js";
import { getDatabase, ref, onValue } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-database.js";
import { render, setStatus } from "./analytics-view.js";

const firebaseConfig = {
    projectId: "sentryrack",
    databaseURL: "https://sentryrack-default-rtdb.firebaseio.com"
};

const db = getDatabase(initializeApp(firebaseConfig));
let latest = {};

// 1. Any new event from any phone -> page updates straight away
onValue(ref(db, "analytics"), snapshot => {
    latest = snapshot.val() || {};
    render(latest);
}, error => setStatus("offline", "Cannot read data: " + error.message));

// 2. Connection state shown in the header
onValue(ref(db, ".info/connected"), snap =>
    snap.val() ? setStatus("live", "Live") : setStatus("offline", "Offline – reconnecting…"));

// 3. The 24 h / 7 day windows move with time, so recount every minute
setInterval(() => render(latest), 60 * 1000);
