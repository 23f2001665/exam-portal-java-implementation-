<!-- views/student/Examinations.vue -->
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
      <select v-model="filters.type" class="inline-select" aria-label="Filter by type">
        <option value="">Any type</option>
        <option v-for="type in TYPES" :key="type" :value="type">{{ label(type) }}</option>
      </select>
      <select v-model="filters.course_id" class="inline-select" aria-label="Filter by course">
        <option value="">Any course</option>
        <option v-for="course in courses" :key="course.id" :value="course.id">
          {{ course.code }} — {{ course.name }}
        </option>
      </select>
      <span class="muted">{{ examinations.length }} open</span>
    </div>
  </div>

  <p v-if="loading" class="muted">Loading…</p>
  <p v-else-if="examinations.length === 0" class="panel empty">
    {{ filtered ? "No open examinations match your search." : "No examinations are open for booking right now." }}
  </p>

  <div v-else class="card-grid">
    <div v-for="exam in examinations" :key="exam.id" class="panel">
      <div>
        <StatusBadge v-if="bookingByExam.get(exam.id)" :status="bookingByExam.get(exam.id).status" />
        <span v-else class="badge blue">Open for booking</span>
      </div>
      <h3>{{ exam.name }}</h3>
      <p class="muted" style="margin: 0">
        {{ courseById.get(exam.course_id)?.name ?? "—" }} · {{ label(exam.type) }} · {{ exam.duration }} min ·
        {{ exam.max_marks }} marks
      </p>
      <p class="muted" style="margin: 0">Booking closes {{ formatDateTime(exam.slot_booking_end) }}</p>
      <div class="actions">
        <RouterLink class="button primary" :to="{ name: 'StudentExaminationDetail', params: { id: exam.id } }">
          {{ bookingByExam.get(exam.id)?.status === "booked" ? "View booking" : "Choose a slot" }}
        </RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { debounce } from "@/services/debounce";
import { formatDateTime, indexById, label } from "@/services/format";

const TYPES = ["assessment", "viva", "practical", "project_demo"];

const loading = ref(true);
const filters = reactive({ q: "", type: "", course_id: "" });
const filtered = computed(() => Object.values(filters).some((value) => value !== ""));
const examinations = ref([]);
const courses = ref([]);
const bookings = ref([]);

const courseById = computed(() => indexById(courses.value));
const bookingByExam = computed(() => new Map(bookings.value.map((booking) => [booking.examination_id, booking])));

function filterParams() {
  return Object.fromEntries(Object.entries(filters).filter(([, value]) => value !== ""));
}

// Students only ever see examinations open for booking; the filters narrow that list.
async function search() {
  try {
    examinations.value = (await api.get("/examinations/all", { params: filterParams() })).data.examinations;
  } catch (err) {
    toast.error(err.message);
  }
}

watch(() => filters.q, debounce(search));
watch(() => [filters.type, filters.course_id], search);

onMounted(async () => {
  try {
    const [examResponse, courseResponse, bookingResponse] = await Promise.all([
      api.get("/examinations/all", { params: filterParams() }),
      api.get("/courses/all"),
      api.get("/bookings/all"),
    ]);
    examinations.value = examResponse.data.examinations;
    courses.value = courseResponse.data.courses;
    bookings.value = bookingResponse.data.bookings;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
});
</script>
