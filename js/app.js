import { loadData, saveData, deleteItem, undoLastAction, enqueueClaim, findItem, claimIndex, handleOf, ordinal, canMessage } from './store.js';
import { findMatches } from './match.js';
import { placeOf } from './constants.js';

export const $ = (s, r = document) => r.querySelector(s);
export const $$ = (s, r = document) => [...r.querySelectorAll(s)];
export const escapeHTML = (value = '') => String(value).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
export const params = () => new URLSearchParams(location.search);
export function session() { try { const s = JSON.parse(localStorage.getItem('iitrack.session')); if (s?.expires > Date.now()) return s; localStorage.removeItem('iitrack.session'); } catch { /* ignore */ } return null; }
export function currentUser() { const s = session(); return s ? loadData().users.find((u) => u.id === s.userId) || null : null; }
export function requireAuth() { if (!currentUser()) { localStorage.removeItem('iitrack.session'); location.replace('signin.html'); return false; } return true; }
export function signOut() { localStorage.removeItem('iitrack.session'); location.href = 'signin.html'; }
export function formatDate(d) { return new Intl.DateTimeFormat('en-PH', { dateStyle: 'medium' }).format(new Date(d)); }
export function relativeTime(d) {
  const minutes = Math.max(0, Math.round((Date.now() - new Date(d).getTime()) / 60000));
  if (minutes < 1) return 'just now'; if (minutes < 60) return `${minutes} min ago`;
  const hours = Math.round(minutes / 60); if (hours < 24) return `${hours} hr ago`;
  return `${Math.round(hours / 24)} d ago`;
}
export function fillOptions(select, values) { values.forEach((v) => select.append(new Option(v, v))); }

/** Custom vector illustrations: the default picture whenever a report has no uploaded photo. */
const ART = {
  'IDs': '<rect x="3" y="6" width="18" height="12" rx="2"/><circle cx="9" cy="11" r="1.8"/><path d="M6.5 16c.6-1.6 4.4-1.6 5 0M14 10h4M14 13h4"/>',
  'Gadgets': '<path d="M4 15v-3a8 8 0 0 1 16 0v3"/><rect x="3" y="14" width="4" height="6" rx="1.5"/><rect x="17" y="14" width="4" height="6" rx="1.5"/>',
  'Wallets': '<path d="M3 8a2 2 0 0 1 2-2h13v3"/><rect x="3" y="8" width="18" height="11" rx="2"/><circle cx="16.5" cy="13.5" r="1.2"/>',
  'Keys': '<circle cx="8" cy="12" r="3.5"/><path d="M11.5 12H21M17 12v3M20 12v2"/>',
  'Tumblers': '<path d="M7 3h10l-1.4 16.2a1.5 1.5 0 0 1-1.5 1.3H9.9a1.5 1.5 0 0 1-1.5-1.3z"/><path d="M7.4 8h9.2M12 3V1.5"/>',
  'Umbrellas': '<path d="M3 12a9 9 0 0 1 18 0z"/><path d="M12 12v6.5a2 2 0 0 1-4 0M12 3V2"/>',
  'Books': '<path d="M5 4.5A1.5 1.5 0 0 1 6.5 3H18v15H6.5A1.5 1.5 0 0 0 5 19.5z"/><path d="M5 19.5A1.5 1.5 0 0 0 6.5 21H18v-3M9 7h5"/>',
  'Bags': '<path d="M5 8h14l1 12H4z"/><path d="M9 8V6.5a3 3 0 0 1 6 0V8"/>'
};
const ART_DEFAULT = '<path d="M3 7l9-4 9 4v10l-9 4-9-4z"/><path d="M3 7l9 4 9-4M12 11v10"/>';
export function illustrationFor(category) {
  return `<svg class="illustration" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ART[category] || ART_DEFAULT}</svg>`;
}
export const photoOrArt = (item) => (item.photo ? `<img src="${escapeHTML(item.photo)}" alt="Photo of ${escapeHTML(item.name)}" data-art="${escapeHTML(item.category)}">` : illustrationFor(item.category));
// A missing or broken picture quietly turns back into the custom illustration.
document.addEventListener('error', (e) => { const img = e.target; if (img?.tagName === 'IMG' && img.dataset.art !== undefined) { const holder = document.createElement('span'); holder.innerHTML = illustrationFor(img.dataset.art); img.replaceWith(holder.firstElementChild); } }, true);

export function emitMetrics(metrics) { window.dispatchEvent(new CustomEvent('iitrack:metrics', { detail: metrics })); }
export function toast(message, action) {
  let region = $('.toast-region'); if (!region) { region = document.createElement('div'); region.className = 'toast-region'; region.setAttribute('aria-live', 'polite'); document.body.append(region); }
  const el = document.createElement('div'); el.className = 'toast';
  el.innerHTML = `<b>${escapeHTML(message)}</b>${action ? ` <button class="btn btn-small">${escapeHTML(action.label)}</button>` : ''}`; region.append(el);
  if (action) $('button', el).onclick = () => { action.run(); el.remove(); };
  setTimeout(() => el.remove(), 6500);
}
function openModal(html, { onClose } = {}) {
  const back = document.createElement('div'); back.className = 'modal-backdrop'; back.innerHTML = html; document.body.append(back);
  const close = () => { document.removeEventListener('keydown', onKey); back.remove(); onClose?.(); };
  const onKey = (e) => { if (e.key === 'Escape') close(); };
  document.addEventListener('keydown', onKey); back.onclick = (e) => { if (e.target === back) close(); };
  return { back, close };
}
export function confirmModal(title, text, onConfirm, { yes = 'Yes, let it go', no = 'Keep it', danger = true } = {}) {
  const { back, close } = openModal(`<div class="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title"><h2 id="modal-title">${escapeHTML(title)}</h2><p>${escapeHTML(text)}</p><div class="card-actions"><button class="btn ${danger ? 'btn-danger' : 'btn-primary'}" data-yes>${escapeHTML(yes)}</button><button class="btn" data-no>${escapeHTML(no)}</button></div></div>`);
  $('[data-no]', back).onclick = close; $('[data-yes]', back).onclick = () => { close(); onConfirm(); }; $('[data-no]', back).focus();
}
/** Proof of ownership: the claimant must answer the finder's secret question before joining the line. */
export function claimModal(item, onSubmit) {
  const { back, close } = openModal(`<form class="modal" role="dialog" aria-modal="true" aria-labelledby="claim-title" novalidate><h2 id="claim-title">Prove it’s yours</h2><p class="muted">The finder asked one question that only the real owner can answer. The finder will compare your answer before approving.</p><p class="claim-question"><b>${escapeHTML(item.verifyQuestion)}</b></p><label for="claim-answer">Your answer</label><input class="input" id="claim-answer" maxlength="120" autocomplete="off"><p class="error" data-claim-error role="alert"></p><div class="card-actions"><button class="btn btn-primary" type="submit">Join the claim line</button><button class="btn" type="button" data-no>Cancel</button></div></form>`);
  const input = $('#claim-answer', back); input.focus(); $('[data-no]', back).onclick = close;
  $('form', back).onsubmit = (e) => { e.preventDefault(); const answer = input.value.trim(); if (!answer) { $('[data-claim-error]', back).textContent = 'Please answer the question first.'; input.focus(); return; } close(); onSubmit(answer); };
}
/** Joins the claim line, asking the verification question first (older reports without one join directly). */
export function startClaim(item, user, done) {
  const join = (answer) => { const line = enqueueClaim(item.id, user.id, answer); if (line) { toast('You joined the claim line. Fingers crossed!'); done?.(line); } };
  if (item.verifyQuestion) claimModal(item, join); else join('');
}

export function itemCard(item, { highlight = '', items } = {}) {
  const user = currentUser(), own = user?.id === item.ownerId, q = highlight.trim();
  const mark = (text) => { const raw = String(text ?? ''); if (!q) return escapeHTML(raw); const re = new RegExp(`(${q.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')})`, 'ig'); return raw.split(re).map((part, i) => (i % 2 ? `<mark>${escapeHTML(part)}</mark>` : escapeHTML(part))).join(''); };
  const matches = own && item.status === 'Open' ? findMatches(item, items || loadData().items) : [];
  const place = user ? claimIndex(item, user.id) : -1, open = item.status === 'Open';
  let claimAction = '';
  if (item.type === 'found' && !own && open) claimAction = place >= 0 ? `<button class="btn btn-small btn-primary" disabled>${ordinal(place + 1)} in line</button>` : `<button class="btn btn-small btn-primary" data-claim="${item.id}">Claim this</button>`;
  if (item.type === 'found' && own && item.claims?.length && open) claimAction = `<a class="btn btn-small btn-primary" href="verify.html?id=${item.id}">Verify &amp; approve (${item.claims.length})</a>`;
  if (item.type === 'found' && own && item.status === 'Claimed') claimAction = `<a class="btn btn-small btn-primary" href="verify.html?id=${item.id}">Confirm handoff</a>`;
  return `<article class="item-card" data-id="${item.id}">
    <div class="item-photo">${photoOrArt(item)}</div>
    <div class="card-top"><h3>${mark(item.name)}</h3><span class="sticker ${item.type}">${item.type.toUpperCase()}</span></div>
    ${matches.length ? `<a class="match-badge" href="item.html?id=${item.id}#matches">★ Possible Matches Found! (${matches.length})</a>` : ''}
    <div class="card-meta"><span><b class="ref">#${escapeHTML(item.ref)}</b> · ⌖ ${mark(placeOf(item))}</span><span>${mark(item.category)} · ${formatDate(item.date)}</span><span><b class="status">${item.status}</b>${item.type === 'found' ? ` · Claim line: <span data-claim-count>${item.claims?.length || 0}</span>` : ''}</span></div>
    <p class="card-desc">${mark(item.description.slice(0, 92))}${item.description.length > 92 ? '…' : ''}</p>
    <div class="card-actions"><a class="btn btn-small" href="item.html?id=${item.id}">View</a>${!own && canMessage(item, user?.id) ? `<a class="btn btn-small btn-gold" href="chat.html?item=${item.id}">Message</a>` : ''}${claimAction}${own ? `<a class="btn btn-small" href="report.html?type=${item.type}&edit=${item.id}">Edit</a><button class="btn btn-small btn-ghost" data-delete="${item.id}">Delete</button>` : ''}</div>
  </article>`;
}
export function bindCardActions(root = document) {
  $$('[data-delete]', root).forEach((btn) => btn.onclick = () => confirmModal('Let this one go?', 'You can undo it with Undo Last Action.', () => {
    const gone = deleteItem(btn.dataset.delete); btn.closest('.item-card')?.remove();
    if (gone) toast('Report removed.', { label: 'Undo', run: () => { undoLastAction(); location.reload(); } });
  }));
  $$('[data-claim]', root).forEach((btn) => btn.onclick = () => {
    const item = findItem(btn.dataset.claim); if (!item) return;
    startClaim(item, currentUser(), (line) => {
      btn.disabled = true; btn.textContent = `${ordinal(line.size())} in line`;
      const count = btn.closest('.item-card')?.querySelector('[data-claim-count]'); if (count) count.textContent = line.size();
    });
  });
}

const BELL = '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 9a6 6 0 0 1 12 0c0 6 2 7 2 8H4c0-1 2-2 2-8"/><path d="M10 21h4"/></svg>';
function notificationPanel(user, wrap) {
  const bell = $('[data-notifications]', wrap), panel = $('.notif-panel', wrap);
  const mine = () => loadData().notifications.filter((n) => n.userId === user.id).sort((a, b) => new Date(b.date) - new Date(a.date));
  const badge = () => { const unread = mine().filter((n) => !n.read).length; bell.querySelector('.badge')?.remove(); if (unread) bell.insertAdjacentHTML('beforeend', `<span class="badge gold">${unread}</span>`); return unread; };
  const render = () => {
    const list = mine().slice(0, 10);
    panel.innerHTML = `<div class="notif-head"><b>Activity</b><button type="button" class="btn btn-small" data-readall>Mark all read</button></div>${list.length ? list.map((n) => `<button type="button" class="notif ${n.read ? '' : 'unread'}" data-note="${n.id}"><span>${escapeHTML(n.text)}</span><small>${relativeTime(n.date)}</small></button>`).join('') : '<p class="muted notif-empty">All quiet. No new clues!</p>'}`;
    $('[data-readall]', panel).onclick = () => { const data = loadData(); data.notifications.forEach((n) => { if (n.userId === user.id) n.read = true; }); saveData(data); badge(); render(); };
    $$('[data-note]', panel).forEach((b) => b.onclick = () => {
      const data = loadData(), note = data.notifications.find((n) => n.id === b.dataset.note); if (note) note.read = true; saveData(data);
      if (note?.link) location.href = note.link; else { badge(); render(); }
    });
  };
  bell.onclick = (e) => { e.stopPropagation(); const open = panel.hidden; panel.hidden = !open; bell.setAttribute('aria-expanded', String(open)); if (open) render(); };
  document.addEventListener('click', (e) => { if (!e.target.closest('.notif-wrap')) { panel.hidden = true; bell.setAttribute('aria-expanded', 'false'); } });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') panel.hidden = true; });
  badge();
}
function nav() {
  const user = currentUser(); if (!user) return;
  const data = loadData(), unreadMsgs = data.conversations.filter((c) => c.members.includes(user.id)).reduce((total, c) => total + c.messages.filter((m) => m.senderId !== user.id && !m.read).length, 0);
  const page = location.pathname.split('/').pop() || 'home.html';
  document.body.insertAdjacentHTML('afterbegin', `<a href="#main" class="skip">Skip to content</a><header class="topnav"><div class="container nav-inner"><a class="brand" href="home.html">IITrack<span class="brand-dot">.</span></a><nav class="nav-links" aria-label="Main navigation">${[['home.html', 'Home'], ['search.html', 'Search'], ['chat.html', 'Chat'], ['my-reports.html', 'My Reports']].map(([u, l]) => `<a class="nav-link ${page === u ? 'active' : ''}" href="${u}">${l}${u === 'chat.html' && unreadMsgs ? `<span class="badge gold" aria-label="${unreadMsgs} unread">${unreadMsgs}</span>` : ''}</a>`).join('')}</nav><div class="nav-tools"><div class="notif-wrap"><button class="nav-link nav-icon" data-notifications aria-label="Notifications" aria-expanded="false">${BELL}</button><div class="notif-panel" hidden></div></div><div class="profile-menu"><button class="avatar" aria-label="Open profile menu">${escapeHTML(user.name[0])}</button><div class="dropdown"><a href="profile.html">Profile</a><button data-signout>Sign Out</button></div></div></div></div></header>`);
  $('.avatar')?.addEventListener('click', () => $('.dropdown').classList.toggle('open')); $('[data-signout]')?.addEventListener('click', signOut);
  document.addEventListener('click', (e) => { if (!e.target.closest('.profile-menu')) $('.dropdown')?.classList.remove('open'); });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') $('.dropdown')?.classList.remove('open'); });
  notificationPanel(user, $('.notif-wrap'));
}
function footer() { document.body.insertAdjacentHTML('beforeend', '<footer class="footer"><div class="container footer-inner"><div><b class="brand">IITrack.</b><br><small>Lost it? Track it. Found it? Return it.</small></div><small>CCC 121 · Built for MSU-IIT students</small></div></footer>'); }
function hood() {
  document.body.insertAdjacentHTML('beforeend', '<button class="btn btn-maroon hood-toggle">Peek under the hood</button><aside class="hood" aria-live="polite"><h3>DSA Activity Monitor</h3><p class="muted" style="color:#eed6c8">Use search, sort, claims, or CRUD to see the algorithms work.</p><div class="hood-event">Linked List loaded · O(n) traversal</div></aside>');
  $('.hood-toggle').onclick = () => $('.hood').classList.toggle('open');
  window.addEventListener('iitrack:metrics', (e) => { $('.hood-event').innerHTML = `<b>${escapeHTML(e.detail.name)} ran</b><br>${e.detail.steps} comparisons/steps in ${e.detail.ms.toFixed(3)} ms · ${e.detail.complexity}`; });
}
export function flash(message) { try { sessionStorage.setItem('iitrack.flash', message); } catch { /* ignore */ } }
document.addEventListener('click', (e) => {
  const back = e.target.closest?.('[data-back]'); if (!back) return;
  e.preventDefault();
  if (history.length > 1 && document.referrer.startsWith(location.origin)) history.back(); else location.href = back.getAttribute('href') || 'home.html';
});
export const backLink = (href = 'home.html', label = '← Back') => `<a class="btn btn-small back-btn" href="${href}" data-back>${label}</a>`;
export function initProtected() {
  if (!requireAuth()) return false;
  nav(); footer(); hood();
  try { const note = sessionStorage.getItem('iitrack.flash'); if (note) { sessionStorage.removeItem('iitrack.flash'); toast(note); } } catch { /* ignore */ }
  try { if (sessionStorage.getItem('iitrack.undo')) { sessionStorage.removeItem('iitrack.undo'); toast('Report deleted.', { label: 'Undo', run: () => { undoLastAction(); location.reload(); } }); } } catch { /* ignore */ }
  window.addEventListener('iitrack:quota', () => toast('Storage is full. Try a smaller photo.'));
  return true;
}
export { handleOf, ordinal };
