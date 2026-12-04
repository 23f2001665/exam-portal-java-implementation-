<!-- views/admin/Courses.vue -->
<template>
  <div class="toolbar">
    <h2>{{ courses.length }} course(s)</h2>
    <button class="button primary" @click="openCreate">New course</button>
  </div>

  <div class="table-card">
    <table>
      <thead>
        <tr>
          <th>Code</th>
          <th>Name</th>
          <th>Description</th>
          <th>Status</th>
          <th></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="course in courses" :key="course.id">
          <td><strong>{{ course.code }}</strong></td>
          <td>{{ course.name }}</td>
          <td class="muted">{{ course.description ?? "—" }}</td>
          <td><StatusBadge :status="course.status" /></td>
          <td>
            <div class="actions">
              <button class="button secondary small" @click="openEdit(course)">Edit</button>
              <button class="button danger small" @click="remove(course)">Delete</button>
            </div>
          </td>
        </tr>
        <tr v-if="!loading && courses.length === 0">
          <td colspan="5" class="empty">No courses yet. Create the first one.</td>
        </tr>
      </tbody>
    </table>
  </div>

  <Modal v-if="showForm" :title="editingId ? 'Edit course' : 'New course'" @close="showForm = false">
    <form class="form-stack" @submit.prevent="save">
      <div class="form-row">
        <label class="field">
          Code
          <input v-model="form.code" type="text" maxlength="32" required />
        </label>
        <label class="field">
          Status
          <select v-model="form.status">
            <option value="active">Active</option>
            <option value="inactive">Inactive</option>
          </select>
        </label>
      </div>
      <label class="field">
        Name
        <input v-model="form.name" type="text" maxlength="160" required />
      </label>
      <label class="field">
        Description
        <textarea v-model="form.description"></textarea>
      </label>
      <div class="modal-actions">
        <button class="button secondary" type="button" @click="showForm = false">Cancel</button>
        <button class="button primary" type="submit" :disabled="saving">Save</button>
      </div>
    </form>
  </Modal>
</template>

<script setup>
import { onMounted, reactive, ref } from "vue";
import { toast } from "vue-sonner";

import Modal from "@/components/Modal.vue";
import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";

const courses = ref([]);
const loading = ref(true);
const showForm = ref(false);
const saving = ref(false);
const editingId = ref(null);
const form = reactive({ code: "", name: "", description: "", status: "active" });

async function load() {
  try {
    const response = await api.get("/courses/all");
    courses.value = response.data.courses;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  editingId.value = null;
  Object.assign(form, { code: "", name: "", description: "", status: "active" });
  showForm.value = true;
}

function openEdit(course) {
  editingId.value = course.id;
  Object.assign(form, {
    code: course.code,
    name: course.name,
    description: course.description ?? "",
    status: course.status,
  });
  showForm.value = true;
}

async function save() {
  saving.value = true;
  try {
    if (editingId.value) {
      await api.patch(`/courses/${editingId.value}`, { ...form });
      toast.success("Course updated");
    } else {
      await api.post("/courses/create", { ...form });
      toast.success("Course created");
    }
    showForm.value = false;
    await load();
  } catch (err) {
    toast.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function remove(course) {
  const warning =
    `Delete course ${course.code}?\n\n` +
    "All of its examinations, slots, bookings and evaluations will be deleted too. This cannot be undone.";
  if (!window.confirm(warning)) return;
  try {
    await api.delete(`/courses/${course.id}`);
    toast.success("Course deleted");
    await load();
  } catch (err) {
    toast.error(err.message);
  }
}

onMounted(load);
</script>
