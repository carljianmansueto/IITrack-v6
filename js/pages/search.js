import { initProtected, $, itemCard, bindCardActions, emitMetrics, fillOptions, escapeHTML } from '../app.js';
import { getList } from '../store.js';
import { linearSearch, binarySearch } from '../algo/search.js';
import { mergeSort, quickSort } from '../algo/sort.js';
import { Stack } from '../ds/stack.js';
import { CATEGORIES, LOCATIONS } from '../constants.js';

const REPORT_ID = /^#?iit-?(\d{1,6})$/i;
if (initProtected()) {
  const form = $('#filters'), grid = $('#results'), cleared = new Stack(); let timer;
  fillOptions($('#f-category'), CATEGORIES); fillOptions($('#f-location'), LOCATIONS);
  const snapshot = () => Object.fromEntries(new FormData(form)), defaults = JSON.stringify(snapshot());
  const byId = (a, b) => (a.id < b.id ? -1 : a.id > b.id ? 1 : 0);
  const orders = {
    new: (a, b) => new Date(b.date) - new Date(a.date), old: (a, b) => new Date(a.date) - new Date(b.date),
    az: (a, b) => a.name.localeCompare(b.name), za: (a, b) => b.name.localeCompare(a.name),
    claims: (a, b) => (b.claims?.length || 0) - (a.claims?.length || 0)
  };
  const plural = (n, word) => `${n} ${word}${n === 1 ? '' : 's'}`;

  function run() {
    let rows = getList().toArray(); const keyword = $('#keyword').value.trim(), idMatch = keyword.match(REPORT_ID);
    if (idMatch) {
      // Exact lookup by report number: binary search needs a sorted list, so merge sort by #IIT first.
      const ref = `IIT-${idMatch[1].padStart(4, '0')}`;
      const sorted = mergeSort(rows, (a, b) => (a.ref < b.ref ? -1 : a.ref > b.ref ? 1 : 0)), hit = binarySearch(sorted.results, ref, (i) => i.ref);
      rows = hit.result ? [hit.result] : []; emitMetrics(hit.metrics);
    } else if (keyword) {
      const out = linearSearch(rows, keyword, ['name', 'description', 'location', 'locationDetail', 'category']); rows = out.results; emitMetrics(out.metrics);
    }
    const v = snapshot();
    ['type', 'category', 'location', 'status'].forEach((k) => { if (v[k]) rows = rows.filter((i) => i[k] === v[k]); });
    if (v.from) rows = rows.filter((i) => new Date(i.date) >= new Date(`${v.from}T00:00:00`));
    if (v.to) rows = rows.filter((i) => new Date(i.date) <= new Date(`${v.to}T23:59:59.999`));
    const base = orders[v.sort] || orders.new, compare = (a, b) => base(a, b) || byId(a, b);
    // No picker: alphabetical orders use Quick Sort, the rest use (stable) Merge Sort. The readout below says which ran.
    const sorter = v.sort === 'az' || v.sort === 'za' ? quickSort : mergeSort, out = sorter(rows, compare);
    emitMetrics(out.metrics); rows = out.results;
    $('#result-count').textContent = `Found ${rows.length} match${rows.length === 1 ? '' : 'es'}`;
    const all = getList().toArray();
    grid.innerHTML = rows.length ? rows.map((i) => itemCard(i, { highlight: idMatch ? '' : keyword, items: all })).join('') : '<div class="empty"><div class="empty-art">🕵️</div><h3>Nothing here... yet.</h3><p>Try loosening a filter.</p></div>';
    bindCardActions(grid);
  }
  const syncUndo = () => { $('#undo-clear').hidden = cleared.isEmpty(); };
  form.oninput = () => { clearTimeout(timer); timer = setTimeout(run, 180); };
  // Clear pushes the current filters onto a Stack so the last clear can be undone (LIFO).
  $('#clear').onclick = () => { if (JSON.stringify(snapshot()) !== defaults) cleared.push(snapshot()); form.reset(); syncUndo(); run(); };
  $('#undo-clear').onclick = () => { const previous = cleared.pop(); if (previous) { form.reset(); Object.entries(previous).forEach(([k, val]) => { if (form.elements[k]) form.elements[k].value = val; }); } syncUndo(); run(); };
  syncUndo(); run();
}
