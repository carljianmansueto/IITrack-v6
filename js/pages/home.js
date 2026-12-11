import { initProtected, $, currentUser, itemCard, bindCardActions, emitMetrics, escapeHTML, fillOptions } from '../app.js';
import { getList, getRecent } from '../store.js';
import { linearSearch } from '../algo/search.js';
import { CATEGORIES } from '../constants.js';
if (initProtected()) {
  const user = currentUser(), list = getList(), items = list.toArray();
  $('#greeting').textContent = `Hey ${user.name.split(' ')[0]}, lost anything lately?`;
  fillOptions($('#home-category'), CATEGORIES);
  const grid = $('#feed');
  const render = (rows) => {
    grid.innerHTML = rows.length ? rows.map((i) => itemCard(i, { items })).join('') : '<div class="empty"><div class="empty-art">🔎</div><h3>Nothing here... yet.</h3><p>The campus mystery is taking a snack break.</p></div>';
    bindCardActions(grid);
  };
  function run() {
    const out = linearSearch(getList().toArray(), $('#quick-search').value, ['name', 'description', 'location', 'locationDetail', 'category']);
    emitMetrics(out.metrics);
    const type = $('#home-type').value, category = $('#home-category').value;
    render(out.results.filter((i) => (!type || i.type === type) && (!category || i.category === category)));
  }
  ['input', 'change'].forEach((evt) => $('#quick-search').closest('section').addEventListener(evt, run));
  render(items);

  // Recently viewed: a Stack (LIFO). The item you opened last sits on top.
  const recent = getRecent(user.id);
  $('#recent').innerHTML = `<h2>Recently viewed</h2><p class="muted"><small>Stack · newest on top</small></p>${recent.length
    ? `<ol class="recent-stack">${recent.map((i, n) => `<li class="${n === 0 ? 'top' : ''}"><a href="item.html?id=${i.id}">${n === 0 ? '<span class="top-tag">TOP</span>' : ''}<b>${escapeHTML(i.name)}</b><small>#${escapeHTML(i.ref)} · ${i.type}</small></a></li>`).join('')}</ol>`
    : '<p class="muted">Items you open will pile up here.</p>'}`;

  $('#returned-stat').textContent = items.filter((i) => i.status === 'Returned').length;
  $('#waiting-stat').textContent = items.filter((i) => i.status === 'Open').length;
  $('#reports-stat').textContent = list.size();
  emitMetrics({ name: 'Linked List toArray', complexity: 'O(n)', steps: list.size(), ms: 0 });
}
