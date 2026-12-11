import { initProtected, $, currentUser, itemCard, bindCardActions, toast } from '../app.js';
import { getList, peekAction, actionCount, undoLastAction } from '../store.js';
if (initProtected()) {
  const grid = $('#reports'), undo = $('#undo-action'), hint = $('#undo-hint'); let current = 'all';
  function render(filter = current) {
    current = filter;
    const items = getList().toArray(), all = items.filter((i) => i.ownerId === currentUser().id);
    const rows = filter === 'all' ? all : filter === 'returned' ? all.filter((i) => i.status === 'Returned') : all.filter((i) => i.type === filter);
    grid.innerHTML = rows.length ? rows.map((i) => itemCard(i, { items })).join('') : '<div class="empty"><h3>Nothing here... yet.</h3></div>';
    bindCardActions(grid);
  }
  // Undo Last Action: pops the Stack, so the newest change is always the first one undone.
  function syncUndo() { const a = peekAction(); undo.disabled = !a; hint.textContent = a ? `Next undo: ${a.label} · ${actionCount()} on the stack` : ''; }
  undo.onclick = () => { const a = undoLastAction(); if (a) toast(`Undone: ${a.label}`); render(); syncUndo(); };
  window.addEventListener('iitrack:actions', syncUndo);
  document.querySelectorAll('[data-tab]').forEach((b) => b.onclick = () => { document.querySelector('.tab.active')?.classList.remove('active'); b.classList.add('active'); render(b.dataset.tab); });
  render(); syncUndo();
}
