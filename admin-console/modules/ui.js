export const $ = (id) => document.getElementById(id);

export const esc = (value) => String(value ?? "").replace(
  /[&<>\"]/g,
  (character) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[character],
);

export const card = (html) => `<article class="row">${html}</article>`;
export const panel = () => $("panel");
export const status = (message) => { panel().innerHTML = card(`<p>${esc(message)}</p>`); };
