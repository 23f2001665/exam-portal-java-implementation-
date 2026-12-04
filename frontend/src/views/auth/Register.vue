<!-- views/auth/Register.vue -->
<template>
  <div class="center-page">
    <div class="panel auth-card">
      <h1>Register</h1>
      <p class="muted">Create a student account</p>

      <form class="form-stack" @submit.prevent="register">
        <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
        <div class="form-row">
          <label class="field">
            First name
            <input v-model="user.first_name" type="text" autocomplete="given-name" required />
          </label>
          <label class="field">
            Last name
            <input v-model="user.last_name" type="text" autocomplete="family-name" />
          </label>
        </div>
        <label class="field">
          Email
          <input v-model="user.email" type="email" autocomplete="username" required />
        </label>
        <label class="field">
          Password
          <input v-model="user.password" type="password" autocomplete="new-password" minlength="6" required />
        </label>
        <label class="field">
          Confirm password
          <input v-model="confirmPassword" type="password" autocomplete="new-password" required />
        </label>
        <button class="button primary wide" type="submit" :disabled="submitting">Register</button>
      </form>

      <p class="auth-switch">
        Already have an account? <RouterLink :to="{ name: 'Login' }">Login</RouterLink>
      </p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { toast } from "vue-sonner";

import api from "@/services/api";

const router = useRouter();

const user = reactive({
  first_name: "",
  last_name: "",
  email: "",
  password: "",
});

const confirmPassword = ref("");
const errorMessage = ref("");
const submitting = ref(false);

async function register() {
  errorMessage.value = "";

  if (user.password !== confirmPassword.value) {
    errorMessage.value = "Passwords do not match";
    return;
  }

  submitting.value = true;
  try {
    await api.post("/register", { ...user });
    await router.push({ name: "Login" });
    toast.success("Registration successful. Please log in.");
  } catch (err) {
    errorMessage.value = err.message;
  } finally {
    submitting.value = false;
  }
}
</script>
