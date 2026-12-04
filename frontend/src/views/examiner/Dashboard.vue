<!-- views/examiner/Dashboard.vue -->
<template>
  <p v-if="loading" class="muted">Loading…</p>
  <template v-else>
    <div class="stats-grid">
      <div class="stat-card">
        <span>Assigned examinations</span>
        <strong>{{ examinations.length }}</strong>
      </div>
      <div class="stat-card">
        <span>Slots created</span>
        <strong>{{ slots.length }}</strong>
      </div>
      <div class="stat-card">
        <span>Booked students</span>
        <strong>{{ bookedStudents }}</strong>
      </div>
      <div class="stat-card">
        <span>Pending evaluations</span>
        <strong>{{ pendingCount }}</strong>
      </div>
      <div class="stat-card">
        <span>Open for slot creation</span>
        <strong>{{ slotCreationCount }}</strong>
      </div>
    </div>

    <section class="section">
      <div class="toolbar">
        <h2>Upcoming slots</h2>
        <RouterLink v-if="pendingCount > 0" class="button primary" :to="{ name: 'ExaminerEvaluations' }">
          Evaluate students
        </RouterLink>
      </div>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Date</th>
              <th>Time</th>
              <th>Examination</th>
              <th>Seats</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="slot in upcomingSlots" :key="slot.id">
              <td>{{ formatDate(slot.date) }}</td>
              <td>{{ formatTime(slot.start_time) }} – {{ formatTime(slot.end_time) }}</td>
              <td>
                <RouterLink :to="{ name: 'ExaminerExaminationDetail', params: { id: slot.examination_id } }">
                  {{ examById.get(slot.examination_id)?.name ?? "—" }}
                </RouterLink>
              </td>
              <td>{{ slot.max_capacity - slot.available_seats }} of {{ slot.max_capacity }} booked</td>
              <td><StatusBadge :status="slot.status" /></td>
            </tr>
            <tr v-if="upcomingSlots.length === 0">
              <td colspan="5" class="empty">No upcoming slots.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </template>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { formatDate, formatTime, indexById } from "@/services/format";

const loading = ref(true);
const examinations = ref([]);
const slots = ref([]);
const pendingCount = ref(0);
const summary = ref({});

const examById = computed(() => indexById(examinations.value));
// Students holding a seat in one of this examiner's slots, whether still to be examined or already evaluated.
const bookedStudents = computed(
  () => Number(summary.value.booked_bookings ?? 0) + Number(summary.value.completed_bookings ?? 0),
);
const slotCreationCount = computed(
  () => examinations.value.filter((exam) => exam.status === "slot_creation").length,
);
const upcomingSlots = computed(() => {
  const today = new Date().toLocaleDateString("en-CA"); // YYYY-MM-DD in local time
  return slots.value
    .filter((slot) => slot.date >= today)
    .sort((a, b) => `${a.date}${a.start_time}`.localeCompare(`${b.date}${b.start_time}`));
});

onMounted(async () => {
  try {
    const [examResponse, slotResponse, pendingResponse, summaryResponse] = await Promise.all([
      api.get("/examinations/all"),
      api.get("/slots/all"),
      api.get("/evaluations/pending"),
      api.get("/summary/bookings"),
    ]);
    examinations.value = examResponse.data.examinations;
    slots.value = slotResponse.data.slots;
    pendingCount.value = pendingResponse.data.evaluations.length;
    summary.value = summaryResponse.data.bookings_summary;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
});
</script>
