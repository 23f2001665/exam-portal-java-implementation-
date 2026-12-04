import { createApp } from "vue";
import { createPinia } from "pinia";

import App from "./App.vue";
import router from "./router";
// Imported early so a beforeinstallprompt fired before the sidebar renders is not missed.
import "./services/install";
import "./styles.css";

const app = createApp(App);

app.use(createPinia());
app.use(router);

app.mount("#app");
