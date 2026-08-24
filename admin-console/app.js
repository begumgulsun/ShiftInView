import { auth, onAuthStateChanged, signInWithEmailAndPassword, signOut } from "./modules/firebase.js";
import { $, status } from "./modules/ui.js";
import { loadReports } from "./modules/tabs/reports.js";
import { loadClusters } from "./modules/tabs/clusters.js";
import { loadSources } from "./modules/tabs/sources.js";
import { loadIngestion } from "./modules/tabs/ingestion.js";
import { loadContent } from "./modules/tabs/content.js";
import { loadAliases } from "./modules/tabs/aliases.js";
import { loadIntelligenceFeedback } from "./modules/tabs/intelligence-feedback.js";
import { loadMaintenance } from "./modules/tabs/maintenance.js";

const loaders = {
  reports: loadReports,
  clusters: loadClusters,
  sources: loadSources,
  ingestion: loadIngestion,
  content: loadContent,
  aliases: loadAliases,
  intelligence: loadIntelligenceFeedback,
  maintenance: loadMaintenance,
};

async function requireAdmin(user) {
  const token = await user.getIdTokenResult(true);
  if (token.claims.admin !== true) {
    throw new Error("This account does not have the Firebase admin custom claim.");
  }
}

document.querySelectorAll("nav button").forEach((button) => {
  button.onclick = () => {
    document.querySelectorAll("nav button").forEach((item) => item.classList.remove("active"));
    button.classList.add("active");
    loaders[button.dataset.tab]().catch((error) => status(error.message));
  };
});

$("signin").onclick = async () => {
  try {
    $("authStatus").textContent = "Signing in…";
    await signInWithEmailAndPassword(auth, $("email").value, $("password").value);
  } catch (error) {
    $("authStatus").textContent = error.message;
  }
};

$("signout").onclick = () => signOut(auth);

onAuthStateChanged(auth, async (user) => {
  if (!user) {
    $("auth").hidden = false;
    $("app").hidden = true;
    $("signout").hidden = true;
    return;
  }
  try {
    await requireAdmin(user);
    $("auth").hidden = true;
    $("app").hidden = false;
    $("signout").hidden = false;
    await loadReports();
  } catch (error) {
    $("authStatus").textContent = error.message;
    await signOut(auth);
  }
});
