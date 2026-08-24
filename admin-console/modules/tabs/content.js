import { api } from "../api.js";
import { card, esc, panel, status } from "../ui.js";

export async function loadContent() {
  status("Loading content review…");
  const { data } = await api.content();
  const articles = data.articles || [];

  panel().innerHTML = articles.map((article) => card(`
    <b>${esc(article.title || article.id)}</b>
    <p class="meta">${esc((article.qualityFlags || []).join(" · ") || "Editorial review requested")}</p>
    <textarea data-review-note="${esc(article.id)}" placeholder="Review note"></textarea>
    <div class="actions">
      <button data-review-article="${esc(article.id)}" data-review-action="reviewed">Reviewed</button>
      <button class="secondary" data-review-article="${esc(article.id)}" data-review-action="needs_correction">Needs correction</button>
      <button class="secondary" data-review-article="${esc(article.id)}" data-review-action="dismissed">Dismiss flag</button>
    </div>
  `)).join("") || card("<p>No content currently needs review.</p>");

  panel().querySelectorAll("[data-review-article]").forEach((button) => {
    button.onclick = async () => {
      const articleId = button.dataset.reviewArticle;
      const note = panel().querySelector(`[data-review-note="${CSS.escape(articleId)}"]`).value;
      await api.reviewArticle({ articleId, action: button.dataset.reviewAction, note });
      await loadContent();
    };
  });
}
