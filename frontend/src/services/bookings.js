// services/bookings.js
import api from "@/services/api";

/**
 * Loads the logged-in student's bookings together with their examination and slot.
 * There is no single endpoint for this, so each distinct examination is fetched once.
 */
export async function loadMyBookings() {
  const bookings = (await api.get("/bookings/all")).data.bookings;
  const examIds = [...new Set(bookings.map((booking) => booking.examination_id))];

  const details = await Promise.all(
    examIds.map(async (id) => {
      const [examResponse, slotResponse] = await Promise.all([
        api.get(`/examinations/${id}`),
        api.get(`/slots/examination/${id}`),
      ]);
      return { exam: examResponse.data.examination_info, slots: slotResponse.data.slots };
    }),
  );

  const examById = new Map(details.map((detail) => [detail.exam.id, detail.exam]));
  const slotById = new Map(details.flatMap((detail) => detail.slots).map((slot) => [slot.id, slot]));

  return bookings.map((booking) => ({
    booking,
    exam: examById.get(booking.examination_id) ?? null,
    slot: slotById.get(booking.slot_id) ?? null,
  }));
}
