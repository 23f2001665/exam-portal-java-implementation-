<!-- views/admin/AuditLog.vue -->
<template>
  <div class="toolbar">
    <div class="actions">
      <select v-model="action" class="inline-select" aria-label="Filter by action" @change="goTo(0)">
        <option value="">All actions</option>
        <option v-for="name in ACTIONS" :key="name" :value="name">{{ label(name.toLowerCase()) }}</option>
      </select>
      <span class="muted">{{ total }} event(s)</span>
    </div>
    <div class="actions">
      <button class="button secondary small" :disabled="page === 0" @click="goTo(page - 1)">Newer</button>
      <span class="muted">Page {{ page + 1 }} of {{ pageCount }}</span>
      <button class="button secondary small" :disabled="page + 1 >= pageCount" @click="goTo(page + 1)">Older</button>
    </div>
  </div>

  <div class="table-card">
    <table>
      <thead>
        <tr>
          <th>When</th>
          <th>Who</th>
          <th>Action</th>
          <th>Target</th>
          <th>Details</th>
          <th>IP address</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="log in logs" :key="log.id">
          <td>{{ formatDateTime(log.occurred_at) }}</td>
          <td>
            {{ log.actor_email ?? "—" }}
            <small>{{ log.actor_role ? label(log.actor_role) : "Not logged in" }}</small>
          </td>
          <td><span class="badge" :class="badgeColor(log.action)">{{ label(log.action.toLowerCase()) }}</span></td>
          <td>{{ log.entity_type ? `${label(log.entity_type)} #${log.entity_id}` : "—" }}</td>
          <td class="muted">{{ log.details ?? "—" }}</td>
          <td class="muted">{{ log.ip_address ?? "—" }}</td>
        </tr>
        <tr v-if="!loading && logs.length === 0">
          <td colspan="6" class="empty">No events recorded.</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import api from "@/services/api";
import { formatDateTime, label } from "@/services/format";

const PAGE_SIZE = 25;
const ACTIONS = [
  "LOGIN_SUCCESS",
  "LOGIN_FAILURE",
  "LOGOUT",
  "USER_REGISTERED",
  "USER_UPDATED",
  "USER_ACTIVATED",
  "USER_DEACTIVATED",
  "EXAMINER_CREATED",
  "COURSE_CREATED",
  "COURSE_UPDATED",
  "COURSE_DELETED",
  "EXAMINATION_CREATED",
  "EXAMINATION_UPDATED",
  "EXAMINATION_DELETED",
  "EXAMINATION_STATUS_CHANGED",
  "EXAMINER_ASSIGNED",
  "RESULTS_PUBLISHED",
  "RUBRIC_CREATED",
  "RUBRIC_UPDATED",
  "RUBRIC_DELETED",
  "SLOT_CREATED",
  "SLOT_UPDATED",
  "SLOT_DELETED",
  "BOOKING_CREATED",
  "BOOKING_CANCELLED",
  "BOOKING_RESCHEDULED",
  "EVALUATION_SUBMITTED",
  "RESULTS_EXPORTED",
];

const logs = ref([]);
const total = ref(0);
const page = ref(0);
const action = ref("");
const loading = ref(true);

const pageCount = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)));

function badgeColor(name) {
  if (name === "LOGIN_FAILURE" || name.endsWith("_DELETED") || name.endsWith("_DEACTIVATED")) return "red";
  if (name.endsWith("_CANCELLED")) return "amber";
  return "";
}

async function goTo(target) {
  try {
    const response = await api.get("/audit/logs", {
      params: { page: target, size: PAGE_SIZE, action: action.value || undefined },
    });
    logs.value = response.data.logs;
    total.value = response.data.total;
    page.value = response.data.page;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

onMounted(() => goTo(0));
</script>
