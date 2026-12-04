// services/debounce.js

/** Calls fn once the calls have stopped for `ms` milliseconds; used for search-as-you-type. */
export function debounce(fn, ms = 300) {
  let timer;
  return (...args) => {
    clearTimeout(timer);
    timer = setTimeout(() => fn(...args), ms);
  };
}
