// stores/auth.js
import { defineStore } from "pinia";
import api from "@/services/api";

export const useAuthStore = defineStore("auth", {
  state: () => ({
    user: null,
    initialized: false,
  }),

  getters: {
    isAuthenticated: (state) => state.user !== null,
    role: (state) => state.user?.role ?? null,
  },

  actions: {
    setUser(user) {
      this.user = user;
      this.initialized = true;
    },

    clearUser() {
      this.user = null;
      this.initialized = true;
    },

    // Restores the logged-in user from the session cookie after a page load.
    async initialize() {
      try {
        const response = await api.get("/user_info");
        this.user = response.data.user_info;
      } catch {
        this.user = null;
      } finally {
        this.initialized = true;
      }
    },
  },
});
