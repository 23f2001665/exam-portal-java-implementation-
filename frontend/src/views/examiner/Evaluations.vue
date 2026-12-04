<!-- views/examiner/Evaluations.vue -->
<template>
  <p v-if="loading" class="muted">Loading…</p>
  <p v-else-if="rows.length === 0" class="panel empty">Nothing to evaluate. You are all caught up.</p>

  <div v-else class="table-card">
    <table>
      <thead>
        <tr>
          <th>Student</th>
          <th>Examination</th>
          <th>Slot</th>
          <th>Max marks</th>
          <th></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.evaluation.id">
          <td>
            {{ fullName(row.student) }}
            <small>{{ row.student?.email }}</small>
          </td>
          <td>{{ row.exam?.name ?? "—" }}</td>
          <td>
            <template v-if="row.slot">
              {{ formatDate(row.slot.date) }}, {{ formatTime(row.slot.start_time) }}–{{ formatTime(row.slot.end_time) }}
            </template>
            <template v-else>—</template>
          </td>
          <td>{{ row.exam?.max_marks ?? "—" }}</td>
          <td><button class="button primary small" @click="openGrade(row)">Evaluate</button></td>
        </tr>
      </tbody>
    </table>
  </div>

  <Modal v-if="grading" title="Submit evaluation" @close="grading = null">
    <form class="form-stack" @submit.prevent="submit">
      <p class="muted" style="margin: 0">
        {{ fullName(grading.student) }} — {{ grading.exam?.name }}. An evaluation cannot be changed after it is
        submitted.
      </p>
      <div v-if="grading.rubrics.length > 0" class="table-card">
        <table>
          <thead>
            <tr>
              <th>Criterion</th>
              <th class="numeric">Weightage</th>
              <th>Marks</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="rubric in grading.rubrics" :key="rubric.id">
              <td>
                <label :for="`score-${rubric.id}`">{{ rubric.criterion_name }}</label>
                <small v-if="rubric.description">{{ rubric.description }}</small>
              </td>
              <td class="numeric">{{ rubric.weightage }}</td>
              <td>
                <input
                  :id="`score-${rubric.id}`"
                  v-model.number="form.scores[rubric.id]"
                  class="inline-select"
                  style="width: 7em"
                  type="number"
                  min="0"
                  :max="rubric.max_marks"
                  step="0.01"
                  required
                />
                <span class="muted"> / {{ rubric.max_marks }}</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-if="grading.rubrics.length > 0" style="margin: 0">
        Total: <strong>{{ rubricTotal }}</strong> / {{ grading.exam?.max_marks }}
      </p>
      <label v-else class="field">
        Total marks (out of {{ grading.exam?.max_marks }})
        <input
          v-model.number="form.total_marks"
          type="number"
          min="0"
          :max="grading.exam?.max_marks"
          step="0.01"
          required
        />
      </label>
      <label class="field">
        Remarks (shown to the student with the result)
        <textarea v-model="form.remarks" maxlength="4000"></textarea>
      </label>
      <div class="modal-actions">
        <button class="button secondary" type="button" @click="grading = null">Cancel</button>
        <button class="button primary" type="submit" :disabled="saving">Submit evaluation</button>
      </div>
    </form>
  </Modal>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { toast } from "vue-sonner";

import Modal from "@/components/Modal.vue";
import api from "@/services/api";
import { formatDate, formatTime, fullName, indexById } from "@/services/format";

const loading = ref(true);
const rows = ref([]);
const grading = ref(null);
const saving = ref(false);
const form = reactive({ total_marks: null, remarks: "", scores: {} });

// Rounded to cents so 0.1 + 0.2 shows as 0.3.
const rubricTotal = computed(() => {
  const sum = (grading.value?.rubrics ?? []).reduce((total, rubric) => total + (Number(form.scores[rubric.id]) || 0), 0);
  return Math.round(sum * 100) / 100;
});

async function load() {
  try {
    const [pendingResponse, bookingResponse, examResponse, slotResponse] = await Promise.all([
      api.get("/evaluations/pending"),
      api.get("/bookings/all"),
      api.get("/examinations/all"),
      api.get("/slots/all"),
    ]);
    const bookingById = indexById(bookingResponse.data.bookings);
    const examById = indexById(examResponse.data.examinations);
    const slotById = indexById(slotResponse.data.slots);

    // Student names come per examination, so fetch them once for each examination involved.
    const pending = pendingResponse.data.evaluations;
    const examIds = [...new Set(pending.map((evaluation) => bookingById.get(evaluation.booking_id)?.examination_id))]
      .filter((id) => id != null);
    const studentLists = await Promise.all(
      examIds.map((id) => api.get(`/slots/examination/${id}/booked_students`)),
    );
    const studentById = indexById(studentLists.flatMap((response) => response.data.students));

    rows.value = pending.map((evaluation) => {
      const booking = bookingById.get(evaluation.booking_id);
      return {
        evaluation,
        booking,
        student: studentById.get(evaluation.student_id),
        exam: examById.get(booking?.examination_id),
        slot: slotById.get(booking?.slot_id),
      };
    });
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

async function openGrade(row) {
  Object.assign(form, { total_marks: null, remarks: "", scores: {} });
  try {
    // With rubrics the examiner scores each criterion; the server requires every one of them.
    const rubrics = (await api.get(`/rubrics/examination/${row.exam.id}`)).data.rubrics;
    grading.value = { ...row, rubrics };
  } catch (err) {
    toast.error(err.message);
  }
}

async function submit() {
  saving.value = true;
  try {
    const rubrics = grading.value.rubrics;
    await api.post("/evaluations/create", {
      booking_id: grading.value.evaluation.booking_id,
      total_marks: rubrics.length > 0 ? null : form.total_marks,
      scores: rubrics.map((rubric) => ({ rubric_id: rubric.id, marks: form.scores[rubric.id] })),
      remarks: form.remarks,
    });
    toast.success("Evaluation submitted");
    grading.value = null;
    await load();
  } catch (err) {
    toast.error(err.message);
  } finally {
    saving.value = false;
  }
}

onMounted(load);
</script>
