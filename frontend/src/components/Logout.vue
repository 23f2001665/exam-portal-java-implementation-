<!-- components/Logout.vue -->
<template>
  <button class="button secondary small" @click="logout">Logout</button>
</template>

<script setup>
import { useRouter } from "vue-router";
import { toast } from "vue-sonner";

import api from "@/services/api";
import { useAuthStore } from "@/stores/auth";

const authStore = useAuthStore();
const router = useRouter();

async function logout() {
  try {
    await api.post("/logout");
  } catch (error) {
    // A 401 means the session was already gone, which is the outcome we wanted anyway.
    if (error.status !== 401) {
      toast.error(error.message);
      return;
    }
  }
  authStore.clearUser();
  await router.push({ name: "Login" });
  toast.success("Logout successful");
}
</script>
