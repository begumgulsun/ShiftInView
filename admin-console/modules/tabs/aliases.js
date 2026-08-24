import { api } from "../api.js";
import { $, card, panel } from "../ui.js";

export async function loadAliases() {
  panel().innerHTML = card(`
    <h2>Canonical alias</h2>
    <select id="aliasType">
      <option value="entity">Entity</option>
      <option value="topic">Topic</option>
    </select>
    <input id="alias" placeholder="Alias, e.g. DeepMind">
    <input id="canonical" placeholder="Canonical label, e.g. Google DeepMind">
    <button id="saveAlias">Save alias</button>
    <p class="muted">Aliases improve normalization without changing historical source text.</p>
  `);

  $("saveAlias").onclick = async () => {
    await api.alias({
      type: $("aliasType").value,
      alias: $("alias").value,
      canonical: $("canonical").value,
    });
    $("saveAlias").textContent = "Saved";
  };
}
