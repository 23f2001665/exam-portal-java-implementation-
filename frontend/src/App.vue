<!-- App.vue -->
<script setup>
import { Toaster } from "vue-sonner";
import "vue-sonner/style.css";
</script>

<template>
  <Toaster :duration="3500" position="top-center" rich-colors />
  <RouterView />
</template>
