<!-- views/examiner/ExaminationDetail.vue -->
<template>
  <p><RouterLink :to="{ name: 'ExaminerExaminations' }">&larr; My examinations</RouterLink></p>
  <p v-if="loading" class="muted">Loading…</p>

  <template v-else-if="exam">
    <div class="panel">
      <div class="toolbar">
        <h2>{{ exam.name }}</h2>
        <StatusBadge :status="exam.status" />
      </div>
      <dl class="details">
        <div>
          <dt>Type</dt>
          <dd>{{ label(exam.type) }}</dd>
        </div>
        <div>
          <dt>Duration</dt>
          <dd>{{ exam.duration }} minutes</dd>
        </div>
        <div>
          <dt>Maximum marks</dt>
          <dd>{{ exam.max_marks }}</dd>
        </div>
        <div>
          <dt>Slot creation window</dt>
          <dd>{{ formatDateTime(exam.slot_creation_start) }} to {{ formatDateTime(exam.slot_creation_end) }}</dd>
        </div>
        <div>
          <dt>Booking window</dt>
          <dd>{{ formatDateTime(exam.slot_booking_start) }} to {{ formatDateTime(exam.slot_booking_end) }}</dd>
        </div>
        <div v-if="exam.instructions">
          <dt>Instructions</dt>
          <dd class="instructions">{{ exam.instructions }}</dd>
        </div>
      </dl>
    </div>

    <section v-if="exam.status === 'closed'" class="section panel">
      <h2 class="section-title">Finish the examination</h2>
      <p class="muted" style="margin-top: 0">
        Booking is closed. Once every student is evaluated, mark the examination as completed so the admin can
        publish the results.
      </p>
      <p v-if="pendingCount > 0" class="alert info">
        {{ pendingCount }} student(s) still need an evaluation.
        <RouterLink :to="{ name: 'ExaminerEvaluations' }">Evaluate them</RouterLink>
      </p>
      <button class="button primary" :disabled="completing" @click="markCompleted">Mark examination completed</button>
    </section>

    <section class="section">
      <div class="toolbar">
        <h2>Slots</h2>
        <button v-if="canCreate" class="button primary" @click="openSlot(null)">Add slot</button>
      </div>
      <p v-if="exam.status === 'draft'" class="alert info">
        Slots can be added once the admin opens slot creation for this examination.
      </p>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Date</th>
              <th>Time</th>
              <th>Seats</th>
              <th>Status</th>
              <th>Meeting link</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="slot in slots" :key="slot.id">
              <td>{{ formatDate(slot.date) }}</td>
              <td>{{ formatTime(slot.start_time) }} – {{ formatTime(slot.end_time) }}</td>
              <td>{{ slot.max_capacity - slot.available_seats }} of {{ slot.max_capacity }} booked</td>
              <td><StatusBadge :status="slot.status" /></td>
              <td>
                <a v-if="slot.meeting_link" :href="slot.meeting_link" target="_blank" rel="noopener noreferrer">Open</a>
                <span v-else class="muted">—</span>
              </td>
              <td>
                <div v-if="canEdit" class="actions">
                  <button class="button secondary small" @click="openSlot(slot)">Edit</button>
                  <button class="button danger small" @click="removeSlot(slot)">Delete</button>
                </div>
              </td>
            </tr>
            <tr v-if="slots.length === 0">
              <td colspan="6" class="empty">No slots created yet.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="section">
      <h2 class="section-title">Rubrics</h2>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Criterion</th>
              <th>Max marks</th>
              <th>Weightage</th>
              <th>Description</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="rubric in rubrics" :key="rubric.id">
              <td><strong>{{ rubric.criterion_name }}</strong></td>
              <td>{{ rubric.max_marks }}</td>
              <td>{{ rubric.weightage }}</td>
              <td class="muted">{{ rubric.description ?? "—" }}</td>
            </tr>
            <tr v-if="rubrics.length === 0">
              <td colspan="4" class="empty">The admin has not defined rubrics for this examination.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="section">
      <h2 class="section-title">Students</h2>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Student</th>
              <th>Slot</th>
              <th>Booking</th>
              <th>Marks</th>
              <th>Remarks</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="booking in activeBookings" :key="booking.id">
              <td>
                {{ studentName(booking.student_id) }}
                <small>{{ studentById.get(booking.student_id)?.email }}</small>
              </td>
              <td>{{ slotLabel(slotById.get(booking.slot_id)) }}</td>
              <td><StatusBadge :status="booking.status" /></td>
              <td>{{ evaluationByBooking.get(booking.id)?.total_marks ?? "—" }}</td>
              <td class="muted">{{ evaluationByBooking.get(booking.id)?.remarks ?? "—" }}</td>
            </tr>
            <tr v-if="activeBookings.length === 0">
              <td colspan="5" class="empty">No students have booked yet.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </template>

  <Modal v-if="showSlot" :title="slotId ? 'Edit slot' : 'Add slot'" @close="showSlot = false">
    <form class="form-stack" @submit.prevent="saveSlot">
      <label class="field">
        Date
        <input v-model="slotForm.date" type="date" required />
      </label>
      <div class="form-row">
        <label class="field">
          Start time
          <input v-model="slotForm.start_time" type="time" required />
        </label>
        <label class="field">
          End time
          <input v-model="slotForm.end_time" type="time" required />
        </label>
      </div>
      <label class="field">
        Capacity (students)
        <input v-model.number="slotForm.max_capacity" type="number" min="1" required />
      </label>
      <label class="field">
        Meeting link
        <input v-model="slotForm.meeting_link" type="url" placeholder="https://" />
      </label>
      <div class="modal-actions">
        <button class="button secondary" type="button" @click="showSlot = false">Cancel</button>
        <button class="button primary" type="submit" :disabled="saving">Save</button>
      </div>
    </form>
  </Modal>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { toast } from "vue-sonner";

import Modal from "@/components/Modal.vue";
import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { formatDate, formatDateTime, formatTime, fullName, indexById, label } from "@/services/format";

const props = defineProps({
  id: { type: [String, Number], required: true },
});

const loading = ref(true);
const exam = ref(null);
const slots = ref([]);
const rubrics = ref([]);
const bookings = ref([]);
const evaluations = ref([]);
const students = ref([]);

const showSlot = ref(false);
const completing = ref(false);
const saving = ref(false);
const slotId = ref(null);
const slotForm = reactive({ date: "", start_time: "", end_time: "", max_capacity: 1, meeting_link: "" });

const canCreate = computed(() => exam.value?.status === "slot_creation");
const canEdit = computed(() => ["draft", "slot_creation"].includes(exam.value?.status));
const slotById = computed(() => indexById(slots.value));
const studentById = computed(() => indexById(students.value));
const activeBookings = computed(() => bookings.value.filter((booking) => booking.status !== "cancelled"));
const pendingCount = computed(() => bookings.value.filter((booking) => booking.status === "booked").length);
const evaluationByBooking = computed(
  () => new Map(evaluations.value.map((evaluation) => [evaluation.booking_id, evaluation])),
);

function slotLabel(slot) {
  if (!slot) return "—";
  return `${formatDate(slot.date)}, ${formatTime(slot.start_time)}–${formatTime(slot.end_time)}`;
}

function studentName(studentId) {
  const student = studentById.value.get(studentId);
  return student ? fullName(student) : `Student #${studentId}`;
}

async function load() {
  try {
    const base = `/examination/${props.id}`;
    const [examResponse, slotResponse, rubricResponse, bookingResponse, evaluationResponse, studentResponse] =
      await Promise.all([
        api.get(`/examinations/${props.id}`),
        api.get(`/slots${base}`),
        api.get(`/rubrics${base}`),
        api.get(`/bookings${base}`),
        api.get(`/evaluations${base}`),
        api.get(`/slots${base}/booked_students`),
      ]);
    exam.value = examResponse.data.examination_info;
    slots.value = slotResponse.data.slots;
    rubrics.value = rubricResponse.data.rubrics;
    bookings.value = bookingResponse.data.bookings;
    evaluations.value = evaluationResponse.data.evaluations;
    students.value = studentResponse.data.students;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

function openSlot(slot) {
  slotId.value = slot?.id ?? null;
  Object.assign(slotForm, {
    date: slot?.date ?? "",
    start_time: formatTimeInput(slot?.start_time),
    end_time: formatTimeInput(slot?.end_time),
    max_capacity: slot?.max_capacity ?? 1,
    meeting_link: slot?.meeting_link ?? "",
  });
  showSlot.value = true;
}

function formatTimeInput(value) {
  return value ? value.slice(0, 5) : "";
}

async function saveSlot() {
  if (slotForm.end_time <= slotForm.start_time) {
    toast.error("End time must be after start time");
    return;
  }
  saving.value = true;
  try {
    if (slotId.value) {
      await api.patch(`/slots/${slotId.value}`, { ...slotForm });
      toast.success("Slot updated");
    } else {
      await api.post("/slots/create", { ...slotForm, examination_id: Number(props.id) });
      toast.success("Slot created");
    }
    showSlot.value = false;
    await load();
  } catch (err) {
    toast.error(err.message);
  } finally {
    saving.value = false;
  }
}

async function markCompleted() {
  const warning =
    pendingCount.value > 0
      ? `${pendingCount.value} student(s) are not evaluated yet. Mark the examination completed anyway?`
      : "Mark this examination as completed? This cannot be undone.";
  if (!window.confirm(warning)) return;
  completing.value = true;
  try {
    await api.patch(`/examinations/${props.id}/status`, { status: "completed" });
    toast.success("Examination marked as completed");
    await load();
  } catch (err) {
    toast.error(err.message);
  } finally {
    completing.value = false;
  }
}

async function removeSlot(slot) {
  if (!window.confirm(`Delete the slot on ${slotLabel(slot)}?`)) return;
  try {
    await api.delete(`/slots/${slot.id}`);
    toast.success("Slot deleted");
    await load();
  } catch (err) {
    toast.error(err.message);
  }
}

onMounted(load);
</script>
