import { api } from "../api.js";
import { card, esc, panel, status } from "../ui.js";

function enforcementButton(report) {
  const type = String(report.targetType || "").toLowerCase();
  if (type === "comment") return `<button class="danger" data-enforce="remove" data-target-type="comment" data-target-id="${esc(report.targetId || "")}" data-report-id="${esc(report.id)}">Remove comment</button>`;
  if (type === "user") return `<button class="danger" data-enforce="suspend" data-target-type="user" data-target-id="${esc(report.targetId || "")}" data-report-id="${esc(report.id)}">Suspend public profile</button>`;
  if (type === "public_share") return `<button class="danger" data-enforce="remove" data-target-type="public_share" data-target-id="${esc(report.targetId || "")}" data-report-id="${esc(report.id)}">Remove public share</button>`;
  return "";
}

export async function loadReports() {
  status("Loading reports…");
  const { data } = await api.reports();
  const reports = data.reports || [];

  panel().innerHTML = reports.map((report) => card(`
    <b>${esc(report.targetType || "Report")}</b>
    <p>${esc(report.targetLabel || report.reason || report.targetId || "")}</p>
    <p>${esc(report.reason || "")}</p>
    <span class="pill">${esc(report.status || "open")}</span>
    <div class="actions">
      ${enforcementButton(report)}
      <button data-report="${esc(report.id)}" data-action="resolved">Resolve</button>
      <button class="secondary" data-report="${esc(report.id)}" data-action="dismissed">Dismiss</button>
      <button class="secondary" data-report="${esc(report.id)}" data-action="escalated">Escalate</button>
    </div>
  `)).join("") || card("<p>No open reports.</p>");

  panel().querySelectorAll("[data-report]").forEach((button) => {
    button.onclick = async () => {
      await api.moderate({ reportId: button.dataset.report, action: button.dataset.action });
      await loadReports();
    };
  });

  panel().querySelectorAll("[data-enforce]").forEach((button) => {
    button.onclick = async () => {
      await api.moderateSocial({
        targetType: button.dataset.targetType,
        targetId: button.dataset.targetId,
        action: button.dataset.enforce,
      });
      await api.moderate({ reportId: button.dataset.reportId, action: "resolved", note: `Enforced: ${button.dataset.enforce}` });
      await loadReports();
    };
  });
}
