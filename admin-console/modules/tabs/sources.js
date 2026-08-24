import { api } from "../api.js";
import { card, esc, panel, status } from "../ui.js";

export async function loadSources() {
  status("Loading sources…");
  const { data } = await api.sources();
  const sources = data.sources || [];

  panel().innerHTML = `<div class="grid">${sources.map((source) => card(`
    <b>${esc(source.displayName || source.domain || source.id)}</b>
    <p class="meta">${esc(source.domain || "")} · transparency ${esc(source.transparencyScore ?? "—")} · ${esc(source.articleCount ?? 0)} articles</p>
    <input placeholder="Country" value="${esc(source.editorialCountry || "")}" data-country="${esc(source.id)}">
    <input placeholder="Category" value="${esc(source.editorialCategory || "")}" data-category="${esc(source.id)}">
    <textarea placeholder="Editorial note" data-note="${esc(source.id)}">${esc(source.editorialNote || "")}</textarea>
    <button data-save-source="${esc(source.id)}">Save metadata</button>
  `)).join("")}</div>`;

  panel().querySelectorAll("[data-save-source]").forEach((button) => {
    button.onclick = async () => {
      const sourceId = button.dataset.saveSource;
      await api.sourceMeta({
        sourceId,
        country: panel().querySelector(`[data-country="${CSS.escape(sourceId)}"]`).value,
        category: panel().querySelector(`[data-category="${CSS.escape(sourceId)}"]`).value,
        note: panel().querySelector(`[data-note="${CSS.escape(sourceId)}"]`).value,
      });
      button.textContent = "Saved";
    };
  });
}
