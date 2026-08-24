import { api } from "../api.js";
import { card, esc, panel } from "../ui.js";

function pipelineFailureCard(article) {
  const failedAt = article.pipelineFailedAt ? new Date(article.pipelineFailedAt).toLocaleString() : "Unknown time";
  return card(`
    <b>${esc(article.title || "Untitled article")}</b>
    <p class="meta">${esc(article.sourceName || "Unknown source")} · ${esc(failedAt)}</p>
    <p><span class="pill danger-pill">${esc(article.pipelineErrorCode || "unknown")}</span> ${esc(article.pipelineErrorMessage || "No error message recorded.")}</p>
    <div class="actions"><button class="retryPipeline" data-article-id="${esc(article.id)}" ${article.retryPending ? "disabled" : ""}>${article.retryPending ? "Retry pending" : "Retry pipeline"}</button></div>
    <p class="meta retryStatus" aria-live="polite"></p>
  `);
}

async function loadFailedPipelines() {
  const host = document.getElementById("failedPipelines");
  const count = document.getElementById("failedPipelineCount");
  host.innerHTML = card(`<p class="meta">Loading failed pipeline records…</p>`);
  const { data } = await api.failedPipelines({});
  const rows = Array.isArray(data.articles) ? data.articles : [];
  count.textContent = rows.length ? `${rows.length} failed article pipeline${rows.length === 1 ? "" : "s"}` : "No failed article pipelines";
  host.innerHTML = rows.length
    ? rows.map(pipelineFailureCard).join("")
    : card(`<p>No failed article pipelines were found in the latest operational view.</p>`);

  host.querySelectorAll(".retryPipeline").forEach((button) => {
    button.onclick = async () => {
      const row = button.closest(".row");
      const output = row.querySelector(".retryStatus");
      button.disabled = true;
      output.textContent = "Retry requested…";
      try {
        await api.retryFailedPipeline({ articleId: button.dataset.articleId });
        output.textContent = "Retry queued. Refreshing operational state…";
        setTimeout(() => loadFailedPipelines().catch((error) => { output.textContent = error.message; }), 1200);
      } catch (error) {
        output.textContent = error.message;
        button.disabled = false;
      }
    };
  });
}

export async function loadMaintenance() {
  panel().innerHTML = [
    card(`
      <b>Discovery search index</b>
      <p class="meta">Backfill discovery prefix keys for clusters created before the discovery index existed. This is an admin-only maintenance operation.</p>
      <div class="actions"><button id="backfillDiscovery">Backfill discovery index</button></div>
      <p id="backfillDiscoveryStatus" class="meta" aria-live="polite"></p>
    `),
    card(`
      <b>Article pipeline recovery</b>
      <p class="meta">Failures are persisted by the server pipeline. Retry only re-runs a failed article through the normal idempotent pipeline; it does not edit article content.</p>
      <div class="actions"><button id="refreshFailedPipelines" class="secondary">Refresh failures</button></div>
      <p id="failedPipelineCount" class="meta" aria-live="polite"></p>
    `),
    `<section id="failedPipelines" class="stack"></section>`,
  ].join("");

  const button = document.getElementById("backfillDiscovery");
  const output = document.getElementById("backfillDiscoveryStatus");
  button.onclick = async () => {
    button.disabled = true;
    let afterId = "";
    let total = 0;
    let pages = 0;
    try {
      while (pages < 100) {
        const { data } = await api.backfillDiscovery({ limit: 250, afterId });
        total += Number(data.indexed || 0);
        pages += 1;
        output.textContent = `Indexed ${total} clusters…`;
        if (data.done) {
          output.textContent = `Discovery index is current. ${total} clusters processed in this run.`;
          return;
        }
        if (!data.nextAfterId || data.nextAfterId === afterId) throw new Error("Backfill cursor did not advance.");
        afterId = data.nextAfterId;
      }
      throw new Error("Backfill stopped after 100 pages. Run it again to continue if the dataset is larger.");
    } catch (error) {
      output.textContent = error.message;
    } finally {
      button.disabled = false;
    }
  };

  document.getElementById("refreshFailedPipelines").onclick = () => loadFailedPipelines().catch((error) => {
    document.getElementById("failedPipelineCount").textContent = error.message;
  });
  await loadFailedPipelines();
}
