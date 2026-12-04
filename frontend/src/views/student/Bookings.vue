<!-- views/student/Bookings.vue -->
<template>
  <p v-if="loading" class="muted">Loading…</p>

  <div v-else class="table-card">
    <table>
      <thead>
        <tr>
          <th>Examination</th>
          <th>Date</th>
          <th>Time</th>
          <th>Meeting link</th>
          <th>Status</th>
          <th>Cancel by</th>
          <th></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.booking.id">
          <td>
            <strong>{{ row.exam?.name ?? "—" }}</strong>
            <small>Booked on {{ formatDateTime(row.booking.booking_date) }}</small>
          </td>
          <td>{{ formatDate(row.slot?.date) }}</td>
          <td>{{ formatTime(row.slot?.start_time) }} – {{ formatTime(row.slot?.end_time) }}</td>
          <td>
            <a
              v-if="row.slot?.meeting_link && row.booking.status === 'booked'"
              :href="row.slot.meeting_link"
              target="_blank"
              rel="noopener noreferrer"
            >
              Open
            </a>
            <span v-else class="muted">—</span>
          </td>
          <td><StatusBadge :status="row.booking.status" /></td>
          <td>
            <template v-if="row.booking.status === 'booked'">{{ formatDateTime(row.exam?.slot_booking_end) }}</template>
            <span v-else class="muted">—</span>
          </td>
          <td>
            <button v-if="canCancel(row)" class="button danger small" @click="cancel(row)">Cancel</button>
            <span v-else-if="row.booking.status === 'booked'" class="muted">Deadline passed</span>
            <RouterLink
              v-else-if="row.booking.status === 'cancelled' && row.exam?.status === 'booking_open'"
              class="button secondary small"
              :to="{ name: 'StudentExaminationDetail', params: { id: row.exam.id } }"
            >
              Book again
            </RouterLink>
          </td>
        </tr>
        <tr v-if="rows.length === 0">
          <td colspan="7" class="empty">
            You have not booked any examination yet.
            <RouterLink :to="{ name: 'StudentExaminations' }">Browse examinations</RouterLink>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<script setup>
import { onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { loadMyBookings } from "@/services/bookings";
import { formatDate, formatDateTime, formatTime, parseDateTime } from "@/services/format";

const loading = ref(true);
const rows = ref([]);

async function load() {
  try {
    rows.value = await loadMyBookings();
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

// Mirrors the server rule: students cancel only while booking is open and before its deadline.
function canCancel(row) {
  return (
    row.booking.status === "booked" &&
    row.exam?.status === "booking_open" &&
    new Date() <= parseDateTime(row.exam.slot_booking_end)
  );
}

async function cancel(row) {
  if (!window.confirm(`Cancel your booking for "${row.exam?.name}"?`)) return;
  try {
    await api.patch(`/bookings/${row.booking.id}`, { status: "cancelled" });
    toast.success("Booking cancelled");
    await load();
  } catch (err) {
    toast.error(err.message);
  }
}

onMounted(load);
</script>
