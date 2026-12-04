// router/index.js
import { createRouter, createWebHistory } from "vue-router";
import { useAuthStore } from "@/stores/auth";
import { getUserDashboard } from "@/services/getUserDashboard";

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),

  routes: [
    {
      path: "/login",
      name: "Login",
      component: () => import("@/views/auth/Login.vue"),
      meta: { requiresGuest: true },
    },
    {
      path: "/register",
      name: "Register",
      component: () => import("@/views/auth/Register.vue"),
      meta: { requiresGuest: true },
    },
    {
      path: "/",
      component: () => import("@/components/AppShell.vue"),
      meta: { requiresAuth: true },
      children: [
        { path: "", name: "Home", component: { render: () => null } },
        {
          path: "profile",
          name: "Profile",
          component: () => import("@/views/Profile.vue"),
          meta: { title: "My profile" },
        },
        {
          path: "admin",
          meta: { role: "admin" },
          children: [
            {
              path: "",
              name: "AdminDashboard",
              component: () => import("@/views/admin/Dashboard.vue"),
              meta: { title: "Dashboard" },
            },
            {
              path: "courses",
              name: "AdminCourses",
              component: () => import("@/views/admin/Courses.vue"),
              meta: { title: "Courses" },
            },
            {
              path: "examinations",
              name: "AdminExaminations",
              component: () => import("@/views/admin/Examinations.vue"),
              meta: { title: "Examinations" },
            },
            {
              path: "examinations/:id",
              name: "AdminExaminationDetail",
              component: () => import("@/views/admin/ExaminationDetail.vue"),
              props: true,
              meta: { title: "Examination" },
            },
            {
              path: "slots",
              name: "AdminSlots",
              component: () => import("@/views/admin/Slots.vue"),
              meta: { title: "Examiner slots" },
            },
            {
              path: "bookings",
              name: "AdminBookings",
              component: () => import("@/views/admin/Bookings.vue"),
              meta: { title: "Bookings" },
            },
            {
              path: "users",
              name: "AdminUsers",
              component: () => import("@/views/admin/Users.vue"),
              meta: { title: "Users" },
            },
            {
              path: "audit",
              name: "AdminAuditLog",
              component: () => import("@/views/admin/AuditLog.vue"),
              meta: { title: "Audit log" },
            },
          ],
        },
        {
          path: "examiner",
          meta: { role: "examiner" },
          children: [
            {
              path: "",
              name: "ExaminerDashboard",
              component: () => import("@/views/examiner/Dashboard.vue"),
              meta: { title: "Dashboard" },
            },
            {
              path: "examinations",
              name: "ExaminerExaminations",
              component: () => import("@/views/examiner/Examinations.vue"),
              meta: { title: "My examinations" },
            },
            {
              path: "examinations/:id",
              name: "ExaminerExaminationDetail",
              component: () => import("@/views/examiner/ExaminationDetail.vue"),
              props: true,
              meta: { title: "Examination" },
            },
            {
              path: "evaluations",
              name: "ExaminerEvaluations",
              component: () => import("@/views/examiner/Evaluations.vue"),
              meta: { title: "Evaluations" },
            },
          ],
        },
        {
          path: "student",
          meta: { role: "student" },
          children: [
            {
              path: "",
              name: "StudentDashboard",
              component: () => import("@/views/student/Dashboard.vue"),
              meta: { title: "Dashboard" },
            },
            {
              path: "examinations",
              name: "StudentExaminations",
              component: () => import("@/views/student/Examinations.vue"),
              meta: { title: "Examinations" },
            },
            {
              path: "examinations/:id",
              name: "StudentExaminationDetail",
              component: () => import("@/views/student/ExaminationDetail.vue"),
              props: true,
              meta: { title: "Book a slot" },
            },
            {
              path: "bookings",
              name: "StudentBookings",
              component: () => import("@/views/student/Bookings.vue"),
              meta: { title: "My bookings" },
            },
            {
              path: "results",
              name: "StudentResults",
              component: () => import("@/views/student/Results.vue"),
              meta: { title: "Results" },
            },
          ],
        },
      ],
    },
    {
      path: "/:pathMatch(.*)*",
      name: "NotFound",
      component: () => import("@/views/errors/404.vue"),
    },
  ],
});

router.beforeEach(async (to) => {
  const authStore = useAuthStore();

  // Always initialize once after a fresh page load
  if (!authStore.initialized) {
    await authStore.initialize();
  }

  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    return { name: "Login" };
  }

  if (to.meta.requiresGuest && authStore.isAuthenticated) {
    return getUserDashboard(authStore.role);
  }

  // "/" and any section that belongs to another role lead to the user's own dashboard.
  if (to.name === "Home" || (to.meta.role && to.meta.role !== authStore.role)) {
    return getUserDashboard(authStore.role);
  }

  return true;
});

export default router;
