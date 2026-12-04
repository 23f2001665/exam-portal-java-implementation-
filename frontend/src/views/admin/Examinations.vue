<!-- views/admin/Examinations.vue -->
<template>
  <div class="toolbar">
    <div class="filters">
      <input
        v-model="filters.q"
        type="search"
        class="inline-select"
        placeholder="Search examinations"
        aria-label="Search examinations by name"
      />
      <select v-model="filters.status" class="inline-select" aria-label="Filter by status">
        <option value="">Any status</option>
        <option v-for="status in STATUSES" :key="status" :value="status">{{ label(status) }}</option>
      </select>
      <select v-model="filters.type" class="inline-select" aria-label="Filter by type">
        <option value="">Any type</option>
        <option v-for="type in TYPES" :key="type" :value="type">{{ label(type) }}</option>
      </select>
      <select v-model="filters.course_id" class="inline-select" aria-label="Filter by course">
        <option value="">Any course</option>
        <option v-for="course in courses" :key="course.id" :value="course.id">{{ course.code }}</option>
      </select>
      <span class="muted">{{ examinations.length }} examination(s)</span>
    </div>
    <button class="button primary" :disabled="courses.length === 0" @click="openCreate">New examination</button>
  </div>

  <p v-if="!loading && courses.length === 0" class="alert info">
    Create a course first; every examination belongs to one.
  </p>

  <div class="table-card">
    <table>
      <thead>
        <tr>
          <th>Examination</th>
          <th>Course</th>
          <th>Type</th>
          <th>Examiner</th>
          <th>Status</th>
          <th></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="exam in examinations" :key="exam.id">
          <td>
            <RouterLink :to="{ name: 'AdminExaminationDetail', params: { id: exam.id } }">
              <strong>{{ exam.name }}</strong>
            </RouterLink>
            <small>{{ exam.duration }} min · {{ exam.max_marks }} marks</small>
          </td>
          <td>{{ courseById.get(exam.course_id)?.code ?? "—" }}</td>
          <td>{{ label(exam.type) }}</td>
          <td>{{ exam.examiner_id ? fullName(userById.get(exam.examiner_id)) : "Unassigned" }}</td>
          <td>
            <StatusBadge :status="exam.status" />
            <span v-if="exam.results_published" class="badge green">Results published</span>
          </td>
          <td>
            <div class="actions">
              <button class="button secondary small" @click="openEdit(exam)">Edit</button>
              <button class="button danger small" @click="remove(exam)">Delete</button>
            </div>
          </td>
        </tr>
        <tr v-if="!loading && examinations.length === 0">
          <td colspan="6" class="empty">No examinations match.</td>
        </tr>
      </tbody>
    </table>
  </div>

  <Modal v-if="showForm" :title="editing ? 'Edit examination' : 'New examination'" @close="showForm = false">
    <ExaminationForm
      :examination="editing"
      :courses="courses"
      :examiners="examiners"
      @saved="onSaved"
      @cancel="showForm = false"
    />
  </Modal>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from "vue";
import { toast } from "vue-sonner";

import ExaminationForm from "@/components/ExaminationForm.vue";
import Modal from "@/components/Modal.vue";
import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { debounce } from "@/services/debounce";
import { fullName, indexById, label } from "@/services/format";

const STATUSES = ["draft", "slot_creation", "booking_open", "closed", "completed"];
const TYPES = ["assessment", "viva", "practical", "project_demo"];

const examinations = ref([]);
const filters = reactive({ q: "", status: "", type: "", course_id: "" });
const courses = ref([]);
const users = ref([]);
const loading = ref(true);
const showForm = ref(false);
const editing = ref(null);

const courseById = computed(() => indexById(courses.value));
const userById = computed(() => indexById(users.value));
const examiners = computed(() => users.value.filter((user) => user.role === "examiner"));

function filterParams() {
  return Object.fromEntries(Object.entries(filters).filter(([, value]) => value !== ""));
}

async function loadExaminations() {
  try {
    examinations.value = (await api.get("/examinations/all", { params: filterParams() })).data.examinations;
  } catch (err) {
    toast.error(err.message);
  }
}

const searchDebounced = debounce(loadExaminations);
watch(() => filters.q, searchDebounced);
watch(() => [filters.status, filters.type, filters.course_id], loadExaminations);

async function load() {
  try {
    const [examResponse, courseResponse, userResponse] = await Promise.all([
      api.get("/examinations/all", { params: filterParams() }),
      api.get("/courses/all"),
      api.get("/users/all"),
    ]);
    examinations.value = examResponse.data.examinations;
    courses.value = courseResponse.data.courses;
    users.value = userResponse.data.users;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  editing.value = null;
  showForm.value = true;
}

function openEdit(exam) {
  editing.value = exam;
  showForm.value = true;
}

async function onSaved() {
  showForm.value = false;
  await load();
}

async function remove(exam) {
  const warning =
    `Delete examination "${exam.name}"?\n\n` +
    "Its rubrics, slots, bookings and evaluations will be deleted too. This cannot be undone.";
  if (!window.confirm(warning)) return;
  try {
    await api.delete(`/examinations/${exam.id}`);
    toast.success("Examination deleted");
    await load();
  } catch (err) {
    toast.error(err.message);
  }
}

onMounted(load);
</script>
