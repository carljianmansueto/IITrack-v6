/**
 * Stack — Last In, First Out collection.
 * push/pop/peek/isEmpty are O(1). Used by Undo Delete and view history.
 */
export class Stack {
  constructor(values = []) { this.items = [...values]; }
  push(value) { this.items.push(value); return value; }
  pop() { return this.items.pop(); }
  peek() { return this.items[this.items.length - 1]; }
  isEmpty() { return this.items.length === 0; }
  toArray() { return [...this.items]; }
}
