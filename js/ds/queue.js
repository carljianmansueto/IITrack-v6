/**
 * Queue — First In, First Out collection.
 * enqueue: O(1), dequeue: amortized O(1), peek/size: O(1).
 * Used for fair item claim lines and ordered notifications.
 */
export class Queue {
  constructor(values = []) { this.items = [...values]; this.front = 0; }
  enqueue(value) { this.items.push(value); return value; }
  dequeue() {
    if (!this.size()) return undefined;
    const value = this.items[this.front++];
    if (this.front > 20) { this.items = this.items.slice(this.front); this.front = 0; }
    return value;
  }
  peek() { return this.items[this.front]; }
  size() { return this.items.length - this.front; }
  toArray() { return this.items.slice(this.front); }
}
