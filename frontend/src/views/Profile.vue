<!-- views/Profile.vue -->
<template>
  <div class="panel" style="max-width: 560px">
    <dl class="details">
      <div>
        <dt>Email</dt>
        <dd>{{ authStore.user.email }}</dd>
      </div>
      <div>
        <dt>Role</dt>
        <dd>{{ label(authStore.user.role) }}</dd>
      </div>
      <div v-if="authStore.user.department">
        <dt>Department</dt>
        <dd>{{ authStore.user.department }}</dd>
      </div>
    </dl>

    <form class="form-stack" @submit.prevent="save">
      <div class="form-row">
        <label class="field">
          First name
          <input v-model="form.first_name" type="text" maxlength="80" required />
        </label>
        <label class="field">
          Last name
          <input v-model="form.last_name" type="text" maxlength="80" />
        </label>
      </div>
      <label class="field">
        Phone
        <input v-model="form.phone" type="tel" :pattern="PHONE_PATTERN" autocomplete="tel" placeholder="+91 98765 43210" />
      </label>
      <div class="modal-actions">
        <button class="button primary" type="submit" :disabled="saving">Save changes</button>
      </div>
    </form>
  </div>
</template>

<script setup>
import { reactive, ref } from "vue";
import { toast } from "vue-sonner";

import api from "@/services/api";
import { label } from "@/services/format";
import { useAuthStore } from "@/stores/auth";

const authStore = useAuthStore();

// Same rule as the server; ( ) and - are escaped because browsers compile `pattern` with the v flag.
const PHONE_PATTERN = "\\+?[0-9 \\(\\)\\-]{6,31}";

const form = reactive({
  first_name: authStore.user.first_name,
  last_name: authStore.user.last_name ?? "",
  phone: authStore.user.phone ?? "",
});
const saving = ref(false);

async function save() {
  saving.value = true;
  try {
    const response = await api.patch("/user_info", { ...form });
    authStore.setUser(response.data.user_info);
    toast.success("Profile updated");
  } catch (err) {
    toast.error(err.message);
  } finally {
    saving.value = false;
  }
}
</script>
