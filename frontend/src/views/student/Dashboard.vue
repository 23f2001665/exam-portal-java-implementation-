<!-- views/student/Dashboard.vue -->
<template>
  <p v-if="loading" class="muted">Loading…</p>
  <template v-else>
    <div class="stats-grid">
      <div class="stat-card">
        <span>Available examinations</span>
        <strong>{{ summary.available_examinations }}</strong>
      </div>
      <div class="stat-card">
        <span>Available slots</span>
        <strong>{{ summary.available_slots }}</strong>
      </div>
      <div class="stat-card">
        <span>Upcoming examinations</span>
        <strong>{{ summary.upcoming_examinations }}</strong>
      </div>
      <div class="stat-card">
        <span>Published results</span>
        <strong>{{ summary.published_results }}</strong>
      </div>
    </div>

    <section class="section">
      <div class="toolbar">
        <h2>Your booked slots</h2>
        <RouterLink class="button secondary" :to="{ name: 'StudentBookings' }">All bookings</RouterLink>
      </div>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Examination</th>
              <th>Date</th>
              <th>Time</th>
              <th>Meeting link</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in upcoming" :key="row.booking.id">
              <td><strong>{{ row.exam?.name ?? "—" }}</strong></td>
              <td>{{ formatDate(row.slot?.date) }}</td>
              <td>{{ formatTime(row.slot?.start_time) }} – {{ formatTime(row.slot?.end_time) }}</td>
              <td>
                <a v-if="row.slot?.meeting_link" :href="row.slot.meeting_link" target="_blank" rel="noopener noreferrer">
                  Open
                </a>
                <span v-else class="muted">—</span>
              </td>
            </tr>
            <tr v-if="upcoming.length === 0">
              <td colspan="4" class="empty">You have no upcoming examinations.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="section">
      <div class="toolbar">
        <h2>Open for booking</h2>
        <RouterLink class="button primary" :to="{ name: 'StudentExaminations' }">Browse examinations</RouterLink>
      </div>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Examination</th>
              <th>Type</th>
              <th>Booking closes</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="exam in openExams" :key="exam.id">
              <td><strong>{{ exam.name }}</strong></td>
              <td>{{ label(exam.type) }}</td>
              <td>{{ formatDateTime(exam.slot_booking_end) }}</td>
              <td>
                <span v-if="bookedExamIds.has(exam.id)" class="badge green">Booked</span>
                <RouterLink
                  v-else
                  class="button secondary small"
                  :to="{ name: 'StudentExaminationDetail', params: { id: exam.id } }"
                >
                  Choose a slot
                </RouterLink>
              </td>
            </tr>
            <tr v-if="openExams.length === 0">
              <td colspan="4" class="empty">No examinations are open for booking right now.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="section">
      <div class="toolbar">
        <h2>Published results</h2>
        <RouterLink v-if="results.length > 0" class="button secondary" :to="{ name: 'StudentResults' }">
          Feedback and scorecards
        </RouterLink>
      </div>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Examination</th>
              <th>Date</th>
              <th class="numeric">Marks</th>
              <th>Examiner feedback</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="result in results.slice(0, 5)" :key="result.evaluation_id">
              <td><strong>{{ result.examination_name }}</strong></td>
              <td>{{ formatDate(result.examination_date) }}</td>
              <td class="numeric">{{ result.total_marks }} / {{ result.max_marks }}</td>
              <td class="muted">{{ result.remarks ?? "—" }}</td>
            </tr>
            <tr v-if="results.length === 0">
              <td colspan="4" class="empty">No results have been published for you yet.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="section panel">
      <div class="toolbar" style="margin-bottom: 0">
        <div>
          <h2>Export examination history</h2>
          <p class="muted" style="margin: 4px 0 0">
            A CSV of all your bookings, prepared in the background. You will be alerted when it is ready.
          </p>
        </div>
        <div class="actions">
          <button class="button primary" :disabled="busy" @click="startExport">
            {{ busy ? "Preparing…" : "Export as CSV" }}
          </button>
          <button v-if="exportState.csv" class="button secondary" @click="download">Download CSV</button>
        </div>
      </div>
    </section>
  </template>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import api from "@/services/api";
import { loadMyBookings } from "@/services/bookings";
import { formatDate, formatDateTime, formatTime, label } from "@/services/format";
import { useHistoryExport } from "@/services/historyExport";

const { state: exportState, busy, start: startExport, download } = useHistoryExport();

const loading = ref(true);
const summary = ref({});
const openExams = ref([]);
const bookings = ref([]);
const results = ref([]);

const upcoming = computed(() =>
  bookings.value
    .filter((row) => row.booking.status === "booked")
    .sort((a, b) => `${a.slot?.date}${a.slot?.start_time}`.localeCompare(`${b.slot?.date}${b.slot?.start_time}`)),
);
const bookedExamIds = computed(
  () => new Set(bookings.value.filter((row) => row.booking.status !== "cancelled").map((row) => row.booking.examination_id)),
);

onMounted(async () => {
  try {
    const [summaryResponse, examResponse, rows, resultResponse] = await Promise.all([
      api.get("/summary/student"),
      api.get("/examinations/all"),
      loadMyBookings(),
      api.get("/evaluations/mine"),
    ]);
    summary.value = summaryResponse.data.student_summary;
    openExams.value = examResponse.data.examinations;
    bookings.value = rows;
    results.value = resultResponse.data.results;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
});
</script>
