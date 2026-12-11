/**
 * Search algorithms.
 * Linear search scans unsorted data: O(n). Binary search halves sorted data: O(log n).
 * Both return metrics so the live “Under the hood” panel can show real work.
 */
export function linearSearch(items, keyword, fields = ['name']) {
  const started = performance.now(), query = keyword.trim().toLowerCase();
  let comparisons = 0;
  const results = items.filter((item) => fields.some((field) => {
    comparisons++;
    return String(item[field] || '').toLowerCase().includes(query);
  }));
  return { results, metrics: { name: 'Linear Search', complexity: 'O(n)', steps: comparisons, ms: performance.now() - started } };
}

export function binarySearch(sortedItems, target, selector = (item) => item.id) {
  const started = performance.now(); let low = 0, high = sortedItems.length - 1, steps = 0;
  while (low <= high) {
    steps++; const mid = Math.floor((low + high) / 2), value = selector(sortedItems[mid]);
    if (value === target) return { result: sortedItems[mid], metrics: metric(steps) };
    if (value < target) low = mid + 1; else high = mid - 1;
  }
  return { result: null, metrics: metric(steps) };
  function metric(count) { return { name: 'Binary Search', complexity: 'O(log n)', steps: count, ms: performance.now() - started }; }
}
