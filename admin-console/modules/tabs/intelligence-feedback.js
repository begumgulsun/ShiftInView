import { api } from "../api.js";
import { card, esc, panel, status } from "../ui.js";

export async function loadIntelligenceFeedback() {
  status("Loading analysis feedback…");
  const { data } = await api.intelligenceFeedback();
  const rows = data.feedback || [];
  panel().innerHTML = rows.map((item) => card(`
    <b>${esc(item.reason || "analysis feedback")}</b>
    <p>${esc(item.details || item.clusterId || "")}</p>
    <p class="meta">cluster ${esc(item.clusterId || "")} · ${esc(item.status || "open")}</p>
    <textarea data-note="${esc(item.id)}" placeholder="Moderator note"></textarea>
    <div class="actions">
      <button data-feedback="${esc(item.id)}" data-status="resolved">Resolve</button>
      <button class="secondary" data-feedback="${esc(item.id)}" data-status="needs_review">Needs review</button>
      <button class="secondary" data-feedback="${esc(item.id)}" data-status="dismissed">Dismiss</button>
    </div>
  `)).join("") || card("<p>No open analysis feedback.</p>");
  panel().querySelectorAll("[data-feedback]").forEach((button) => {
    button.onclick = async () => {
      const id = button.dataset.feedback;
      const note = panel().querySelector(`[data-note="${CSS.escape(id)}"]`).value;
      await api.resolveIntelligenceFeedback({ feedbackId: id, status: button.dataset.status, note });
      await loadIntelligenceFeedback();
    };
  });
}
