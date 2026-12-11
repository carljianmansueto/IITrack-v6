/**
 * Browser persistence layer. BACKEND HOOK: replace these localStorage reads/writes
 * with authenticated database/API calls in production.
 * Everything is saved as one JSON document, so data survives closing the browser.
 */
import { LinkedList } from './ds/linkedlist.js';
import { Stack } from './ds/stack.js';
import { Queue } from './ds/queue.js';
import { findMatches } from './match.js';
import { CATEGORIES, LOCATIONS } from './constants.js';

const KEY = 'iitrack.v2';
const MAX_ACTIONS = 25, MAX_RECENT = 6;
const now = Date.now();
const daysAgo = (n) => new Date(now - n * 86400000).toISOString();
const clone = (x) => JSON.parse(JSON.stringify(x));
const announce = () => { try { window.dispatchEvent(new CustomEvent('iitrack:actions')); } catch { /* not in a browser */ } };

export const handleOf = (user) => (user ? `@${String(user.email).split('@')[0]}` : '@unknown');
export const ordinal = (n) => { const s = ['th', 'st', 'nd', 'rd'], v = n % 100; return n + (s[(v - 20) % 10] || s[v] || s[0]); };
export const refLabel = (item) => `#${item.ref}`;

// id, name, type, category, location, typed place (for "Others"), description, verification question, answer
const SAMPLE = [
  ['itm-101', 'Black Hydro Flask', 'found', 'Tumblers', 'Others', 'Library', 'Found beside the second-floor reading nook. Has two tiny stickers.', 'Which sticker is near the bottom of the flask?', 'sun'],
  ['itm-102', 'Blue IIT ID Lace', 'lost', 'IDs', 'CCS', '', 'My ID lace has a small pixel-art keychain.'],
  ['itm-103', 'Scientific Calculator', 'found', 'Gadgets', 'COE', '', 'Casio calculator left in Room 203 after class.', 'What surname is written on the back?', 'Reyes'],
  ['itm-104', 'Maroon Umbrella', 'lost', 'Umbrellas', 'Others', 'Main Gate', 'Foldable umbrella with a wooden handle.'],
  ['itm-105', 'Canvas Tote Bag', 'found', 'Bags', 'CASS', '', 'Cream tote with notebooks inside.', 'What patch is on the strap?', 'Nike'],
  ['itm-106', 'Silver House Keys', 'lost', 'Keys', 'Others', 'Gymnasium', 'Three keys with a red carabiner.'],
  ['itm-107', 'Wireless Earbuds', 'found', 'Gadgets', 'CED', '', 'White earbuds in a transparent case.', 'What color is the case lining?', 'pink'],
  ['itm-108', 'Data Structures Book', 'lost', 'Books', 'CCS', '', 'Borrowed copy with yellow highlights.'],
  ['itm-109', 'Brown Wallet', 'found', 'Wallets', 'CEBA', '', 'No cash; school receipt is inside.', 'What is the name on the receipt?', 'Dela Cruz'],
  ['itm-110', 'Denim Jacket', 'lost', 'Others', 'CHS', '', 'Oversized jacket with a CCC patch.'],
  ['itm-111', 'Purple Backpack', 'found', 'Bags', 'CSM', '', 'Small backpack turned over to the desk.', 'What keychain hangs on the zipper?', 'star'],
  ['itm-112', 'Drafting Ruler', 'lost', 'Others', 'COE', '', 'Transparent 30cm ruler with initials.']
];

function defaults() {
  const users = [['user-demo', 'Mika Santos', 'mika@g.msuiit.edu.ph', 45], ['user-sample', 'Ari Villanueva', 'ari@g.msuiit.edu.ph', 80]].map(([id, name, email, d]) => ({ id, name, email, salt: 'demo', hash: 'demo', joined: daysAgo(d) }));
  const items = SAMPLE.map((x, i) => {
    const mine = i % 4 === 0, owner = users[mine ? 0 : 1];
    return { id: x[0], ref: `IIT-${String(i + 1).padStart(4, '0')}`, name: x[1], type: x[2], category: x[3], location: x[4], locationDetail: x[5], description: x[6],
      verifyQuestion: x[7] || '', verifyAnswer: x[8] || '', date: daysAgo(i % 8), status: i === 4 ? 'Returned' : 'Open', returnedTo: '',
      ownerId: owner.id, ownerName: owner.name, lat: 8.2284 + (i % 4) * .0005, lng: 124.2452 + (i % 3) * .0006, claims: [], photo: `images/samples/${x[0]}.jpg`,
      storage: x[2] === 'found' ? 'With the finder / campus security' : '' };
  });
  return normalize({
    users, items, actions: [], recent: {}, nextRef: SAMPLE.length + 1,
    notifications: [
      { id: 'n2', userId: 'user-demo', text: 'New message from @ari', link: 'chat.html?conversation=c1', read: false, date: daysAgo(1) }],
    conversations: [{ id: 'c1', itemId: 'itm-101', members: ['user-demo', 'user-sample'], messages: [
      { id: 'm1', senderId: 'user-sample', text: 'Hi! Does the flask have a sun sticker?', date: daysAgo(1), read: true },
      { id: 'm2', senderId: 'user-demo', text: 'It does! Tell me one more detail so I can verify.', date: daysAgo(1), read: true }] }]
  });
}

/** One-time cleanup of the made-up sample people from earlier versions (runs once per save, never touches real claims). */
function removeSampleClaimants(d) {
  const fakeUsers = new Set(['user-cheann', 'user-carl']);
  d.users = d.users.filter((u) => !fakeUsers.has(u.id));
  d.notifications = d.notifications.filter((n) => !fakeUsers.has(n.userId) && !/@(cheann|carl)\b/.test(n.text));
  d.items.forEach((item) => {
    item.claims = item.claims.filter((c) => !fakeUsers.has(c.userId) && !(item.id === 'itm-109' && c.userId === 'user-sample' && c.answer === 'Santos'));
  });
}

/** Moves older reports onto the current category and location lists. Safe to run any number of times. */
function migrateLists(d) {
  d.items.forEach((item) => {
    if (!CATEGORIES.includes(item.category)) {
      const old = item.category, name = String(item.name);
      item.category = old === 'Wallets & Keys' ? (/key/i.test(name) ? 'Keys' : 'Wallets')
        : old === 'Tumblers & Umbrellas' ? (/umbrella/i.test(name) ? 'Umbrellas' : 'Tumblers')
        : old === 'Bags, Apparel & Others' ? (/bag|backpack|tote/i.test(name) ? 'Bags' : 'Others')
        : old === 'ID' ? 'IDs' : old === 'Gadget' ? 'Gadgets' : old === 'Wallet' ? 'Wallets' : old === 'Tumbler' ? 'Tumblers' : old === 'Bag' ? 'Bags' : 'Others';
    }
    if (!LOCATIONS.includes(item.location)) { item.locationDetail = item.locationDetail || item.location; item.location = 'Others'; }
    item.locationDetail ??= '';
    if (/^itm-1(0[1-9]|1[0-2])$/.test(item.id) && !item.photo) item.photo = `images/samples/${item.id}.jpg`;
  });
}

/** Fills in anything missing so older saves and imported backups never crash the app. */
function normalize(d) {
  d.users ??= []; d.items ??= []; d.actions ??= []; d.notifications ??= []; d.conversations ??= []; d.recent ??= {};
  d.nextRef ??= d.items.length + 1;
  d.items.forEach((item) => {
    item.claims = (item.claims || []).map((c) => (typeof c === 'string' ? { userId: c, answer: '', date: new Date().toISOString() } : c));
    item.verifyQuestion ??= ''; item.verifyAnswer ??= ''; item.returnedTo ??= ''; item.approvedClaim ??= null;
    if (!item.ref) item.ref = `IIT-${String(d.nextRef++).padStart(4, '0')}`;
  });
  migrateLists(d);
  if ((d.dataVersion || 0) < 3) { removeSampleClaimants(d); d.dataVersion = 3; }
  return d;
}

export function loadData() {
  try {
    const raw = localStorage.getItem(KEY);
    if (!raw) { const data = defaults(); saveData(data); return data; }
    return normalize(JSON.parse(raw));
  } catch { return defaults(); }
}
export function saveData(data) {
  try { localStorage.setItem(KEY, JSON.stringify(data)); return true; }
  catch { window.dispatchEvent(new CustomEvent('iitrack:quota')); return false; }
}
export function resetData() { localStorage.removeItem(KEY); localStorage.removeItem('iitrack.session'); location.href = 'index.html'; }

/** Save to a file: the whole board as downloadable JSON, and the way back in. */
export function exportData() { return JSON.stringify(loadData(), null, 2); }
export function importData(text) {
  const parsed = JSON.parse(text);
  if (!parsed || !Array.isArray(parsed.users) || !Array.isArray(parsed.items)) throw new Error('That file is not an IITrack backup.');
  if (!saveData(normalize(parsed))) throw new Error('Not enough browser storage for this backup.');
}

// ---- Items (Linked List) -------------------------------------------------------------------
export function getList() { return new LinkedList(loadData().items); }
export function saveList(list) { const data = loadData(); data.items = list.toArray(); return saveData(data); }
export function findItem(id) { return getList().findById(id); }
export function uid(prefix = 'id') { return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`; }

/** Creates or updates a report. New reports get a #IIT number and are auto-matched against the opposite type. */
export function saveItem(item) {
  const data = loadData(), list = new LinkedList(data.items), existing = list.findById(item.id);
  if (existing) list.updateById(item.id, item);
  else { item.ref = item.ref || `IIT-${String(data.nextRef++).padStart(4, '0')}`; list.insertAtHead(item); }
  data.items = list.toArray();
  const matches = findMatches(item, data.items);
  if (!existing && matches.length) {
    notify(data, item.ownerId, `Possible Matches Found! ${matches.length} ${matches[0].item.type} report${matches.length > 1 ? 's' : ''} may match “${item.name}”`, `item.html?id=${item.id}#matches`);
    matches.slice(0, 3).forEach((m) => notify(data, m.item.ownerId, `“${item.name}” was just reported and may match your ${m.item.type} report “${m.item.name}”`, `item.html?id=${m.item.id}#matches`));
  }
  saveData(data);
  return { item, matches, isNew: !existing };
}

// ---- Notifications -------------------------------------------------------------------------
export function notify(data, userId, text, link = '', { merge = false } = {}) {
  const same = merge && data.notifications.find((n) => n.userId === userId && !n.read && n.link === link);
  if (same) { same.text = text; same.date = new Date().toISOString(); return same; }
  const note = { id: uid('n'), userId, text, link, read: false, date: new Date().toISOString() };
  data.notifications.push(note); return note;
}
export function unreadCount(userId) { return loadData().notifications.filter((n) => n.userId === userId && !n.read).length; }

// ---- Undo (Stack, LIFO) --------------------------------------------------------------------
function record(data, action) {
  const stack = new Stack(data.actions); stack.push({ ...action, date: new Date().toISOString() });
  data.actions = stack.toArray().slice(-MAX_ACTIONS);
}
export function peekAction() { return new Stack(loadData().actions).peek() || null; }
export function actionCount() { return loadData().actions.length; }
export function undoLastAction() {
  const data = loadData(), stack = new Stack(data.actions), action = stack.pop();
  if (!action) return null;
  data.actions = stack.toArray();
  if (action.type === 'delete') data.items.splice(Math.min(action.index, data.items.length), 0, action.item);
  else if (action.type === 'status') { const item = data.items.find((i) => i.id === action.itemId); if (item) Object.assign(item, action.prev); }
  saveData(data); announce(); return action;
}
export function deleteItem(id) {
  const data = loadData(), list = new LinkedList(data.items), index = data.items.findIndex((i) => i.id === id), deleted = list.deleteById(id);
  if (deleted) { record(data, { type: 'delete', label: `Deleted “${deleted.name}”`, item: deleted, index }); data.items = list.toArray(); saveData(data); announce(); }
  return deleted;
}
function statusChange(data, item, label, mutate) {
  const prev = { status: item.status, returnedTo: item.returnedTo || '', claims: clone(item.claims), approvedClaim: clone(item.approvedClaim || null) };
  mutate(); record(data, { type: 'status', itemId: item.id, label, prev });
}
/**
 * Closing a report as Returned.
 * Lost item: the owner got it back (any time while open).
 * Found item: only after a claimant was approved AND the finder confirms the handoff really happened.
 */
export function markReturned(itemId) {
  const data = loadData(), item = data.items.find((i) => i.id === itemId); if (!item) return null;
  const allowed = item.type === 'found' ? item.status === 'Claimed' : item.status === 'Open';
  if (!allowed) return null;
  statusChange(data, item, item.type === 'found' ? `Confirmed the handoff of “${item.name}”` : `Marked “${item.name}” as Returned`, () => { item.status = 'Returned'; });
  saveData(data); announce(); return item;
}

// ---- Claims (Queue, FIFO) ------------------------------------------------------------------
export const claimIndex = (item, userId) => (item.claims || []).findIndex((c) => c.userId === userId);

const hasChat = (itemId, a, b) => loadData().conversations.some((c) => c.itemId === itemId && c.members.includes(a) && (!b || c.members.includes(b)));
/**
 * Who may open a chat about an item.
 * Lost item: anyone can reach the owner. Found item: only people in the claim line (or the person it was returned to),
 * so the finder's private question is answered first. Chats that already exist keep working.
 */
export function canMessage(item, userId) {
  if (!item || !userId || item.ownerId === userId) return false;
  if (item.type === 'lost') return true;
  return claimIndex(item, userId) >= 0 || item.returnedTo === userId || hasChat(item.id, userId, item.ownerId);
}
/** The finder may message anyone who is (or was) in the claim line of their Found item. */
export function canMessageClaimant(item, ownerId, claimantId) {
  if (!item || item.type !== 'found' || item.ownerId !== ownerId || claimantId === ownerId) return false;
  return claimIndex(item, claimantId) >= 0 || item.returnedTo === claimantId || hasChat(item.id, claimantId, ownerId);
}

/** Joins the end of the claim line with the answer to the finder's verification question. */
export function enqueueClaim(itemId, userId, answer = '') {
  const data = loadData(), item = data.items.find((i) => i.id === itemId);
  if (!item || item.type !== 'found' || item.ownerId === userId || item.status !== 'Open') return null;
  const queue = new Queue(item.claims);
  if (!queue.toArray().some((c) => c.userId === userId)) {
    queue.enqueue({ userId, answer: String(answer).trim().slice(0, 200), date: new Date().toISOString() });
    notify(data, item.ownerId, `${handleOf(data.users.find((u) => u.id === userId))} joined the claim line for “${item.name}”`, `verify.html?id=${item.id}`);
  }
  item.claims = queue.toArray(); saveData(data); return queue;
}
/**
 * Approves the person at the FRONT of the line. The item becomes "Claimed" (approved, waiting for the handoff).
 * It only becomes Returned when the finder confirms the handoff with markReturned().
 */
export function approveClaim(itemId) {
  const data = loadData(), item = data.items.find((i) => i.id === itemId); if (!item || item.status !== 'Open' || !item.claims.length) return null;
  const claim = new Queue(item.claims).peek();
  statusChange(data, item, `Approved ${handleOf(data.users.find((u) => u.id === claim.userId))} on “${item.name}”`, () => {
    const queue = new Queue(item.claims); queue.dequeue(); item.claims = queue.toArray(); item.status = 'Claimed'; item.returnedTo = claim.userId; item.approvedClaim = claim;
  });
  notify(data, claim.userId, `Your claim on “${item.name}” was approved. Message the finder to arrange the handoff.`, `chat.html?item=${item.id}`);
  saveData(data); announce(); return claim;
}
/** The handoff fell through: the approved person goes back to the front of the line and the item is open again. */
export function reopenClaim(itemId) {
  const data = loadData(), item = data.items.find((i) => i.id === itemId); if (!item || item.status !== 'Claimed' || !item.approvedClaim) return null;
  const claim = item.approvedClaim;
  statusChange(data, item, `Reopened the claim on “${item.name}”`, () => { item.claims = [claim, ...item.claims]; item.status = 'Open'; item.returnedTo = ''; item.approvedClaim = null; });
  notify(data, claim.userId, `The handoff of “${item.name}” was cancelled by the finder, so you are back in the claim line.`, `item.html?id=${item.id}`);
  saveData(data); announce(); return claim;
}
/** Rejects the person at the front of the line; the next claimant moves up. */
export function rejectClaim(itemId) {
  const data = loadData(), item = data.items.find((i) => i.id === itemId); if (!item || item.status !== 'Open' || !item.claims.length) return null;
  const claim = new Queue(item.claims).peek();
  statusChange(data, item, `Rejected ${handleOf(data.users.find((u) => u.id === claim.userId))} on “${item.name}”`, () => {
    const queue = new Queue(item.claims); queue.dequeue(); item.claims = queue.toArray();
  });
  notify(data, claim.userId, `Your answer for “${item.name}” did not match, so your claim was declined.`, `item.html?id=${item.id}`);
  saveData(data); announce(); return claim;
}

// ---- Recently viewed (Stack, newest on top) ------------------------------------------------
export function pushRecent(userId, itemId) {
  const data = loadData(), kept = (data.recent[userId] || []).filter((id) => id !== itemId), stack = new Stack(kept);
  stack.push(itemId); data.recent[userId] = stack.toArray().slice(-MAX_RECENT); saveData(data);
}
export function getRecent(userId) {
  const data = loadData(), stack = new Stack(data.recent[userId] || []), out = [];
  const copy = new Stack(stack.toArray()); while (!copy.isEmpty()) { const id = copy.pop(); const item = data.items.find((i) => i.id === id); if (item) out.push(item); }
  return out; // popped from the top, so index 0 is the newest
}

// ---- Chat (messages kept in a Linked List, appended at the tail) ---------------------------
export function sendMessage(conversationId, senderId, text) {
  const data = loadData(), convo = data.conversations.find((c) => c.id === conversationId); if (!convo || !text.trim()) return null;
  const history = new LinkedList(convo.messages), message = { id: uid('msg'), senderId, text: text.trim(), date: new Date().toISOString(), read: false };
  history.insertAtTail(message); convo.messages = history.toArray();
  const sender = data.users.find((u) => u.id === senderId);
  convo.members.filter((id) => id !== senderId).forEach((id) => notify(data, id, `New message from ${handleOf(sender)}`, `chat.html?conversation=${convo.id}`, { merge: true }));
  saveData(data); return message;
}
