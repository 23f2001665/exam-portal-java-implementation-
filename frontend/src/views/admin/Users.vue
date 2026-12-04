<!-- views/admin/Users.vue -->
<template>
  <div class="toolbar">
    <div class="filters">
      <input
        v-model="query"
        type="search"
        class="inline-select"
        placeholder="Search name or email"
        aria-label="Search users by name or email"
      />
      <select v-model="roleFilter" class="inline-select" aria-label="Filter by role">
        <option value="">All roles</option>
        <option value="student">Students</option>
        <option value="examiner">Examiners</option>
        <option value="admin">Admins</option>
      </select>
      <span class="muted">{{ users.length }} user(s)</span>
    </div>
    <button class="button primary" @click="openCreate">New examiner</button>
  </div>

  <div class="table-card">
    <table>
      <thead>
        <tr>
          <th>Name</th>
          <th>Email</th>
          <th>Role</th>
          <th>Department</th>
          <th>Phone</th>
          <th>Status</th>
          <th></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="user in users" :key="user.id">
          <td><strong>{{ fullName(user) }}</strong></td>
          <td>{{ user.email }}</td>
          <td>{{ label(user.role) }}</td>
          <td>{{ user.department ?? "—" }}</td>
          <td>{{ user.phone ?? "—" }}</td>
          <td><StatusBadge :status="user.is_active ? 'active' : 'inactive'" /></td>
          <td>
            <div v-if="user.role !== 'admin'" class="actions">
              <button class="button secondary small" @click="openEdit(user)">Edit</button>
              <button v-if="user.is_active" class="button danger small" @click="setActive(user, false)">
                Deactivate
              </button>
              <button v-else class="button secondary small" @click="setActive(user, true)">Activate</button>
            </div>
          </td>
        </tr>
        <tr v-if="!loading && users.length === 0">
          <td colspan="7" class="empty">No users match this search.</td>
        </tr>
      </tbody>
    </table>
  </div>

  <Modal v-if="showForm" title="New examiner" @close="showForm = false">
    <form class="form-stack" @submit.prevent="createExaminer">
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
        Email
        <input v-model="form.email" type="email" autocomplete="off" required />
      </label>
      <div class="form-row">
        <label class="field">
          Department
          <input v-model="form.department" type="text" maxlength="120" />
        </label>
        <label class="field">
          Phone
          <input v-model="form.phone" type="tel" :pattern="PHONE_PATTERN" placeholder="+91 98765 43210" />
        </label>
      </div>
      <label class="field">
        Initial password
        <input v-model="form.password" type="password" autocomplete="new-password" minlength="6" required />
      </label>
      <div class="modal-actions">
        <button class="button secondary" type="button" @click="showForm = false">Cancel</button>
        <button class="button primary" type="submit" :disabled="saving">Create examiner</button>
      </div>
    </form>
  </Modal>

  <Modal v-if="editing" :title="`Edit ${label(editing.role).toLowerCase()}`" @close="editing = null">
    <form class="form-stack" @submit.prevent="saveEdit">
      <p class="muted" style="margin: 0">{{ editing.email }}</p>
      <div class="form-row">
        <label class="field">
          First name
          <input v-model="editForm.first_name" type="text" maxlength="80" required />
        </label>
        <label class="field">
          Last name
          <input v-model="editForm.last_name" type="text" maxlength="80" />
        </label>
      </div>
      <div class="form-row">
        <label class="field">
          Department
          <input v-model="editForm.department" type="text" maxlength="120" />
        </label>
        <label class="field">
          Phone
          <input v-model="editForm.phone" type="tel" :pattern="PHONE_PATTERN" />
        </label>
      </div>
      <div class="modal-actions">
        <button class="button secondary" type="button" @click="editing = null">Cancel</button>
        <button class="button primary" type="submit" :disabled="saving">Save changes</button>
      </div>
    </form>
  </Modal>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from "vue";
import { toast } from "vue-sonner";

import Modal from "@/components/Modal.vue";
import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { debounce } from "@/services/debounce";
import { fullName, label } from "@/services/format";

// Same rule as the server: digits, spaces, brackets and dashes, optionally a leading +. Browsers
// compile `pattern` with the `v` flag, where ( ) and - must be escaped inside a character class.
const PHONE_PATTERN = "\\+?[0-9 \\(\\)\\-]{6,31}";

const users = ref([]);
const loading = ref(true);
const query = ref("");
const roleFilter = ref("");
const showForm = ref(false);
const saving = ref(false);
const form = reactive({ first_name: "", last_name: "", email: "", department: "", phone: "", password: "" });
const editing = ref(null);
const editForm = reactive({ first_name: "", last_name: "", department: "", phone: "" });

async function load() {
  try {
    const params = { q: query.value || undefined, role: roleFilter.value || undefined };
    users.value = (await api.get("/users/all", { params })).data.users;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

const loadDebounced = debounce(load);
watch(query, loadDebounced);
watch(roleFilter, load);

function openCreate() {
  Object.assign(form, { first_name: "", last_name: "", email: "", department: "", phone: "", password: "" });
  showForm.value = true;
}

async function createExaminer() {
  saving.value = true;
  try {
    await api.post("/users/create_examiner", { ...form });
    toast.success("Examiner created");
    showForm.value = false;
    await load();
  } catch (err) {
    toast.error(err.message);
  } finally {
    saving.value = false;
  }
}

function openEdit(user) {
  editing.value = user;
  Object.assign(editForm, {
    first_name: user.first_name,
    last_name: user.last_name ?? "",
    department: user.department ?? "",
    phone: user.phone ?? "",
  });
}

async function saveEdit() {
  saving.value = true;
  try {
    // Empty strings clear the optional fields on the server.
    await api.patch(`/users/${editing.value.id}`, { ...editForm });
    toast.success("User updated");
    editing.value = null;
    await load();
  } catch (err) {
    toast.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function setActive(user, active) {
  if (!active && !window.confirm(`Deactivate ${fullName(user)}? They will be logged out and unable to log in.`)) {
    return;
  }
  try {
    await api.post(`/users/${user.id}/${active ? "activate" : "deactivate"}`, {});
    toast.success(active ? "User activated" : "User deactivated");
    await load();
  } catch (err) {
    toast.error(err.message);
  }
}

onMounted(load);
</script>
