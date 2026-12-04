<!-- views/student/Results.vue -->
<template>
  <p v-if="loading" class="muted">Loading…</p>
  <template v-else>
    <p v-if="results.length === 0" class="panel empty">
      No results have been published for you yet. Results appear here once the admin publishes them.
    </p>

    <div v-else class="card-grid">
      <article v-for="result in results" :key="result.evaluation_id" class="panel result-card">
        <div>
          <h3>{{ result.examination_name }}</h3>
          <p class="muted" style="margin: 4px 0 0">
            {{ result.course_code }} · {{ label(result.examination_type) }} · {{ formatDate(result.examination_date) }}
            · {{ result.examiner_name }}
          </p>
        </div>

        <div class="result-score">
          <strong>{{ result.total_marks }}</strong>
          <span class="muted">/ {{ result.max_marks }} ({{ percent(result.total_marks, result.max_marks) }})</span>
        </div>

        <div v-if="result.scores.length > 0" class="table-card">
          <table>
            <thead>
              <tr>
                <th>Criterion</th>
                <th class="numeric">Marks</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="score in result.scores" :key="score.criterion_name">
                <td>{{ score.criterion_name }}</td>
                <td class="numeric">{{ score.marks }} / {{ score.max_marks }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div>
          <h4 style="margin: 0 0 6px">Examiner feedback</h4>
          <p v-if="result.remarks" class="feedback">{{ result.remarks }}</p>
          <p v-else class="muted" style="margin: 0">No remarks were given.</p>
        </div>

        <div class="actions">
          <button class="button secondary small" @click="downloadScorecard(authStore.user, result)">
            Download scorecard
          </button>
        </div>
      </article>
    </div>

    <section class="section">
      <div class="toolbar">
        <div>
          <h2>Examination history</h2>
          <p class="muted" style="margin: 4px 0 0">
            Every booking with its date, examiner and status, prepared as CSV in the background. Marks appear once
            results are published.
          </p>
        </div>
        <div class="actions">
          <button class="button primary" :disabled="busy" @click="start">
            {{ busy ? "Preparing…" : exportState.status === "success" ? "Export again" : "Export as CSV" }}
          </button>
          <button v-if="exportState.csv" class="button secondary" @click="download">Download CSV</button>
        </div>
      </div>

      <p v-if="exportState.status === 'failure'" class="alert error">{{ exportState.error }}</p>

      <div v-if="exportState.status === 'success'" class="table-card">
        <table>
          <thead>
            <tr>
              <th>Examination</th>
              <th>Course</th>
              <th>Date</th>
              <th>Examiner</th>
              <th class="numeric">Marks</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in exportState.rows" :key="row.booking_id">
              <td><strong>{{ row.examination_name }}</strong></td>
              <td>{{ row.course_code }} — {{ row.course_name }}</td>
              <td>{{ formatDate(row.examination_date) }}, {{ formatTime(row.slot_start_time) }}</td>
              <td>{{ row.examiner_name }}</td>
              <td class="numeric">{{ row.total_marks || "—" }}</td>
              <td><StatusBadge :status="row.booking_status" /></td>
            </tr>
            <tr v-if="exportState.rows.length === 0">
              <td colspan="6" class="empty">You have no examination history yet.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </template>
</template>

<script setup>
import { onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { formatDate, formatTime, label } from "@/services/format";
import { useHistoryExport } from "@/services/historyExport";
import { downloadScorecard, percent } from "@/services/scorecard";
import { useAuthStore } from "@/stores/auth";

const authStore = useAuthStore();
const { state: exportState, busy, start, download } = useHistoryExport();

const loading = ref(true);
const results = ref([]);

onMounted(async () => {
  try {
    results.value = (await api.get("/evaluations/mine")).data.results;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
});
</script>
