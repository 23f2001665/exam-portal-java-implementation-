<!-- components/ExaminationForm.vue -->
<template>
  <form class="form-stack" @submit.prevent="save">
    <label class="field">
      Name
      <input v-model="form.name" type="text" maxlength="255" required />
    </label>
    <div class="form-row">
      <label v-if="!examination" class="field">
        Course
        <select v-model="form.course_id" required>
          <option v-for="course in courses" :key="course.id" :value="course.id">
            {{ course.code }} — {{ course.name }}
          </option>
        </select>
      </label>
      <label class="field">
        Type
        <select v-model="form.type">
          <option v-for="type in TYPES" :key="type" :value="type">{{ label(type) }}</option>
        </select>
      </label>
    </div>
    <div class="form-row">
      <label class="field">
        Duration (minutes)
        <input v-model.number="form.duration" type="number" min="1" required />
      </label>
      <label class="field">
        Maximum marks
        <input v-model.number="form.max_marks" type="number" min="1" step="0.01" required />
      </label>
    </div>
    <label v-if="!examination" class="field">
      Examiner
      <select v-model="form.examiner_id">
        <option :value="null">Assign later</option>
        <option v-for="examiner in examiners" :key="examiner.id" :value="examiner.id">
          {{ fullName(examiner) }}
        </option>
      </select>
    </label>
    <div class="form-row">
      <label class="field">
        Slot creation opens
        <input v-model="form.slot_creation_start" type="datetime-local" required />
      </label>
      <label class="field">
        Slot creation closes
        <input v-model="form.slot_creation_end" type="datetime-local" required />
      </label>
    </div>
    <div class="form-row">
      <label class="field">
        Booking opens
        <input v-model="form.slot_booking_start" type="datetime-local" required />
      </label>
      <label class="field">
        Booking closes
        <input v-model="form.slot_booking_end" type="datetime-local" required />
      </label>
    </div>
    <p class="muted" style="margin: 0; font-size: 13px">
      Booking must open after slot creation closes.
    </p>
    <label class="field">
      Instructions for students
      <textarea
        v-model="form.instructions"
        maxlength="4000"
        placeholder="Shown on the booking page and in the reminder email"
      ></textarea>
    </label>
    <div class="modal-actions">
      <button class="button secondary" type="button" @click="$emit('cancel')">Cancel</button>
      <button class="button primary" type="submit" :disabled="saving">Save</button>
    </div>
  </form>
</template>

<script setup>
import { reactive, ref } from "vue";
import { toast } from "vue-sonner";

import api from "@/services/api";
import { fullName, label, toInputDateTime } from "@/services/format";

const props = defineProps({
  // The examination being edited, or null to create a new one.
  examination: { type: Object, default: null },
  courses: { type: Array, default: () => [] },
  examiners: { type: Array, default: () => [] },
});

const emit = defineEmits(["saved", "cancel"]);

const TYPES = ["assessment", "viva", "practical", "project_demo"];

const exam = props.examination;
const form = reactive({
  course_id: exam?.course_id ?? props.courses[0]?.id ?? null,
  name: exam?.name ?? "",
  type: exam?.type ?? "assessment",
  duration: exam?.duration ?? 30,
  max_marks: exam?.max_marks ?? 100,
  examiner_id: exam?.examiner_id ?? null,
  slot_creation_start: toInputDateTime(exam?.slot_creation_start),
  slot_creation_end: toInputDateTime(exam?.slot_creation_end),
  slot_booking_start: toInputDateTime(exam?.slot_booking_start),
  slot_booking_end: toInputDateTime(exam?.slot_booking_end),
  instructions: exam?.instructions ?? "",
});
const saving = ref(false);

async function save() {
  saving.value = true;
  try {
    if (exam) {
      await api.patch(`/examinations/${exam.id}`, { ...form });
      toast.success("Examination updated");
    } else {
      await api.post("/examinations/create", { ...form });
      toast.success("Examination created");
    }
    emit("saved");
  } catch (err) {
    toast.error(err.message);
  } finally {
    saving.value = false;
  }
}
</script>
