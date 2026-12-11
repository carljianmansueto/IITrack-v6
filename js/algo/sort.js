/**
 * Sorting algorithms.
 * Bubble Sort repeatedly swaps neighbors: O(n²). Merge Sort divides and merges: O(n log n).
 * A developer toggle on Search lets students compare both algorithms.
 */
export function bubbleSort(input, compare) {
  const started = performance.now(), items = [...input]; let steps = 0;
  for (let end = items.length - 1; end > 0; end--) {
    let swapped = false;
    for (let i = 0; i < end; i++) {
      steps++;
      if (compare(items[i], items[i + 1]) > 0) {
        [items[i], items[i + 1]] = [items[i + 1], items[i]]; swapped = true;
      }
    }
    if (!swapped) break;
  }
  return pack(items, 'Bubble Sort', 'O(n²)', steps, started);
}

export function mergeSort(input, compare) {
  const started = performance.now(); let steps = 0;
  function divide(items) {
    if (items.length < 2) return items;
    const middle = Math.floor(items.length / 2), left = divide(items.slice(0, middle)), right = divide(items.slice(middle));
    const merged = []; let i = 0, j = 0;
    while (i < left.length && j < right.length) { steps++; merged.push(compare(left[i], right[j]) <= 0 ? left[i++] : right[j++]); }
    return merged.concat(left.slice(i), right.slice(j));
  }
  return pack(divide([...input]), 'Merge Sort', 'O(n log n)', steps, started);
}
/**
 * Quick Sort (Lomuto partition, middle element moved to the end as pivot).
 * Average O(n log n), worst case O(n²). Recurses into the smaller half so the stack stays shallow.
 */
export function quickSort(input, compare) {
  const started = performance.now(), items = [...input]; let steps = 0;
  const swap = (a, b) => { [items[a], items[b]] = [items[b], items[a]]; };
  function sort(low, high) {
    while (low < high) {
      swap(Math.floor((low + high) / 2), high);
      const pivot = items[high]; let boundary = low;
      for (let i = low; i < high; i++) { steps++; if (compare(items[i], pivot) < 0) swap(boundary++, i); }
      swap(boundary, high);
      if (boundary - low < high - boundary) { sort(low, boundary - 1); low = boundary + 1; }
      else { sort(boundary + 1, high); high = boundary - 1; }
    }
  }
  sort(0, items.length - 1);
  return pack(items, 'Quick Sort', 'O(n log n) avg', steps, started);
}
function pack(results, name, complexity, steps, started) {
  return { results, metrics: { name, complexity, steps, ms: performance.now() - started } };
}
