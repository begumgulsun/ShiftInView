import { api } from "../api.js";
import { card, esc, panel, status } from "../ui.js";

export async function loadIngestion() {
  status("Loading source registry…");
  const { data } = await api.registry();
  const sources = data.sources || [];

  panel().innerHTML = sources.map((source) => card(`
    <b>${esc(source.displayName || source.id)}</b>
    <p class="meta">${esc(source.id)} · ${esc(source.lastIngestionStatus || "never run")}</p>
    <input data-name="${esc(source.id)}" value="${esc(source.displayName || source.id)}" placeholder="Display name">
    <input data-feed="${esc(source.id)}" value="${esc(source.feedUrl || "")}" placeholder="HTTPS RSS/Atom feed">
    <select data-tier="${esc(source.id)}">
      ${["core","standard","experimental"].map((v)=>`<option value="${v}" ${String(source.qualityTier || "standard")===v ? "selected" : ""}>${v}</option>`).join("")}
    </select>
    <select data-type="${esc(source.id)}">
      ${["primary","government","research","company_announcement","secondary"].map((v)=>`<option value="${v}" ${String(source.sourceType || "secondary")===v ? "selected" : ""}>${v}</option>`).join("")}
    </select>
    <textarea data-note="${esc(source.id)}" placeholder="Editorial/source-quality note">${esc(source.editorialNote || "")}</textarea>
    <label><input type="checkbox" data-enabled="${esc(source.id)}" ${source.enabled ? "checked" : ""}> Enabled</label>
    <label><input type="checkbox" data-allowed="${esc(source.id)}" ${source.ingestionAllowed ? "checked" : ""}> Editorially approved for ingestion</label>
    <div class="actions"><button data-save-registry="${esc(source.id)}">Save source</button></div>
  `)).join("") || card("<p>No configured ingestion sources.</p>");

  panel().querySelectorAll("[data-save-registry]").forEach((button) => {
    button.onclick = async () => {
      const sourceId = button.dataset.saveRegistry;
      await api.registryUpdate({
        sourceId,
        displayName: panel().querySelector(`[data-name="${CSS.escape(sourceId)}"]`).value,
        feedUrl: panel().querySelector(`[data-feed="${CSS.escape(sourceId)}"]`).value,
        qualityTier: panel().querySelector(`[data-tier="${CSS.escape(sourceId)}"]`).value,
        sourceType: panel().querySelector(`[data-type="${CSS.escape(sourceId)}"]`).value,
        editorialNote: panel().querySelector(`[data-note="${CSS.escape(sourceId)}"]`).value,
        enabled: panel().querySelector(`[data-enabled="${CSS.escape(sourceId)}"]`).checked,
        ingestionAllowed: panel().querySelector(`[data-allowed="${CSS.escape(sourceId)}"]`).checked,
      });
      button.textContent = "Saved";
    };
  });
}
