import { initProtected, $, $$, params, currentUser, escapeHTML, toast, confirmModal, relativeTime, handleOf, ordinal } from '../app.js';
import { findItem, loadData, approveClaim, rejectClaim, markReturned, reopenClaim, undoLastAction, peekAction } from '../store.js';

const norm = (s) => String(s).toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim();
const looksRight = (given, correct) => { const a = norm(given), b = norm(correct); return !!a && !!b && (a === b || a.includes(b) || b.includes(a)); };

if (initProtected()) {
  const root = $('#verify-root'), user = currentUser(), id = params().get('id');
  function render() {
    const item = findItem(id);
    if (!item || item.type !== 'found' || item.ownerId !== user.id) {
      root.innerHTML = '<div class="empty"><div class="empty-art">🔒</div><h1>Only the finder can verify claims.</h1><p>Open this page from one of your own Found reports.</p><a class="btn" href="my-reports.html">Back to My Reports</a></div>'; return;
    }
    const users = loadData().users, who = (uid) => users.find((u) => u.id === uid), open = item.status === 'Open', undo = peekAction();
    root.innerHTML = `<div class="section-head"><div><span class="eyebrow">Proof of ownership</span><h1>Verify &amp; approve claims</h1><p><b>${escapeHTML(item.name)}</b> <span class="ref">#${escapeHTML(item.ref)}</span> · ${item.status}</p></div><div class="card-actions"><a class="btn" href="my-reports.html">← My Reports</a>${undo ? '<button class="btn" data-undo>↶ Undo last action</button>' : ''}</div></div>
      <section class="note secret-box"><p class="eyebrow">🔒 Only you can see this</p><p><b>Your question:</b> ${escapeHTML(item.verifyQuestion || '(none set)')}</p><p><b>Correct answer:</b> <span class="answer">${escapeHTML(item.verifyAnswer || '(none set)')}</span></p></section>
      ${item.status === 'Claimed' ? `<section class="claim-box"><p><b>Approved for ${escapeHTML(handleOf(who(item.returnedTo)))}.</b> Message them to arrange the handoff. When the item is really in their hands, confirm it here. Other claims wait until then.</p><div class="card-actions"><button class="btn btn-primary" data-handoff>Confirm handoff (mark Returned)</button><button class="btn" data-reopen>Reopen claim</button><a class="btn btn-gold" href="chat.html?item=${item.id}&with=${item.returnedTo}">Message</a></div></section>` : item.status === 'Returned' ? `<p class="claim-box"><b>Returned to ${escapeHTML(handleOf(who(item.returnedTo)))}.</b> The claim line is closed.</p>` : ''}
      <h2>Claim line · processed strictly in order (Queue)</h2>
      ${item.claims.length ? `<ol class="verify-list">${item.claims.map((c, i) => {
        const ok = looksRight(c.answer, item.verifyAnswer), user_ = who(c.userId);
        return `<li class="verify-row ${i === 0 && open ? 'front' : ''}"><div><b>${ordinal(i + 1)} in line:</b> ${escapeHTML(handleOf(user_))} <small>${escapeHTML(user_?.name || '')} · joined ${relativeTime(c.date)}</small></div><div>Their answer: <q>${escapeHTML(c.answer || '(no answer)')}</q> <span class="chip ${ok ? 'good' : 'bad'}">${ok ? 'Looks like a match' : 'Does not match'}</span></div>${i === 0 && open ? `<div class="card-actions"><button class="btn btn-primary" data-approve>Approve this person</button><button class="btn btn-danger" data-reject>Reject</button><a class="btn btn-gold" href="chat.html?item=${item.id}&with=${c.userId}">Message</a></div>` : `<div class="card-actions"><small class="muted">${open ? `Waiting. Process ${ordinal(i)} first.` : item.status === 'Claimed' ? 'Paused until the handoff is done.' : 'Line closed.'}</small><a class="btn btn-small btn-gold" href="chat.html?item=${item.id}&with=${c.userId}">Message</a></div>`}</li>`;
      }).join('')}</ol>` : '<div class="empty"><h3>Nobody is in line yet.</h3><p>Claimants will appear here in the order they joined.</p></div>'}`;
    const first = item.claims[0], name = handleOf(who(first?.userId));
    $('[data-approve]')?.addEventListener('click', () => confirmModal(`Approve ${name}?`, 'They will be told their claim is approved. The item is marked Returned only after you confirm the handoff.', () => { approveClaim(item.id); toast(`Approved ${name}. Arrange the handoff, then confirm it.`, { label: 'Undo', run: () => { undoLastAction(); render(); } }); render(); }, { yes: 'Approve', no: 'Not yet', danger: false }));
    $('[data-reject]')?.addEventListener('click', () => confirmModal(`Reject ${name}?`, 'They will be told their answer did not match, and the next person moves up.', () => { rejectClaim(item.id); toast(`Rejected ${name}. Next in line moves up.`, { label: 'Undo', run: () => { undoLastAction(); render(); } }); render(); }, { yes: 'Reject answer', no: 'Cancel' }));
    $('[data-handoff]')?.addEventListener('click', () => confirmModal('Confirm the handoff?', 'Only do this once the item is really in the owner\'s hands. The report will be closed as Returned.', () => { markReturned(item.id); toast('Handoff confirmed. Case closed!', { label: 'Undo', run: () => { undoLastAction(); render(); } }); render(); }, { yes: 'Yes, it was handed over', no: 'Not yet', danger: false }));
    $('[data-reopen]')?.addEventListener('click', () => confirmModal('Reopen this claim?', 'The person goes back to the front of the claim line and the item is open again.', () => { reopenClaim(item.id); toast('Claim reopened.', { label: 'Undo', run: () => { undoLastAction(); render(); } }); render(); }, { yes: 'Reopen', no: 'Keep it', danger: false }));
    $('[data-undo]')?.addEventListener('click', () => { const a = undoLastAction(); if (a) toast(`Undone: ${a.label}`); render(); });
  }
  render();
}
