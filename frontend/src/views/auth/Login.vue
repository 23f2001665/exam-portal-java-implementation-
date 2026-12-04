<!-- views/auth/Login.vue -->
<template>
  <div class="center-page">
    <div class="panel auth-card">
      <h1>Login</h1>
      <p class="muted">Examination Management Portal</p>

      <form class="form-stack" @submit.prevent="login">
        <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
        <label class="field">
          Email
          <input v-model="user.email" type="email" autocomplete="username" required />
        </label>
        <label class="field">
          Password
          <input v-model="user.password" type="password" autocomplete="current-password" required />
        </label>
        <button class="button primary wide" type="submit" :disabled="submitting">Login</button>
      </form>

      <p class="auth-switch">
        Don't have an account? <RouterLink :to="{ name: 'Register' }">Register</RouterLink>
      </p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { toast } from "vue-sonner";

import api from "@/services/api";
import { getUserDashboard } from "@/services/getUserDashboard";
import { useAuthStore } from "@/stores/auth";

const router = useRouter();
const authStore = useAuthStore();

const user = reactive({
  email: "",
  password: "",
});

const errorMessage = ref("");
const submitting = ref(false);

async function login() {
  errorMessage.value = "";
  submitting.value = true;

  try {
    const response = await api.post("/login", {
      email: user.email,
      password: user.password,
    });

    const { user_info } = response.data;
    authStore.setUser(user_info);
    await router.push(getUserDashboard(user_info.role));
    toast.success("Login successful");
  } catch (err) {
    errorMessage.value = err.message;
  } finally {
    submitting.value = false;
  }
}
</script>
