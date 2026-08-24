import { api } from "../api.js";
import { card, esc, panel, status } from "../ui.js";

export async function loadClusters() {
  status("Loading cluster reviews…");
  const { data } = await api.clusters();
  const clusters = data.clusters || [];

  panel().innerHTML = clusters.map((cluster) => card(`
    <b>${esc(cluster.title || cluster.id)}</b>
    <p class="meta">${esc(cluster.id)} · cohesion ${esc(cluster.cohesionScore ?? "—")} · ${esc(cluster.sourceCount ?? 0)} sources</p>
    <input placeholder="Optional merge target cluster ID" data-merge-input="${esc(cluster.id)}">
    <div class="actions">
      <button data-resolve-cluster="${esc(cluster.id)}">Mark reviewed</button>
      <button class="secondary" data-merge-cluster="${esc(cluster.id)}">Merge into target</button>
    </div>
  `)).join("") || card("<p>No clusters awaiting review.</p>");

  panel().querySelectorAll("[data-resolve-cluster]").forEach((button) => {
    button.onclick = async () => {
      await api.resolveCluster({
        clusterId: button.dataset.resolveCluster,
        note: "Reviewed in ShiftInView Operations",
      });
      await loadClusters();
    };
  });

  panel().querySelectorAll("[data-merge-cluster]").forEach((button) => {
    button.onclick = async () => {
      const loserId = button.dataset.mergeCluster;
      const input = panel().querySelector(`[data-merge-input="${CSS.escape(loserId)}"]`);
      const winnerId = input.value.trim();
      if (!winnerId) {
        window.alert("Enter a target cluster ID.");
        return;
      }
      await api.merge({ winnerId, loserId });
      await loadClusters();
    };
  });
}
