import { initProtected, $, params, currentUser, toast, fillOptions, flash, escapeHTML } from '../app.js';
import { findItem, saveItem, uid } from '../store.js';
import { CATEGORIES, LOCATIONS } from '../constants.js';
if (initProtected()) {
  const editId = params().get('edit'), existing = editId ? findItem(editId) : null;
  const type = existing ? existing.type : (params().get('type') === 'found' ? 'found' : 'lost'), user = currentUser();
  if (existing && existing.ownerId !== user.id) { toast('That report belongs to another student.'); location.href = 'home.html'; }
  const form = $('#report-form'), title = $('#report-title');
  fillOptions($('#category'), CATEGORIES); fillOptions($('#location'), LOCATIONS);
  title.textContent = existing ? `Edit your ${type} report` : `Report something ${type}`;
  $('[data-type-label]').textContent = type === 'lost' ? 'Where did it wander off?' : 'Nice find, campus hero!';
  if (type === 'found') { $('#storage-field').hidden = false; $('#verify-field').hidden = false; $('#verifyQuestion').required = true; $('#verifyAnswer').required = true; }

  // "Others" lets the reporter type any place that is not one of the listed colleges.
  const syncPlace = () => { const other = $('#location').value === 'Others'; $('#location-other-field').hidden = !other; $('#locationDetail').required = other; };
  $('#location').addEventListener('change', syncPlace);

  const toLocalInput = (d) => { const t = new Date(d); return new Date(t.getTime() - t.getTimezoneOffset() * 60000).toISOString().slice(0, 16); };
  if (existing) Object.entries(existing).forEach(([key, value]) => { const field = form.elements[key]; if (!field || field.type === 'file' || typeof value === 'object') return; field.value = key === 'date' ? toLocalInput(value) : String(value); });
  else form.elements.date.value = toLocalInput(Date.now());
  syncPlace();

  // A small thumbnail confirms which photo you picked.
  const thumb = $('#photo-thumb'), removeBtn = $('#photo-remove');
  const currentPhoto = () => (form.dataset.removePhoto ? '' : form.dataset.photo || (existing && existing.photo && !existing.photo.startsWith('images/samples/') ? existing.photo : ''));
  function showThumb() { const photo = currentPhoto(); thumb.hidden = !photo; removeBtn.hidden = !photo; thumb.innerHTML = photo ? `<img src="${escapeHTML(photo)}" alt="Selected photo">` : ''; }
  showThumb();
  $('#photo').onchange = () => {
    const file = $('#photo').files[0]; if (!file) return;
    const img = new Image(), reader = new FileReader();
    reader.onload = () => { img.src = reader.result; };
    img.onload = () => { const c = document.createElement('canvas'), max = 900, scale = Math.min(1, max / img.width); c.width = img.width * scale; c.height = img.height * scale; c.getContext('2d').drawImage(img, 0, 0, c.width, c.height); form.dataset.photo = c.toDataURL('image/jpeg', .72); delete form.dataset.removePhoto; showThumb(); };
    img.onerror = () => toast('That file could not be read as an image.');
    reader.readAsDataURL(file);
  };
  removeBtn.onclick = () => { form.dataset.removePhoto = '1'; delete form.dataset.photo; $('#photo').value = ''; showThumb(); };

  form.onsubmit = (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    const data = Object.fromEntries(new FormData(form)), other = data.location === 'Others';
    const item = { ...existing, ...data, id: existing?.id || uid('itm'), type, ownerId: user.id, ownerName: user.name, date: new Date(data.date).toISOString(),
      locationDetail: other ? data.locationDetail.trim() : '', status: existing?.status || 'Open', claims: existing?.claims || [], photo: currentPhoto(),
      lat: existing?.lat || 8.2287, lng: existing?.lng || 124.2453,
      verifyQuestion: type === 'found' ? data.verifyQuestion.trim() : '', verifyAnswer: type === 'found' ? data.verifyAnswer.trim() : '' };
    const saved = saveItem(item);
    flash(saved.matches.length && saved.isNew ? `Pinned! Possible Matches Found: ${saved.matches.length}` : existing ? 'Report updated!' : 'Report pinned to the board!');
    // replace() so the Back button on the next page skips this form
    location.replace(`item.html?id=${item.id}${saved.matches.length && saved.isNew ? '#matches' : ''}`);
  };
}
