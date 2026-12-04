// services/format.js
// The API uses wall-clock values without a time zone: "2026-01-31T09:30:00", "2026-01-31", "09:30:00".

const dateFormat = new Intl.DateTimeFormat("en-GB", { day: "2-digit", month: "short", year: "numeric" });

export function formatDate(value) {
  if (!value) return "—";
  const [year, month, day] = value.slice(0, 10).split("-").map(Number);
  return dateFormat.format(new Date(year, month - 1, day));
}

export function formatTime(value) {
  return value ? value.slice(0, 5) : "—";
}

export function formatDateTime(value) {
  if (!value) return "—";
  return `${formatDate(value)}, ${value.slice(11, 16)}`;
}

/** API date-time -> value for <input type="datetime-local">. */
export function toInputDateTime(value) {
  return value ? value.slice(0, 16) : "";
}

/** "booking_open" -> "Booking open" */
export function label(value) {
  if (!value) return "";
  const text = String(value).replaceAll("_", " ");
  return text.charAt(0).toUpperCase() + text.slice(1);
}

export function fullName(user) {
  if (!user) return "—";
  return user.full_name ?? [user.first_name, user.last_name].filter(Boolean).join(" ");
}

/**
 * Parses an API wall-clock date-time as local time. The server is authoritative for windows and
 * deadlines; this only decides what the UI offers, assuming the browser shares the portal's zone.
 */
export function parseDateTime(value) {
  return value ? new Date(value.replace(" ", "T")) : null;
}

/** "before", "open" or "after" the window [start, end] right now. */
export function windowState(start, end, now = new Date()) {
  if (now < parseDateTime(start)) return "before";
  if (now > parseDateTime(end)) return "after";
  return "open";
}

export function indexById(items) {
  return new Map(items.map((item) => [item.id, item]));
}
