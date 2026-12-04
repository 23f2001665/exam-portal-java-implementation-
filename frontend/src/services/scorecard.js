// services/scorecard.js
// Builds a self-contained, printable HTML scorecard for one published result and downloads it.
import { formatDate, formatDateTime, formatTime, fullName, label } from "@/services/format";

const ESCAPES = { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" };

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, (char) => ESCAPES[char]);
}

function percent(marks, max) {
  const value = (Number(marks) / Number(max)) * 100;
  return Number.isFinite(value) ? `${value.toFixed(1)}%` : "—";
}

export function scorecardHtml(student, result) {
  const rows = result.scores
    .map(
      (score) => `<tr><td>${escapeHtml(score.criterion_name)}</td>` +
        `<td class="num">${escapeHtml(score.marks)}</td><td class="num">${escapeHtml(score.max_marks)}</td></tr>`,
    )
    .join("");
  const breakdown = result.scores.length
    ? `<h2>Rubric breakdown</h2><table><thead><tr><th>Criterion</th><th class="num">Marks</th>` +
      `<th class="num">Out of</th></tr></thead><tbody>${rows}</tbody></table>`
    : "";
  const remarks = result.remarks
    ? `<h2>Examiner feedback</h2><p class="remarks">${escapeHtml(result.remarks)}</p>`
    : "";

  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<title>Scorecard - ${escapeHtml(result.examination_name)}</title>
<style>
  body { font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; color: #17212f; max-width: 720px;
         margin: 32px auto; padding: 0 20px; }
  header { border-bottom: 3px solid #1f3a5f; padding-bottom: 12px; margin-bottom: 20px; }
  h1 { font-size: 22px; margin: 0 0 4px; } h2 { font-size: 16px; margin: 24px 0 8px; }
  .muted { color: #667085; margin: 0; }
  dl { display: grid; grid-template-columns: 160px 1fr; gap: 6px 12px; margin: 0; }
  dt { color: #667085; } dd { margin: 0; }
  .score { font-size: 32px; font-weight: 700; margin: 16px 0 0; }
  table { width: 100%; border-collapse: collapse; }
  th, td { text-align: left; padding: 8px; border-bottom: 1px solid #e2e6ec; }
  .num { text-align: right; font-variant-numeric: tabular-nums; }
  .remarks { white-space: pre-line; background: #e8eef7; padding: 12px; border-radius: 6px; }
  footer { margin-top: 32px; font-size: 12px; color: #667085; }
</style>
</head>
<body>
<header>
  <h1>Examination scorecard</h1>
  <p class="muted">Examination Management Portal</p>
</header>
<dl>
  <dt>Student</dt><dd>${escapeHtml(fullName(student))} (${escapeHtml(student.email)})</dd>
  <dt>Student ID</dt><dd>${escapeHtml(student.id)}</dd>
  <dt>Examination</dt><dd>${escapeHtml(result.examination_name)} (${escapeHtml(label(result.examination_type))})</dd>
  <dt>Course</dt><dd>${escapeHtml(result.course_code)} — ${escapeHtml(result.course_name)}</dd>
  <dt>Date</dt><dd>${escapeHtml(formatDate(result.examination_date))}, ${escapeHtml(formatTime(result.start_time))}–${escapeHtml(formatTime(result.end_time))}</dd>
  <dt>Examiner</dt><dd>${escapeHtml(result.examiner_name)}</dd>
  <dt>Evaluated on</dt><dd>${escapeHtml(formatDateTime(result.evaluation_date))}</dd>
</dl>
<p class="score">${escapeHtml(result.total_marks)} / ${escapeHtml(result.max_marks)}
  <span class="muted" style="font-size: 16px; font-weight: 400">(${percent(result.total_marks, result.max_marks)})</span></p>
${breakdown}
${remarks}
<footer>Generated ${escapeHtml(new Date().toLocaleString("en-GB"))}. Use your browser's Print command to save it as PDF.</footer>
</body>
</html>`;
}

export function downloadScorecard(student, result) {
  const html = scorecardHtml(student, result);
  const url = URL.createObjectURL(new Blob([html], { type: "text/html" }));
  const link = document.createElement("a");
  link.href = url;
  const slug = result.examination_name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
  link.download = `scorecard-${slug || result.examination_id}.html`;
  link.click();
  URL.revokeObjectURL(url);
}

export { percent };
