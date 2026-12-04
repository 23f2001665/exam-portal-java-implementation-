<!-- components/AppShell.vue -->
<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="logo">
        EXAM PORTAL
        <small>{{ label(authStore.role) }}</small>
      </div>

      <nav>
        <RouterLink
          v-for="link in links"
          :key="link.name"
          :to="{ name: link.name }"
          :class="{ active: isActive(link) }"
        >
          {{ link.text }}
        </RouterLink>
      </nav>

      <div class="sidebar-bottom">
        <RouterLink :to="{ name: 'Profile' }">
          <strong>{{ fullName(authStore.user) }}</strong>
          <span>{{ authStore.user?.email }}</span>
        </RouterLink>
        <InstallApp />
        <Logout />
      </div>
    </aside>

    <div class="main-content">
      <header class="topbar">
        <h1>{{ route.meta.title }}</h1>
      </header>
      <main class="page">
        <RouterView v-if="authStore.isAuthenticated" />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, watch } from "vue";
import { useRoute, useRouter } from "vue-router";

import InstallApp from "@/components/InstallApp.vue";
import Logout from "@/components/Logout.vue";
import { fullName, label } from "@/services/format";
import { useAuthStore } from "@/stores/auth";

const NAVIGATION = {
  admin: [
    { name: "AdminDashboard", text: "Dashboard" },
    { name: "AdminCourses", text: "Courses" },
    { name: "AdminExaminations", text: "Examinations", children: ["AdminExaminationDetail"] },
    { name: "AdminSlots", text: "Slots" },
    { name: "AdminBookings", text: "Bookings" },
    { name: "AdminUsers", text: "Users" },
    { name: "AdminAuditLog", text: "Audit log" },
  ],
  examiner: [
    { name: "ExaminerDashboard", text: "Dashboard" },
    { name: "ExaminerExaminations", text: "My examinations", children: ["ExaminerExaminationDetail"] },
    { name: "ExaminerEvaluations", text: "Evaluations" },
  ],
  student: [
    { name: "StudentDashboard", text: "Dashboard" },
    { name: "StudentExaminations", text: "Examinations", children: ["StudentExaminationDetail"] },
    { name: "StudentBookings", text: "My bookings" },
    { name: "StudentResults", text: "Results" },
  ],
};

const authStore = useAuthStore();
const route = useRoute();
const router = useRouter();

// The API layer clears the user when the server reports the session is gone.
watch(
  () => authStore.isAuthenticated,
  (authenticated) => {
    if (!authenticated) router.push({ name: "Login" });
  },
);

const links = computed(() => NAVIGATION[authStore.role] ?? []);

function isActive(link) {
  return route.name === link.name || (link.children ?? []).includes(route.name);
}
</script>

<style scoped>
.sidebar-bottom a {
  color: inherit;
  display: block;
  overflow-wrap: anywhere;
}
</style>
