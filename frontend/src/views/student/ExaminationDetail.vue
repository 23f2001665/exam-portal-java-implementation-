<!-- views/student/ExaminationDetail.vue -->
<template>
  <p><RouterLink :to="{ name: 'StudentExaminations' }">&larr; Examinations</RouterLink></p>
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
          <dt>Booking window</dt>
          <dd>{{ formatDateTime(exam.slot_booking_start) }} to {{ formatDateTime(exam.slot_booking_end) }}</dd>
        </div>
        <div>
          <dt>Cancel by</dt>
          <dd>{{ formatDateTime(exam.slot_booking_end) }}</dd>
        </div>
        <div v-if="exam.instructions">
          <dt>Instructions</dt>
          <dd class="instructions">{{ exam.instructions }}</dd>
        </div>
      </dl>
    </div>

    <p v-if="activeBooking" class="alert info section">
      You have booked the slot on {{ slotLabel(bookedSlot) }}.
      <RouterLink :to="{ name: 'StudentBookings' }">Manage it under My bookings.</RouterLink>
    </p>
    <p v-else-if="exam.status !== 'booking_open'" class="alert info section">
      This examination is not open for booking.
    </p>
    <p v-else-if="bookingWindow === 'before'" class="alert info section">
      Booking opens on {{ formatDateTime(exam.slot_booking_start) }}.
    </p>
    <p v-else-if="bookingWindow === 'after'" class="alert info section">
      The booking period ended on {{ formatDateTime(exam.slot_booking_end) }}.
    </p>

    <section class="section">
      <h2 class="section-title">Slots</h2>
      <div class="table-card">
        <table>
          <thead>
            <tr>
              <th>Date</th>
              <th>Time</th>
              <th>Seats left</th>
              <th>Status</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="slot in slots" :key="slot.id">
              <td>{{ formatDate(slot.date) }}</td>
              <td>{{ formatTime(slot.start_time) }} – {{ formatTime(slot.end_time) }}</td>
              <td>{{ slot.available_seats }} of {{ slot.max_capacity }}</td>
              <td>
                <span v-if="slot.id === activeBooking?.slot_id" class="badge blue">Your slot</span>
                <StatusBadge v-else :status="slot.status" />
              </td>
              <td>
                <button
                  v-if="canBook && slot.status === 'available'"
                  class="button primary small"
                  :disabled="booking"
                  @click="book(slot)"
                >
                  Book
                </button>
              </td>
            </tr>
            <tr v-if="slots.length === 0">
              <td colspan="5" class="empty">No slots are available for this examination.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </template>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { toast } from "vue-sonner";

import StatusBadge from "@/components/StatusBadge.vue";
import api from "@/services/api";
import { formatDate, formatDateTime, formatTime, label, windowState } from "@/services/format";

const props = defineProps({
  id: { type: [String, Number], required: true },
});

const loading = ref(true);
const booking = ref(false);
const exam = ref(null);
const slots = ref([]);
const myBookings = ref([]);

const activeBooking = computed(() =>
  myBookings.value.find((item) => item.examination_id === Number(props.id) && item.status !== "cancelled"),
);
const bookedSlot = computed(() => slots.value.find((slot) => slot.id === activeBooking.value?.slot_id));
const bookingWindow = computed(() =>
  exam.value ? windowState(exam.value.slot_booking_start, exam.value.slot_booking_end) : "before",
);
const canBook = computed(
  () => exam.value?.status === "booking_open" && bookingWindow.value === "open" && !activeBooking.value,
);

function slotLabel(slot) {
  if (!slot) return "—";
  return `${formatDate(slot.date)}, ${formatTime(slot.start_time)}–${formatTime(slot.end_time)}`;
}

async function load() {
  try {
    const [examResponse, slotResponse, bookingResponse] = await Promise.all([
      api.get(`/examinations/${props.id}`),
      api.get(`/slots/examination/${props.id}`),
      api.get("/bookings/all"),
    ]);
    exam.value = examResponse.data.examination_info;
    slots.value = slotResponse.data.slots;
    myBookings.value = bookingResponse.data.bookings;
  } catch (err) {
    toast.error(err.message);
  } finally {
    loading.value = false;
  }
}

async function book(slot) {
  if (!window.confirm(`Book the slot on ${slotLabel(slot)}?`)) return;
  booking.value = true;
  try {
    await api.post("/bookings/create", { slot_id: slot.id });
    toast.success("Slot booked");
  } catch (err) {
    toast.error(err.message);
  } finally {
    booking.value = false;
    // Refresh either way: on failure the seat counts shown were probably stale.
    await load();
  }
}

onMounted(load);
</script>
