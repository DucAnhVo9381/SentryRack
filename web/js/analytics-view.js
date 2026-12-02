// Turns the raw /analytics data into the cards, table and 7-day chart.
// Pure JavaScript (no Firebase), so it is easy to test.
// Data shape: { home_screen: { "2026120214": 3, ... }, settings_screen: {...}, view_all_button: {...} }
// Keys are UTC hours "yyyyMMddHH", values are how many times it happened in that hour.
// @author Anvesh Rachakonda  @date 2026-12-02

export const EVENTS = [
    { key: "home_screen", label: "Access Home screen (Dashboard)", short: "Home screen", color: "var(--home)" },
    { key: "settings_screen", label: "Access Settings screen", short: "Settings screen", color: "var(--settings)" },
    { key: "view_all_button", label: "\"View all\" button (Dashboard)", short: "\"View all\" button", color: "var(--button)" }
];

const HOUR_MS = 60 * 60 * 1000;
const DAY_MS = 24 * HOUR_MS;

// "2026120214" -> time in ms of the START of that UTC hour
export function hourKeyToMs(key) {
    const y = +key.slice(0, 4), m = +key.slice(4, 6) - 1, d = +key.slice(6, 8), h = +key.slice(8, 10);
    return Date.UTC(y, m, d, h);
}

// Sums every hour bucket that started within the last `windowMs`
export function countSince(buckets, windowMs, now) {
    const currentHour = Math.floor(now / HOUR_MS) * HOUR_MS;
    const first = currentHour - windowMs + HOUR_MS;      // 24 h -> the last 24 hour buckets
    let total = 0;
    for (const [key, value] of Object.entries(buckets || {})) {
        const start = hourKeyToMs(key);
        if (start >= first && start <= currentHour) total += Number(value) || 0;
    }
    return total;
}

// Totals per local calendar day for the last 7 days (oldest first)
export function dailyTotals(buckets, now) {
    const days = [];
    const today = new Date(now);
    today.setHours(0, 0, 0, 0);
    for (let i = 6; i >= 0; i--) {
        const start = new Date(today);
        start.setDate(today.getDate() - i);
        days.push({ start: start.getTime(), end: start.getTime() + DAY_MS, total: 0 });
    }
    for (const [key, value] of Object.entries(buckets || {})) {
        const t = hourKeyToMs(key);
        const day = days.find(d => t >= d.start && t < d.end);
        if (day) day.total += Number(value) || 0;
    }
    return days;
}

let previous = {};

export function render(data, now = Date.now()) {
    const cards = document.getElementById("cards");
    const body = document.getElementById("usageBody");
    cards.innerHTML = "";
    body.innerHTML = "";

    for (const ev of EVENTS) {
        const buckets = (data || {})[ev.key];
        const last24 = countSince(buckets, DAY_MS, now);
        const last7 = countSince(buckets, 7 * DAY_MS, now);

        cards.insertAdjacentHTML("beforeend", `
            <div class="card" style="--accent:${ev.color}">
                <div class="label">${ev.short}</div>
                <div class="big">${last24}</div>
                <div class="sub">last 24 hrs · <b>${last7}</b> in 7 days</div>
            </div>`);

        const changed = previous[ev.key] !== undefined && previous[ev.key] !== last24;
        previous[ev.key] = last24;
        body.insertAdjacentHTML("beforeend", `
            <tr class="${changed ? "flash" : ""}" style="--accent:${ev.color}">
                <td><span class="action"><span class="swatch"></span>${ev.label}</span></td>
                <td>${last24} times</td>
                <td>${last7} times</td>
            </tr>`);
    }

    renderChart(data || {}, now);
    document.getElementById("updated").textContent =
        "Updated " + new Date(now).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit", second: "2-digit" });
}

// Grouped bar chart (one group per day, one bar per action) drawn as SVG
function renderChart(data, now) {
    const series = EVENTS.map(ev => ({ ev, days: dailyTotals(data[ev.key], now) }));
    const max = Math.max(1, ...series.flatMap(s => s.days.map(d => d.total)));
    const W = 960, H = 280, left = 40, bottom = 34, top = 14;
    const plotH = H - bottom - top, groupW = (W - left) / 7, barW = Math.min(26, (groupW - 24) / EVENTS.length);

    let svg = `<svg viewBox="0 0 ${W} ${H}" role="img" aria-label="Actions per day for the last 7 days">`;
    for (let i = 0; i <= 4; i++) {
        const v = Math.round(max * i / 4), y = top + plotH - plotH * i / 4;
        svg += `<line class="grid" x1="${left}" x2="${W}" y1="${y}" y2="${y}"/>`;
        svg += `<text class="axis" x="${left - 8}" y="${y + 4}" text-anchor="end">${v}</text>`;
    }
    series[0].days.forEach((day, d) => {
        const gx = left + d * groupW + (groupW - barW * EVENTS.length) / 2;
        series.forEach((s, i) => {
            const v = s.days[d].total, h = plotH * v / max, x = gx + i * barW, y = top + plotH - h;
            svg += `<rect x="${x + 2}" y="${y}" width="${barW - 4}" height="${h}" rx="4" fill="${s.ev.color}"><title>${s.ev.short}: ${v}</title></rect>`;
        });
        const label = new Date(day.start).toLocaleDateString([], { weekday: "short", day: "numeric" });
        svg += `<text class="axis" x="${left + d * groupW + groupW / 2}" y="${H - 10}" text-anchor="middle">${label}</text>`;
    });
    document.getElementById("chart").innerHTML = svg + "</svg>";
    document.getElementById("legend").innerHTML = EVENTS.map(ev =>
        `<span><i class="swatch" style="--accent:${ev.color}"></i>${ev.short}</span>`).join("");
}

export function setStatus(state, text) {
    const el = document.getElementById("status");
    el.className = "status " + state;
    document.getElementById("statusText").textContent = text;
}
