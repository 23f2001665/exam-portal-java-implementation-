<!-- components/ChartCard.vue -->
<!-- A titled Chart.js bar or line chart with an HTML legend, hover tooltips and a table view. -->
<template>
  <section class="panel chart-card">
    <div class="chart-head">
      <h3>{{ title }}</h3>
      <button
        v-if="!empty"
        class="link-button"
        type="button"
        :aria-pressed="showTable"
        @click="showTable = !showTable"
      >
        {{ showTable ? "Show chart" : "Show table" }}
      </button>
    </div>
    <p v-if="subtitle" class="muted chart-subtitle">{{ subtitle }}</p>

    <p v-if="empty" class="empty">No data yet.</p>
    <template v-else>
      <ul v-if="series.length > 1 && !showTable" class="chart-legend">
        <li v-for="(item, index) in series" :key="item.name">
          <span class="swatch" :style="{ background: SERIES_COLORS[index] }"></span>
          {{ item.name }}
        </li>
      </ul>
      <div v-show="!showTable" class="chart-canvas" :style="{ height: `${height}px` }">
        <canvas ref="canvas" role="img" :aria-label="ariaLabel"></canvas>
      </div>
      <div v-if="showTable" class="table-card">
        <table>
          <thead>
            <tr>
              <th>{{ categoryLabel }}</th>
              <th v-for="item in series" :key="item.name" class="numeric">{{ item.name }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(rowLabel, row) in labels" :key="rowLabel + row">
              <td>{{ rowLabel }}</td>
              <td v-for="item in series" :key="item.name" class="numeric">{{ item.values[row] }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
  </section>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from "vue";
import {
  BarController,
  BarElement,
  CategoryScale,
  Chart,
  LinearScale,
  LineController,
  LineElement,
  PointElement,
  Tooltip,
} from "chart.js";

Chart.register(BarController, BarElement, LineController, LineElement, PointElement, CategoryScale, LinearScale, Tooltip);

// Categorical slots 1-3 of the validated reference palette, always assigned in this order.
const SERIES_COLORS = ["#257de0", "#f47230", "#00b894"];
const INK_SECONDARY = "#666666";
const GRID = "#e7e7e7";
const BASELINE = "#c2c2c2";
const MAX_LABEL = 18;

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: "" },
  kind: { type: String, default: "bar" }, // bar | line
  horizontal: { type: Boolean, default: false },
  labels: { type: Array, required: true },
  // [{ name: "Bookings", values: [1, 2, 3] }]
  series: { type: Array, required: true },
  categoryLabel: { type: String, default: "" },
  height: { type: Number, default: 260 },
});

const canvas = ref(null);
const showTable = ref(false);
let chart = null;

const empty = computed(() => props.labels.length === 0);
const ariaLabel = computed(() => `${props.title}. Use "Show table" for the values.`);

function datasets() {
  return props.series.map((item, index) => {
    const color = SERIES_COLORS[index];
    if (props.kind === "line") {
      return {
        label: item.name,
        data: item.values,
        borderColor: color,
        backgroundColor: color,
        borderWidth: 2,
        pointRadius: 4,
        pointHoverRadius: 6,
        pointBorderColor: "#ffffff",
        pointBorderWidth: 2,
        tension: 0,
      };
    }
    return {
      label: item.name,
      data: item.values,
      backgroundColor: color,
      // Round only the data end; the end on the baseline stays square.
      borderRadius: 4,
      borderSkipped: "start",
      maxBarThickness: 22,
      categoryPercentage: 0.72,
      barPercentage: 0.9,
    };
  });
}

function options() {
  const valueAxis = props.horizontal ? "x" : "y";
  const categoryAxis = props.horizontal ? "y" : "x";
  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  return {
    indexAxis: props.horizontal ? "y" : "x",
    responsive: true,
    maintainAspectRatio: false,
    animation: reduceMotion ? false : { duration: 300 },
    interaction: { mode: "index", intersect: false, axis: categoryAxis },
    plugins: {
      legend: { display: false },
      tooltip: {
        backgroundColor: "#191919",
        titleColor: "#ffffff",
        bodyColor: "#efefef",
        padding: 10,
        boxPadding: 4,
        usePointStyle: true,
      },
    },
    scales: {
      [valueAxis]: {
        beginAtZero: true,
        ticks: { color: INK_SECONDARY, precision: 0 },
        grid: { color: GRID },
        border: { display: false },
      },
      [categoryAxis]: {
        ticks: {
          color: INK_SECONDARY,
          autoSkip: true,
          maxRotation: 0,
          // Long names would be clipped on narrow screens; the tooltip and table show them in full.
          callback(value) {
            const text = this.getLabelForValue(value);
            return text.length > MAX_LABEL ? `${text.slice(0, MAX_LABEL - 1)}…` : text;
          },
        },
        grid: { display: false },
        border: { color: BASELINE },
      },
    },
  };
}

function render() {
  if (!canvas.value || empty.value) return;
  if (chart) {
    chart.data.labels = props.labels;
    chart.data.datasets = datasets();
    chart.update();
    return;
  }
  chart = new Chart(canvas.value, {
    type: props.kind,
    data: { labels: props.labels, datasets: datasets() },
    options: options(),
  });
}

watch(
  () => [props.labels, props.series, empty.value],
  async () => {
    await nextTick();
    if (empty.value && chart) {
      chart.destroy();
      chart = null;
    }
    render();
  },
  { deep: true, immediate: true },
);

onBeforeUnmount(() => {
  chart?.destroy();
  chart = null;
});
</script>
