<!-- views/admin/Bookings.vue -->
<template>
  <div class="toolbar">
    <div class="filters">
      <input
        v-model="query"
        type="search"
        class="inline-select"
        placeholder="Student, email or examination"
        aria-label="Search bookings by student name, email or examination"
      />
      <select v-model="statusFilter" class="inline-select" aria-label="Filter by status">
        <option value="">Any status</option>
        <option value="booked">Booked</option>
        <option value="completed">Completed</option>
        <option value="cancelled">Cancelled</option>
      </select>
      <span class="muted">{{ bookings.length }} booking(s)</span>
    </div>
  </div>

  <div class="table-card">
    <table>
      <thead>
        <tr>
          <th>Student</th>
          <th>Examination</th>
          <th>Slot</th>
          <th>Examiner</th>
          <th>Booked on</th>
          <th>Status</th>
          <th></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="booking in bookings" :key="booking.id">
          <td>
            <strong>{{ booking.student_name }}</strong>
            <small>{{ booking.student_email }}</small>
          </td>
          <td>{{ booking.examination_name }}</td>
          <td>
            {{ formatDate(booking.slot_date) }}, {{ formatTime(booking.start_time) }}–{{ formatTime(booking.end_time) }}
          </td>
          <td>{{ booking.examiner_name }}</td>
          <td>{{ formatDateTime(booking.booking_date) }}</td>
          <td><StatusBadge :status="booking.status" /></td>
          <td>
            <RouterLink
              class="button secondary small"
              :to="{ name: 'AdminExaminationDetail', params: { id: booking.examination_id } }"
            >
              {{ booking.status === "booked" ? "Reschedule / cancel" : "View" }}
            </RouterLink>
          </td>
        </tr>
        <tr v-if="!loading && bookings.length === 0">
          <td colspan="7" class="empty">No bookings match this search.</td>
        </tr>
      </tbody>
    </table>
  </div>
  <p v-if="bookings.length >= 500" class="muted">Showing the 500 most recent matches; narrow the search to see others.</p>
</template>

<script setup>
import { onMounted, ref, watch } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { debounce } from "@/services/debounce";
import { formatDate, formatDateTime, formatTime } from "@/services/format";

const loading = ref(true);
const bookings = ref([]);
const query = ref("");
const statusFilter = ref("");

async function load() {
  try {
    const params = { q: query.value || undefined, status: statusFilter.value || undefined };
    bookings.value = (await api.get("/bookings/search", { params })).data.bookings;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

watch(query, debounce(load));
watch(statusFilter, load);
onMounted(load);
</script>
