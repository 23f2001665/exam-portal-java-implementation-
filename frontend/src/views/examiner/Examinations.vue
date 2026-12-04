<!-- views/examiner/Examinations.vue -->
<template>
  <p v-if="loading" class="muted">Loading…</p>
  <p v-else-if="examinations.length === 0" class="panel empty">No examinations are assigned to you yet.</p>

  <div v-else class="card-grid">
    <div v-for="exam in examinations" :key="exam.id" class="panel">
      <div><StatusBadge :status="exam.status" /></div>
      <h3>{{ exam.name }}</h3>
      <p class="muted" style="margin: 0">
        {{ courseById.get(exam.course_id)?.name ?? "—" }} · {{ label(exam.type) }} · {{ exam.duration }} min
      </p>
      <p v-if="exam.status === 'slot_creation'" class="muted" style="margin: 0">
        Create slots until {{ formatDateTime(exam.slot_creation_end) }}
      </p>
      <div class="actions">
        <RouterLink class="button secondary" :to="{ name: 'ExaminerExaminationDetail', params: { id: exam.id } }">
          {{ exam.status === "slot_creation" ? "Manage slots" : "View" }}
        </RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { formatDateTime, indexById, label } from "@/services/format";

const loading = ref(true);
const examinations = ref([]);
const courses = ref([]);

const courseById = computed(() => indexById(courses.value));

onMounted(async () => {
  try {
    const [examResponse, courseResponse] = await Promise.all([
      api.get("/examinations/all"),
      api.get("/courses/all"),
    ]);
    examinations.value = examResponse.data.examinations;
    courses.value = courseResponse.data.courses;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
});
</script>
