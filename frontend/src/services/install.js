// services/install.js
// "Install app" support. navigator.install() is preferred when the browser has it; otherwise the
// beforeinstallprompt event (Chromium) is captured and replayed from the button. The event can fire
// before the button exists, so listening starts as soon as this module is imported.
import { computed, ref } from "vue";

const supportsWebInstall = typeof Navigator !== "undefined" && typeof Navigator.prototype.install === "function";
const deferredPrompt = ref(null);
const installed = ref(false);

if (typeof window !== "undefined") {
  window.addEventListener("beforeinstallprompt", (event) => {
    event.preventDefault();
    deferredPrompt.value = event;
  });
  window.addEventListener("appinstalled", () => {
    installed.value = true;
    deferredPrompt.value = null;
  });
}

export const canInstall = computed(() => !installed.value && (supportsWebInstall || deferredPrompt.value !== null));

/**
 * Must be called straight from a click handler: both mechanisms need the user's activation.
 * @returns {Promise<"installed" | "dismissed">}
 */
export async function installApp() {
  if (supportsWebInstall) {
    await navigator.install();
    installed.value = true;
    return "installed";
  }
  // The event is single-use: take it before awaiting the user's choice.
  const promptEvent = deferredPrompt.value;
  deferredPrompt.value = null;
  if (!promptEvent) return "dismissed";
  await promptEvent.prompt();
  const { outcome } = await promptEvent.userChoice;
  return outcome === "accepted" ? "installed" : "dismissed";
}
