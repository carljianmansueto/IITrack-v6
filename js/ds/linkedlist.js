/**
 * Singly Linked List — stores item records as connected nodes.
 * insertAtHead/insertAtTail: O(1), search/update/delete: O(n), toArray: O(n).
 * IITrack uses this instead of a plain array for all item CRUD operations.
 */
class Node {
  constructor(value, next = null) { this.value = value; this.next = next; }
}

export class LinkedList {
  constructor(items = []) {
    this.head = null; this.tail = null; this.length = 0;
    items.forEach((item) => this.insertAtTail(item));
  }
  insertAtHead(value) {
    this.head = new Node(value, this.head);
    if (!this.tail) this.tail = this.head;
    this.length++; return value;
  }
  insertAtTail(value) {
    const node = new Node(value);
    if (!this.head) this.head = this.tail = node;
    else { this.tail.next = node; this.tail = node; }
    this.length++; return value;
  }
  findById(id) {
    let current = this.head;
    while (current) { if (current.value.id === id) return current.value; current = current.next; }
    return null;
  }
  updateById(id, changes) {
    const item = this.findById(id);
    if (!item) return null;
    Object.assign(item, changes); return item;
  }
  deleteById(id) {
    let current = this.head, previous = null;
    while (current) {
      if (current.value.id === id) {
        if (previous) previous.next = current.next; else this.head = current.next;
        if (current === this.tail) this.tail = previous;
        this.length--; return current.value;
      }
      previous = current; current = current.next;
    }
    return null;
  }
  toArray() {
    const result = []; let current = this.head;
    while (current) { result.push(current.value); current = current.next; }
    return result;
  }
  size() { return this.length; }
}
