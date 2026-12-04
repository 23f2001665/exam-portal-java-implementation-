<!-- views/admin/Dashboard.vue -->
<template>
  <p v-if="loading" class="muted">Loading…</p>
  <template v-else>
    <div class="stats-grid">
      <div v-for="stat in totals" :key="stat.text" class="stat-card">
        <span>{{ stat.text }}</span>
        <strong>{{ stat.value }}</strong>
      </div>
    </div>

    <section class="section">
      <h2 class="section-title">Reports and statistics</h2>
      <div class="chart-grid">
        <ChartCard
          title="Most booked examinations"
          subtitle="Active and completed bookings per examination (top 8)"
          :horizontal="true"
          category-label="Examination"
          :labels="charts.popular.labels"
          :series="[{ name: 'Bookings', values: charts.popular.values }]"
        />
        <ChartCard
          title="Bookings per day"
          subtitle="New bookings over the last 14 days"
          kind="line"
          category-label="Day"
          :labels="charts.trend.labels"
          :series="[{ name: 'Bookings', values: charts.trend.values }]"
        />
        <ChartCard
          title="Examiner workload"
          subtitle="Slots created, students booked and evaluations submitted"
          category-label="Examiner"
          :labels="charts.workload.labels"
          :series="charts.workload.series"
        />
      </div>
    </section>

    <section class="section">
      <h2 class="section-title">Examinations by status</h2>
      <div class="stats-grid">
        <div v-for="stat in examinationStats" :key="stat.text" class="stat-card">
          <span>{{ stat.text }}</span>
          <strong>{{ stat.value }}</strong>
        </div>
      </div>
    </section>

    <section class="section">
      <h2 class="section-title">Users</h2>
      <div class="stats-grid">
        <div v-for="stat in userStats" :key="stat.text" class="stat-card">
          <span>{{ stat.text }}</span>
          <strong>{{ stat.value }}</strong>
        </div>
      </div>
    </section>

    <section class="section">
      <h2 class="section-title">Bookings</h2>
      <div class="stats-grid">
        <div v-for="stat in bookingStats" :key="stat.text" class="stat-card">
          <span>{{ stat.text }}</span>
          <strong>{{ stat.value }}</strong>
        </div>
      </div>
    </section>
  </template>
</template>

<script setup>
import { onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import ChartCard from "@/components/ChartCard.vue";
import api from "@/services/api";

const loading = ref(true);
const totals = ref([]);
const examinationStats = ref([]);
const userStats = ref([]);
const bookingStats = ref([]);
const charts = ref({
  popular: { labels: [], values: [] },
  trend: { labels: [], values: [] },
  workload: { labels: [], series: [] },
});

// Counts arrive as JSON numbers; Number() also accepts the string form some drivers produce.
const column = (rows, key) => rows.map((row) => Number(row[key]));

onMounted(async () => {
  try {
    const [dashboard, examinations, users, bookings, chartData] = await Promise.all([
      api.get("/summary/dashboard"),
      api.get("/summary/examinations"),
      api.get("/summary/users"),
      api.get("/summary/bookings"),
      api.get("/summary/charts"),
    ]);
    const c = chartData.data.charts;
    charts.value = {
      popular: { labels: c.popular_examinations.map((row) => row.label), values: column(c.popular_examinations, "value") },
      trend: { labels: c.booking_trend.map((row) => row.label), values: column(c.booking_trend, "value") },
      workload: {
        labels: c.examiner_workload.map((row) => row.label),
        series: [
          { name: "Slots", values: column(c.examiner_workload, "slots") },
          { name: "Bookings", values: column(c.examiner_workload, "bookings") },
          { name: "Evaluations", values: column(c.examiner_workload, "evaluations") },
        ],
      },
    };
    const d = dashboard.data.dashboard;
    const e = examinations.data.examinations_summary;
    const u = users.data.user_summary;
    const b = bookings.data.bookings_summary;

    totals.value = [
      { text: "Courses", value: d.total_courses },
      { text: "Examinations", value: d.total_examinations },
      { text: "Students", value: d.total_students },
      { text: "Examiners", value: d.total_examiners },
      { text: "Slots", value: d.total_slots },
      { text: "Bookings", value: d.total_bookings },
    ];
    examinationStats.value = [
      { text: "Draft", value: e.draft_examinations },
      { text: "Slot creation", value: e.slot_creation_examinations },
      { text: "Booking open", value: e.booking_open_examinations },
      { text: "Closed", value: e.closed_examinations },
      { text: "Completed", value: e.completed_examinations },
    ];
    userStats.value = [
      { text: "Active students", value: u.active_students },
      { text: "Inactive students", value: u.inactive_students },
      { text: "Active examiners", value: u.active_examiners },
      { text: "Inactive examiners", value: u.inactive_examiners },
      { text: "Admins", value: u.admins },
    ];
    bookingStats.value = [
      { text: "Booked", value: b.booked_bookings },
      { text: "Completed", value: b.completed_bookings },
      { text: "Cancelled", value: b.cancelled_bookings },
    ];
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
});
</script>
