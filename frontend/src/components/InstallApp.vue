<!-- components/InstallApp.vue -->
<!-- Shown only when the browser can install the portal as a desktop or home-screen app. -->
<template>
  <button
    v-if="canInstall"
    class="button secondary small"
    type="button"
    :aria-disabled="busy ? 'true' : null"
    @click="install"
  >
    Install app
  </button>
</template>

<script setup>
import { ref } from "vue";
import { toast } from "vue-sonner";

import { canInstall, installApp } from "@/services/install";

const busy = ref(false);

async function install() {
  // aria-disabled instead of disabled, so pressing the button does not drop keyboard focus.
  if (busy.value) return;
  busy.value = true;
  try {
    const outcome = await installApp();
    if (outcome === "installed") toast.success("Exam Portal was installed");
  } catch (error) {
    if (error?.name !== "AbortError") {
      toast.error("The app could not be installed");
      console.error(error);
    }
  } finally {
    busy.value = false;
  }
}
</script>
