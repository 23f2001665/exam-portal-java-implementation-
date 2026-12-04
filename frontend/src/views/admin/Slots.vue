<!-- views/admin/Slots.vue -->
<template>
  <div class="toolbar">
    <div class="filters">
      <select v-model="examFilter" class="inline-select" aria-label="Filter by examination">
        <option value="">All examinations</option>
        <option v-for="exam in examinations" :key="exam.id" :value="exam.id">{{ exam.name }}</option>
      </select>
      <select v-model="examinerFilter" class="inline-select" aria-label="Filter by examiner">
        <option value="">All examiners</option>
        <option v-for="examiner in examiners" :key="examiner.id" :value="examiner.id">{{ fullName(examiner) }}</option>
      </select>
      <select v-model="statusFilter" class="inline-select" aria-label="Filter by status">
        <option value="">Any status</option>
        <option v-for="status in STATUSES" :key="status" :value="status">{{ label(status) }}</option>
      </select>
      <label class="muted">
        From
        <input v-model="fromDate" type="date" class="inline-select" aria-label="Slots on or after" />
      </label>
      <span class="muted">{{ visibleSlots.length }} slot(s)</span>
    </div>
  </div>

  <div class="table-card">
    <table>
      <thead>
        <tr>
          <th>Date</th>
          <th>Time</th>
          <th>Examination</th>
          <th>Examiner</th>
          <th class="numeric">Booked</th>
          <th>Status</th>
          <th>Meeting link</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="slot in visibleSlots" :key="slot.id">
          <td>{{ formatDate(slot.date) }}</td>
          <td>{{ formatTime(slot.start_time) }} – {{ formatTime(slot.end_time) }}</td>
          <td>
            <RouterLink :to="{ name: 'AdminExaminationDetail', params: { id: slot.examination_id } }">
              {{ examById.get(slot.examination_id)?.name ?? "—" }}
            </RouterLink>
          </td>
          <td>{{ fullName(userById.get(slot.examiner_id)) }}</td>
          <td class="numeric">{{ slot.max_capacity - slot.available_seats }} / {{ slot.max_capacity }}</td>
          <td><StatusBadge :status="slot.status" /></td>
          <td>
            <a v-if="slot.meeting_link" :href="slot.meeting_link" target="_blank" rel="noopener noreferrer">Open</a>
            <span v-else class="muted">—</span>
          </td>
        </tr>
        <tr v-if="!loading && visibleSlots.length === 0">
          <td colspan="7" class="empty">No slots match these filters.</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { formatDate, formatTime, fullName, indexById, label } from "@/services/format";

const STATUSES = ["available", "full", "cancelled", "completed"];

const loading = ref(true);
const slots = ref([]);
const examinations = ref([]);
const examiners = ref([]);
const examFilter = ref("");
const examinerFilter = ref("");
const statusFilter = ref("");
const fromDate = ref("");

const examById = computed(() => indexById(examinations.value));
const userById = computed(() => indexById(examiners.value));

const visibleSlots = computed(() =>
  slots.value
    .filter((slot) => examFilter.value === "" || slot.examination_id === examFilter.value)
    .filter((slot) => examinerFilter.value === "" || slot.examiner_id === examinerFilter.value)
    .filter((slot) => statusFilter.value === "" || slot.status === statusFilter.value)
    .filter((slot) => fromDate.value === "" || slot.date >= fromDate.value)
    .sort((a, b) => `${a.date}${a.start_time}`.localeCompare(`${b.date}${b.start_time}`)),
);

onMounted(async () => {
  try {
    const [slotResponse, examResponse, examinerResponse] = await Promise.all([
      api.get("/slots/all"),
      api.get("/examinations/all"),
      api.get("/users/all", { params: { role: "examiner" } }),
    ]);
    slots.value = slotResponse.data.slots;
    examinations.value = examResponse.data.examinations;
    examiners.value = examinerResponse.data.users;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
});
</script>
