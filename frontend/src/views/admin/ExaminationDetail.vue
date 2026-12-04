<!-- views/admin/ExaminationDetail.vue -->
<template>
  <p><RouterLink :to="{ name: 'AdminExaminations' }">&larr; All examinations</RouterLink></p>
  <p v-if="loading" class="muted">Loading…</p>

  <template v-else-if="exam">
    <div class="panel">
      <div class="toolbar">
        <h2>{{ exam.name }}</h2>
        <button class="button secondary" @click="showEdit = true">Edit details</button>
      </div>
      <dl class="details">
        <div>
          <dt>Course</dt>
          <dd>{{ course ? `${course.code} — ${course.name}` : "—" }}</dd>
        </div>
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

    <section class="section panel">
      <h2 class="section-title">Lifecycle</h2>
      <ol class="steps">
        <li
          v-for="(status, index) in STATUSES"
          :key="status"
          :class="{ done: index < statusIndex, current: index === statusIndex }"
        >
          {{ label(status) }}
        </li>
      </ol>
      <div class="actions" style="margin-top: 16px">
        <button v-if="nextStatus" class="button primary" @click="advance">
          Move to "{{ label(nextStatus) }}"
        </button>
        <button
          v-if="exam.status === 'completed' && !exam.results_published"
          class="button primary"
          @click="publishResults"
        >
          Publish results
        </button>
        <span v-if="exam.results_published" class="badge green">Results published</span>
        <span v-if="nextStatus" class="muted">The status only moves forward and cannot be undone.</span>
      </div>
    </section>

    <section class="section panel">
      <h2 class="section-title">Examiner</h2>
      <div class="actions">
        <select v-model="selectedExaminerId" class="inline-select" aria-label="Examiner">
          <option :value="null" disabled>Select an examiner</option>
          <option v-for="examiner in examiners" :key="examiner.id" :value="examiner.id">
            {{ fullName(examiner) }} ({{ examiner.email }})
          </option>
        </select>
        <button
          class="button secondary"
          :disabled="!selectedExaminerId || selectedExaminerId === exam.examiner_id"
          @click="assignExaminer"
        >
          Assign
        </button>
      </div>
    </section>

    <section class="section">
      <div class="toolbar">
        <h2>Rubrics</h2>
        <button class="button secondary" @click="openRubric(null)">Add rubric</button>
      </div>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Criterion</th>
              <th>Max marks</th>
              <th>Weightage</th>
              <th>Description</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="rubric in rubrics" :key="rubric.id">
              <td><strong>{{ rubric.criterion_name }}</strong></td>
              <td>{{ rubric.max_marks }}</td>
              <td>{{ rubric.weightage }}</td>
              <td class="muted">{{ rubric.description ?? "—" }}</td>
              <td>
                <div class="actions">
                  <button class="button secondary small" @click="openRubric(rubric)">Edit</button>
                  <button class="button danger small" @click="removeRubric(rubric)">Delete</button>
                </div>
              </td>
            </tr>
            <tr v-if="rubrics.length === 0">
              <td colspan="5" class="empty">No rubrics defined.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="section">
      <h2 class="section-title">Slots</h2>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Date</th>
              <th>Time</th>
              <th>Seats</th>
              <th>Status</th>
              <th>Meeting link</th>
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
            </tr>
            <tr v-if="slots.length === 0">
              <td colspan="5" class="empty">The examiner has not created any slots.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section class="section">
      <h2 class="section-title">Bookings</h2>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Student</th>
              <th>Slot</th>
              <th>Booked on</th>
              <th>Status</th>
              <th>Marks</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="booking in bookings" :key="booking.id">
              <td>
                {{ fullName(userById.get(booking.student_id)) }}
                <small>{{ userById.get(booking.student_id)?.email }}</small>
              </td>
              <td>{{ slotLabel(slotById.get(booking.slot_id)) }}</td>
              <td>{{ formatDateTime(booking.booking_date) }}</td>
              <td><StatusBadge :status="booking.status" /></td>
              <td>{{ evaluationByBooking.get(booking.id)?.total_marks ?? "—" }}</td>
              <td>
                <div v-if="booking.status === 'booked'" class="actions">
                  <button class="button secondary small" @click="openReschedule(booking)">Reschedule</button>
                  <button class="button danger small" @click="cancelBooking(booking)">Cancel</button>
                </div>
              </td>
            </tr>
            <tr v-if="bookings.length === 0">
              <td colspan="6" class="empty">No bookings yet.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </template>

  <Modal v-if="showEdit" title="Edit examination" @close="showEdit = false">
    <ExaminationForm :examination="exam" @saved="onEdited" @cancel="showEdit = false" />
  </Modal>

  <Modal v-if="showRubric" :title="rubricId ? 'Edit rubric' : 'Add rubric'" @close="showRubric = false">
    <form class="form-stack" @submit.prevent="saveRubric">
      <label class="field">
        Criterion
        <input v-model="rubricForm.criterion_name" type="text" maxlength="160" required />
      </label>
      <div class="form-row">
        <label class="field">
          Maximum marks
          <input v-model.number="rubricForm.max_marks" type="number" min="0.01" step="0.01" required />
        </label>
        <label class="field">
          Weightage
          <input v-model.number="rubricForm.weightage" type="number" min="0" step="0.01" />
        </label>
      </div>
      <label class="field">
        Description
        <textarea v-model="rubricForm.description"></textarea>
      </label>
      <div class="modal-actions">
        <button class="button secondary" type="button" @click="showRubric = false">Cancel</button>
        <button class="button primary" type="submit">Save</button>
      </div>
    </form>
  </Modal>

  <Modal v-if="rescheduling" title="Reschedule booking" @close="rescheduling = null">
    <form class="form-stack" @submit.prevent="reschedule">
      <p class="muted" style="margin: 0">
        Move {{ fullName(userById.get(rescheduling.student_id)) }} to another available slot of this examination.
      </p>
      <label class="field">
        New slot
        <select v-model="newSlotId" required>
          <option v-for="slot in rescheduleOptions" :key="slot.id" :value="slot.id">
            {{ slotLabel(slot) }} ({{ slot.available_seats }} seat(s) left)
          </option>
        </select>
      </label>
      <p v-if="rescheduleOptions.length === 0" class="alert info">No other slot has a free seat.</p>
      <div class="modal-actions">
        <button class="button secondary" type="button" @click="rescheduling = null">Cancel</button>
        <button class="button primary" type="submit" :disabled="!newSlotId">Reschedule</button>
      </div>
    </form>
  </Modal>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { toast } from "vue-sonner";

import ExaminationForm from "@/components/ExaminationForm.vue";
import Modal from "@/components/Modal.vue";
import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { formatDate, formatDateTime, formatTime, fullName, indexById, label } from "@/services/format";

const props = defineProps({
  id: { type: [String, Number], required: true },
});

const STATUSES = ["draft", "slot_creation", "booking_open", "closed", "completed"];

const loading = ref(true);
const exam = ref(null);
const course = ref(null);
const users = ref([]);
const rubrics = ref([]);
const slots = ref([]);
const bookings = ref([]);
const evaluations = ref([]);
const selectedExaminerId = ref(null);

const showEdit = ref(false);
const showRubric = ref(false);
const rubricId = ref(null);
const rubricForm = reactive({ criterion_name: "", max_marks: 10, weightage: 0, description: "" });
const rescheduling = ref(null);
const newSlotId = ref(null);

const userById = computed(() => indexById(users.value));
const slotById = computed(() => indexById(slots.value));
const examiners = computed(() => users.value.filter((user) => user.role === "examiner"));
const evaluationByBooking = computed(
  () => new Map(evaluations.value.map((evaluation) => [evaluation.booking_id, evaluation])),
);
const statusIndex = computed(() => STATUSES.indexOf(exam.value.status));
const nextStatus = computed(() => STATUSES[statusIndex.value + 1] ?? null);
const rescheduleOptions = computed(() =>
  slots.value.filter((slot) => slot.status === "available" && slot.id !== rescheduling.value?.slot_id),
);

function slotLabel(slot) {
  if (!slot) return "—";
  return `${formatDate(slot.date)}, ${formatTime(slot.start_time)}–${formatTime(slot.end_time)}`;
}

async function load() {
  try {
    const base = `/examination/${props.id}`;
    const [examResponse, userResponse, rubricResponse, slotResponse, bookingResponse, evaluationResponse] =
      await Promise.all([
        api.get(`/examinations/${props.id}`),
        api.get("/users/all"),
        api.get(`/rubrics${base}`),
        api.get(`/slots${base}`),
        api.get(`/bookings${base}`),
        api.get(`/evaluations${base}`),
      ]);
    exam.value = examResponse.data.examination_info;
    users.value = userResponse.data.users;
    rubrics.value = rubricResponse.data.rubrics;
    slots.value = slotResponse.data.slots;
    bookings.value = bookingResponse.data.bookings;
    evaluations.value = evaluationResponse.data.evaluations;
    selectedExaminerId.value = exam.value.examiner_id;
    course.value = (await api.get(`/courses/${exam.value.course_id}`)).data.course_info;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

// Runs an action, reports the outcome and refreshes the page data.
async function perform(action, successMessage) {
  try {
    await action();
    toast.success(successMessage);
    await load();
    return true;
  } catch (err) {
    toast.error(err.message);
    return false;
  }
}

function advance() {
  const target = nextStatus.value;
  if (!window.confirm(`Move this examination to "${label(target)}"? This cannot be undone.`)) return;
  perform(() => api.patch(`/examinations/${props.id}/status`, { status: target }), "Status updated");
}

function publishResults() {
  if (!window.confirm("Publish the results? Students will be able to see their marks.")) return;
  perform(() => api.post(`/examinations/${props.id}/publish_results`, {}), "Results published");
}

function assignExaminer() {
  perform(
    () => api.patch(`/examinations/${props.id}/assign_examiner`, { examiner_id: selectedExaminerId.value }),
    "Examiner assigned",
  );
}

async function onEdited() {
  showEdit.value = false;
  await load();
}

function openRubric(rubric) {
  rubricId.value = rubric?.id ?? null;
  Object.assign(rubricForm, {
    criterion_name: rubric?.criterion_name ?? "",
    max_marks: rubric?.max_marks ?? 10,
    weightage: rubric?.weightage ?? 0,
    description: rubric?.description ?? "",
  });
  showRubric.value = true;
}

async function saveRubric() {
  const saved = await perform(
    () =>
      rubricId.value
        ? api.patch(`/rubrics/${rubricId.value}`, { ...rubricForm })
        : api.post("/rubrics/create", { ...rubricForm, examination_id: Number(props.id) }),
    "Rubric saved",
  );
  if (saved) showRubric.value = false;
}

function removeRubric(rubric) {
  if (!window.confirm(`Delete rubric "${rubric.criterion_name}"?`)) return;
  perform(() => api.delete(`/rubrics/${rubric.id}`), "Rubric deleted");
}

function cancelBooking(booking) {
  const student = fullName(userById.value.get(booking.student_id));
  if (!window.confirm(`Cancel the booking of ${student}?`)) return;
  perform(() => api.patch(`/bookings/${booking.id}`, { status: "cancelled" }), "Booking cancelled");
}

function openReschedule(booking) {
  rescheduling.value = booking;
  newSlotId.value = rescheduleOptions.value[0]?.id ?? null;
}

async function reschedule() {
  const moved = await perform(
    () => api.post(`/bookings/${rescheduling.value.id}/reschedule`, { slot_id: newSlotId.value }),
    "Booking rescheduled",
  );
  if (moved) rescheduling.value = null;
}

onMounted(load);
</script>
