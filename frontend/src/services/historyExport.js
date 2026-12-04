// services/historyExport.js
// The student's examination history export runs as a background job on the server. The state
// lives at module level, so the job keeps being followed when the student moves to another page,
// and the "ready" alert appears wherever they are.
import { computed, reactive } from "vue";
import { toast } from "vue-sonner";

import api from "@/services/api";
import { parseCsv } from "@/services/csv";
import { sleep } from "@/services/sleep";

const POLL_INTERVAL_MS = 1000;
const MAX_POLL_ATTEMPTS = 60;
const FILE_NAME = "examination_history.csv";

const state = reactive({
  status: "idle", // idle | working | success | failure
  error: "",
  csv: "",
  rows: [],
});

export function useHistoryExport() {
  return {
    state,
    busy: computed(() => state.status === "working"),
    start: startExport,
    download,
  };
}

async function startExport() {
  if (state.status === "working") return;
  state.status = "working";
  state.error = "";

  try {
    const taskId = (await api.get("/summary/export")).data.task_id;
    toast.info("Preparing your examination history. You will be alerted when it is ready.");

    for (let attempt = 0; attempt < MAX_POLL_ATTEMPTS; attempt++) {
      // The endpoint answers with the CSV itself once the job is done, and with JSON until then.
      const response = await api.get(`/summary/export/${taskId}`, { responseType: "text" });
      const contentType = response.headers["content-type"] ?? "";

      if (contentType.includes("text/csv")) {
        state.csv = response.data;
        state.rows = parseCsv(response.data);
        state.status = "success";
        toast.success("Your examination history export is ready", {
          duration: 10000,
          action: { label: "Download CSV", onClick: download },
        });
        return;
      }

      const status = JSON.parse(response.data);
      if (status.state === "FAILURE") {
        throw { message: status.status ?? "The export failed." };
      }
      await sleep(POLL_INTERVAL_MS);
    }
    throw { message: "The export is taking too long. Please try again." };
  } catch (err) {
    state.status = "failure";
    state.error = err.message;
    toast.error(err.message);
  }
}

function download() {
  if (!state.csv) return;
  const url = URL.createObjectURL(new Blob([state.csv], { type: "text/csv" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = FILE_NAME;
  link.click();
  URL.revokeObjectURL(url);
}
