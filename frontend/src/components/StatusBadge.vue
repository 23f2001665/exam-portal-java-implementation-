<!-- components/StatusBadge.vue -->
<template>
  <span class="badge" :class="COLORS[status]">{{ label(status) }}</span>
</template>

<script setup>
import { label } from "@/services/format";

defineProps({
  status: { type: String, required: true },
});

const COLORS = {
  active: "green",
  inactive: "red",
  draft: "",
  slot_creation: "amber",
  booking_open: "green",
  closed: "blue",
  completed: "blue",
  available: "green",
  full: "amber",
  cancelled: "red",
  booked: "green",
  pending: "amber",
  submitted: "blue",
};
</script>
