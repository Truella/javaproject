/* Live build: thin client over the Java API (see ApiServer). No business
 * logic here — validation messages come from the server. Start the backend
 * with `java ... com.restaurant.App --serve 8080` (add --fresh for seeds).
 */
'use strict';

const qs = new URLSearchParams(location.search);
let API = qs.get('api') || localStorage.getItem('restaurant-api-base') || '';
if (!API && location.protocol === 'file:') API = 'http://localhost:8080';
if (qs.get('api')) localStorage.setItem('restaurant-api-base', API);
API = API.replace(/\/+$/, '');

async function api(method, path, body) {
  let res;
  try {
    res = await fetch(API + path, {
      method,
      headers: { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (e) {
    throw new Error('Cannot reach the Java backend at ' + (API || '(same origin)') + ' — is it running? (App --serve 8080)');
  }
  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { error: text };
  }
  if (!res.ok) throw new Error((data && data.error) || ('Request failed: ' + res.status));
  return data;
}
const get = (p) => api('GET', p);
const post = (p, b) => api('POST', p, b || {});
const del = (p) => api('DELETE', p);

/* ---------- helpers ---------- */
const fmt = (n) => Number(n).toFixed(2);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
function showError(msg) {
  const el = document.getElementById('error');
  if (!msg) { el.hidden = true; el.textContent = ''; return; }
  el.hidden = false; el.textContent = msg;
}

/* ---------- cached server state ---------- */
let MENU = { categories: [], items: [] };
let TABLES = [];
let lastOrder = null;
let staffTableNo = null;

async function refreshCaches() {
  [MENU, TABLES] = await Promise.all([get('/api/menu'), get('/api/tables')]);
}

/* ---------- rendering ---------- */
const $ = (id) => document.getElementById(id);
const statusTag = (s) => `<span class="tag">${esc(s.replace('_', ' '))}</span>`;

function selectedTableNo(id) {
  const v = $(id).value;
  return v ? Number(v) : null;
}
function updateTableStatusLine() {
  const no = selectedTableNo('tableActionSel');
  const t = TABLES.find((x) => x.number === no);
  $('tableStatusLine').textContent = t ? `Seats ${t.capacity}, currently ${t.status}.` : '';
}
function renderTables() {
  const rows = [...TABLES].sort((a, b) => a.number - b.number);
  const sel = $('tableActionSel');
  const prev = sel.value;
  sel.innerHTML = rows.map((t) => `<option value="${t.number}">Table ${t.number} — seats ${t.capacity} — ${t.status}</option>`).join('')
    || '<option value="">No tables</option>';
  if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
  updateTableStatusLine();
  $('tablesTable').innerHTML = '<thead><tr><th>Table</th><th>Seats</th><th>Status</th></tr></thead><tbody>'
    + rows.map((t) => `<tr><td>${t.number}</td><td>${t.capacity}</td><td>${esc(t.status)}</td></tr>`).join('')
    + '</tbody>';
}
function renderResTables() {
  const sel = $('resTable');
  const prev = sel.value;
  sel.innerHTML = '<option value="">Auto (best fit)</option>' + [...TABLES].sort((a, b) => a.number - b.number)
    .map((t) => `<option value="${t.number}">Table ${t.number} (seats ${t.capacity}, ${t.status})</option>`).join('');
  if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
}
function bookingRow(r) {
  const btns = [];
  if (r.status === 'PENDING') {
    btns.push(`<button class="btn btn-sm" data-confirm="${r.id}">Confirm</button>`);
    btns.push(`<button class="btn btn-plain btn-sm" data-cancel="${r.id}">Decline</button>`);
  }
  if (r.status === 'CONFIRMED') btns.push(`<button class="btn btn-plain btn-sm" data-arrived="${r.id}">Mark arrived</button>`);
  if (r.status === 'CONFIRMED' || r.status === 'ARRIVED') {
    btns.push(`<button class="btn btn-sm" data-seatres="${r.id}">Seat</button>`);
    btns.push(`<button class="btn btn-plain btn-sm" data-noshow="${r.id}">No-show</button>`);
    btns.push(`<button class="btn btn-plain btn-sm" data-cancel="${r.id}">Cancel</button>`);
  }
  return `<li><b>${esc(r.guestName)}</b> ${statusTag(r.status)} <span class="ref">${esc(r.ref)}</span><br/>`
    + `party of ${r.partySize} · table ${r.tableNumber} · ${esc(r.dateTime.replace('T', ' ').slice(0, 16))}<br/>`
    + `<span class="meta">${esc(r.phone)}</span>`
    + (btns.length ? `<div class="row">${btns.join('')}</div>` : '')
    + `</li>`;
}
async function renderReservations(dateStr) {
  const q = ($('resSearch').value || '').trim().toLowerCase();
  const list = $('resList');
  const rows = await get('/api/reservations?date=' + encodeURIComponent(dateStr || ''))
    .then((rs) => rs.filter((r) => !q || r.guestName.toLowerCase().includes(q) || r.ref.toLowerCase().includes(q) || r.phone.includes(q)));
  list.innerHTML = rows.map(bookingRow).join('') || '<li class="hint">No bookings match.</li>';
  const bind = (attr, fn) => list.querySelectorAll(`[${attr}]`).forEach((b) => b.onclick = () => mutate(() => fn(b.getAttribute(attr))));
  bind('data-cancel', (id) => post('/api/reservations/cancel', { id }));
  bind('data-confirm', (id) => post('/api/reservations/confirm', { id }));
  bind('data-arrived', (id) => post('/api/reservations/arrive', { id }));
  bind('data-noshow', (id) => post('/api/reservations/noshow', { id }));
  bind('data-seatres', async (id) => {
    const r = await get('/api/reservations?date=' + encodeURIComponent($('resDate').value));
    const b = r.find((x) => x.id === id);
    await post('/api/reservations/seat', { id });
    setStaffTable(b.tableNumber);
    setSection('orders');
  });
}
function renderOrderSelects() {
  const rows = [...TABLES].sort((a, b) => a.number - b.number);
  for (const id of ['orderTable', 'billTable']) {
    const sel = $(id);
    const prev = staffTableNo != null ? String(staffTableNo) : sel.value;
    sel.innerHTML = rows.map((t) => `<option value="${t.number}">Table ${t.number} (${t.status})</option>`).join('');
    if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
  }
  const ocPrev = $('orderCat').value;
  $('orderCat').innerHTML = MENU.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  if ([...$('orderCat').options].some((o) => o.value === ocPrev)) $('orderCat').value = ocPrev;
  renderOrderItems();
}
function renderOrderItems() {
  const catId = $('orderCat').value;
  $('orderItem').innerHTML = MENU.items.filter((i) => i.categoryId === catId)
    .map((i) => `<option value="${i.id}">${esc(i.name)} — $${fmt(i.price)}</option>`).join('')
    || '<option value="">(no items)</option>';
}
async function renderOrder() {
  const ul = $('orderLines');
  const tableNo = Number($('orderTable').value);
  lastOrder = null;
  if (!Number.isInteger(tableNo)) { ul.innerHTML = '<li class="hint">No tables yet.</li>'; $('orderTotal').textContent = ''; return; }
  let o = null;
  try {
    o = await get('/api/orders/active?table=' + tableNo);
  } catch (e) {
    if (!String(e.message).includes('No active order')) throw e;
  }
  if (!o || !o.lines.length) { ul.innerHTML = '<li class="hint">No lines yet.</li>'; $('orderTotal').textContent = ''; return; }
  lastOrder = o;
  ul.innerHTML = o.lines.map((l) => `<li><b>${esc(l.name)}</b> <span class="meta">[${esc(l.category)}] $${fmt(l.price)}${l.note ? ` · “${esc(l.note)}”` : ''}</span><br/>`
    + `qty <input type="number" min="1" value="${l.qty}" data-qty="${l.id}" style="width:64px" /> `
    + `<button class="btn btn-plain btn-sm" data-rm="${l.id}">Remove</button></li>`).join('');
  const b = await get('/api/bill?orderId=' + encodeURIComponent(o.id));
  $('orderTotal').textContent = `Subtotal $${fmt(b.subtotal)} · Discount -$${fmt(b.discount)} · Total $${fmt(b.grand)} (${o.status})`;
  ul.querySelectorAll('[data-rm]').forEach((btn) => btn.onclick = () => mutate(() => del('/api/orders/lines?orderId=' + encodeURIComponent(o.id) + '&lineId=' + encodeURIComponent(btn.dataset.rm))));
  ul.querySelectorAll('[data-qty]').forEach((inp) => inp.onchange = () => mutate(() => post('/api/orders/lines/qty', { orderId: o.id, lineId: inp.dataset.qty, qty: Number(inp.value) })));
}
async function renderBill() {
  const tableNo = Number($('billTable').value);
  const out = $('billOut');
  $('splitOut').textContent = '';
  let o = null;
  try {
    o = await get('/api/orders/active?table=' + tableNo);
  } catch (e) {
    if (!String(e.message).includes('No active order')) throw e;
  }
  if (!o || !o.lines.length) { out.textContent = `No open order for table ${tableNo}.`; return null; }
  const b = await get('/api/bill?orderId=' + encodeURIComponent(o.id));
  const lines = o.lines.map((l) => `  ${l.name}  ${l.qty} x ${fmt(l.price)} = ${fmt(l.price * l.qty)}`).join('\n');
  const cats = Object.entries(b.byCategory).map(([k, v]) => `  Subtotal (${k})  ${fmt(v)}`).join('\n');
  out.textContent = `Bill for table ${tableNo} (order ${o.id.slice(0, 8)})\n---\n${lines}\n---\n${cats}\n  Subtotal  ${fmt(b.subtotal)}\n  Discount -${fmt(b.discount)}\n  Tax  ${fmt(b.tax)}\n  Service  ${fmt(b.service)}\n  TOTAL  ${fmt(b.grand)}`;
  return o;
}
async function renderSales(dateStr) {
  const s = await get('/api/sales?date=' + encodeURIComponent(dateStr || ''));
  if (!s.paidOrders) { $('salesOut').textContent = 'No paid orders for this date.'; return; }
  $('salesOut').textContent = `Paid orders: ${s.paidOrders}\nRevenue: $${fmt(s.revenue)}\n`
    + Object.entries(s.byCategory).map(([k, v]) => `  ${k}: $${fmt(v)}`).join('\n')
    + `\nTop items:\n` + s.topItems.map((t) => `  ${t.name} x${t.qty}`).join('\n');
}
function menuGroups(filter, removable) {
  return MENU.categories
    .filter((c) => filter === 'all' || c.id === filter)
    .map((c) => {
      const items = MENU.items.filter((i) => i.categoryId === c.id);
      return `<div class="menu-cat"><h4>${esc(c.name)}</h4>`
        + (items.map((i) => `<div class="menu-item"><span>${esc(i.name)} — $${fmt(i.price)}</span>`
          + (removable ? `<button class="btn btn-plain btn-sm" data-delitem="${i.id}">Remove</button>` : '') + '</div>').join('')
          || '<p class="hint">No items.</p>') + '</div>';
    }).join('') || '<p class="hint">No menu yet.</p>';
}
function renderMenu() {
  const sel = $('menuFilter');
  const prev = sel.value;
  sel.innerHTML = '<option value="all">All</option>' + MENU.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
  $('menuList').innerHTML = menuGroups(sel.value || 'all', true);
  $('menuList').querySelectorAll('[data-delitem]').forEach((b) => b.onclick = () => mutate(() => del('/api/menu/items?id=' + encodeURIComponent(b.dataset.delitem))));
  $('newItemCat').innerHTML = MENU.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
}
function renderCustMenu() {
  const sel = $('custMenuFilter');
  const prev = sel.value;
  sel.innerHTML = '<option value="all">All</option>' + MENU.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
  $('custMenuList').innerHTML = menuGroups(sel.value || 'all', false);
}
async function renderMyBookings(phone) {
  const list = $('myBookings');
  if (!phone) { list.innerHTML = '<li class="hint">Look up your bookings by phone number.</li>'; return; }
  const rows = await get('/api/reservations?phone=' + encodeURIComponent(phone));
  list.innerHTML = rows.map((r) => {
    const cancellable = r.status === 'PENDING' || r.status === 'CONFIRMED' || r.status === 'ARRIVED';
    return `<li><b>Ref ${esc(r.ref)}</b> <span class="tag">${esc(r.status.replace('_', ' '))}</span><br/>`
      + `Party of ${r.partySize} on ${esc(r.dateTime.replace('T', ' ').slice(0, 16))}<br/>`
      + `<span class="meta">Booked as ${esc(r.guestName)}</span>`
      + (cancellable ? ` <button class="btn btn-plain btn-sm" data-cancelmine="${r.id}">Cancel</button>` : '');
  }).join('') || '<li class="hint">No bookings under that phone number.</li>';
  list.querySelectorAll('[data-cancelmine]').forEach((b) => b.onclick = () => mutate(async () => {
    await post('/api/reservations/cancel', { id: b.dataset.cancelmine });
    await renderMyBookings(phone);
  }));
}
async function renderAll() {
  await refreshCaches();
  renderTables(); renderResTables(); renderOrderSelects(); renderMenu(); renderCustMenu();
  await renderOrder();
  await renderReservations($('resDate').value);
  if (lastLookupPhone) await renderMyBookings(lastLookupPhone);
}

async function mutate(fn) {
  try { await fn(); await renderAll(); showError(null); return true; }
  catch (e) { showError(e.message); return false; }
}
function setStaffTable(no) {
  staffTableNo = no;
  for (const id of ['orderTable', 'billTable']) {
    const sel = $(id);
    if (no != null && [...sel.options].some((o) => Number(o.value) === no)) sel.value = String(no);
  }
  renderOrder().catch((e) => showError(e.message));
}

/* ---------- wiring ---------- */
const STAFF_SECTIONS = ['tables', 'reservations', 'orders', 'billing', 'menu'];
let lastLookupPhone = '';
function setSection(name) {
  if (!STAFF_SECTIONS.includes(name)) name = 'tables';
  $('sectionSel').value = name;
  for (const s of STAFF_SECTIONS) $('tab-' + s).hidden = s !== name;
}
function setRole(role) {
  const customer = role !== 'staff';
  $('roleSel').value = customer ? 'customer' : 'staff';
  $('staffNav').hidden = customer;
  $('tab-book').hidden = !customer;
  if (customer) {
    for (const s of STAFF_SECTIONS) $('tab-' + s).hidden = true;
  } else {
    setSection($('sectionSel').value);
  }
  showError(null);
}
document.addEventListener('DOMContentLoaded', () => {
  const ready = async () => {
    try {
      await get('/api/health');
    } catch (e) {
      showError(e.message);
      return;
    }
    $('roleSel').onchange = () => setRole($('roleSel').value);
    $('sectionSel').onchange = () => { setSection($('sectionSel').value); showError(null); };
    const pad = (n) => String(n).padStart(2, '0');
    const now = new Date();
    const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
    $('resDate').value = today; $('salesDate').value = today;
    $('resWhen').value = `${today}T19:00`;
    $('custWhen').value = `${today}T19:00`;

    $('tableActionSel').onchange = updateTableStatusLine;
    $('seatBtn').onclick = () => {
      const no = selectedTableNo('tableActionSel');
      mutate(() => post('/api/tables/seat', { number: no })).then((ok) => {
        if (ok) { setStaffTable(no); setSection('orders'); }
      });
    };
    $('releaseBtn').onclick = () => mutate(() => post('/api/tables/release', { number: selectedTableNo('tableActionSel') }));
    $('removeTableBtn').onclick = () => mutate(() => del('/api/tables?number=' + selectedTableNo('tableActionSel')));
    $('addTableBtn').onclick = () => mutate(() => post('/api/tables', { number: Number($('newTableNo').value), capacity: Number($('newTableCap').value) }));

    $('checkBtn').onclick = async () => {
      try {
        const when = $('resWhen').value;
        const party = Number($('resParty').value);
        if (!when) throw new Error('Pick a valid date and time.');
        const avail = await get('/api/availability?dateTime=' + encodeURIComponent(when) + '&partySize=' + party);
        $('availList').textContent = avail.length ? 'Available (best fit first): ' + avail.map((t) => `Table ${t.number} (seats ${t.capacity})`).join(', ') : 'Nothing available for that time/party.';
        showError(null);
      } catch (e) { showError(e.message); }
    };
    $('bookBtn').onclick = () => mutate(() => post('/api/reservations', {
      guestName: $('resName').value, phone: $('resPhone').value, partySize: Number($('resParty').value),
      dateTime: $('resWhen').value,
      ...( $('resTable').value ? { tableNumber: Number($('resTable').value) } : {}),
    }).then(async (r) => {
      await post('/api/reservations/confirm', { id: r.id });
      $('availList').textContent = `Booked table ${r.tableNumber} for ${r.guestName} — ref ${r.ref}.`;
    }));
    $('resDate').onchange = () => renderReservations($('resDate').value).catch((e) => showError(e.message));
    $('resSearch').oninput = () => renderReservations($('resDate').value).catch((e) => showError(e.message));

    $('openOrderBtn').onclick = () => mutate(async () => {
      const o = await post('/api/orders/open', { tableNumber: Number($('orderTable').value) });
      setStaffTable(o.tableNumber);
    });
    $('orderTable').onchange = () => { setStaffTable(Number($('orderTable').value)); showError(null); };
    $('billTable').onchange = () => { setStaffTable(Number($('billTable').value)); showError(null); };
    $('orderCat').onchange = renderOrderItems;
    $('addItemBtn').onclick = () => mutate(async () => {
      const tableNo = Number($('orderTable').value);
      const o = await post('/api/orders/open', { tableNumber: tableNo });
      setStaffTable(o.tableNumber);
      await post('/api/orders/lines', { orderId: o.id, itemId: $('orderItem').value, qty: Number($('orderQty').value), note: $('orderNote').value });
      $('orderNote').value = '';
    });
    $('billFromOrderBtn').onclick = () => {
      setStaffTable(Number($('orderTable').value));
      setSection('billing');
      renderBill().catch((e) => showError(e.message));
    };

    $('billBtn').onclick = () => renderBill().catch((e) => showError(e.message));
    $('splitBtn').onclick = async () => {
      try {
        const o = await renderBill();
        if (!o) return;
        const s = await post('/api/bill/split', { orderId: o.id, people: Number($('splitN').value) });
        $('splitOut').textContent = 'Each pays: ' + s.shares.map((x) => '$' + fmt(x)).join(' · ');
        showError(null);
      } catch (e) { showError(e.message); }
    };
    $('payBtn').onclick = () => mutate(() => post('/api/bill/pay', { tableNumber: Number($('billTable').value) }));
    $('salesDate').onchange = () => renderSales($('salesDate').value).catch((e) => showError(e.message));

    $('addCatBtn').onclick = () => mutate(() => post('/api/menu/categories', { name: $('newCat').value.trim() }).then(() => { $('newCat').value = ''; }));
    $('addItemMenuBtn').onclick = () => mutate(() => post('/api/menu/items', {
      category: $('newItemCat').value, name: $('newItemName').value.trim(), price: Number($('newItemPrice').value),
    }).then(() => { $('newItemName').value = ''; }));

    $('menuFilter').onchange = renderMenu;
    $('custMenuFilter').onchange = renderCustMenu;

    $('custCheck').onclick = async () => {
      try {
        const when = $('custWhen').value;
        const party = Number($('custParty').value);
        if (!when) throw new Error('Pick a valid date and time.');
        if (!Number.isInteger(party) || party <= 0) throw new Error('Party size must be positive.');
        const avail = await get('/api/availability?dateTime=' + encodeURIComponent(when) + '&partySize=' + party);
        $('custAvail').textContent = avail.length
          ? 'Good news — we can seat a party of ' + party + ' at that time. Confirm to book.'
          : 'Sorry, nothing free for that time and party size. Try another time.';
        showError(null);
      } catch (e) { showError(e.message); }
    };
    $('custBook').onclick = () => mutate(() => post('/api/reservations', {
      guestName: $('custName').value, phone: $('custPhone').value, partySize: Number($('custParty').value),
      dateTime: $('custWhen').value,
    }).then(async (r) => {
      $('custConfirm').hidden = false;
      $('custConfirmRef').textContent = r.ref;
      $('custConfirmDetail').textContent = `Party of ${r.partySize} on ${r.dateTime.replace('T', ' ').slice(0, 16)} for ${r.guestName} — pending confirmation. Quote this reference on arrival.`;
      $('custAvail').textContent = '';
      lastLookupPhone = r.phone;
      $('lookupPhone').value = r.phone;
      await renderMyBookings(r.phone);
    }));
    $('lookupBtn').onclick = async () => {
      const phone = $('lookupPhone').value.trim();
      if (!phone) { showError('Enter the phone number used for the booking.'); return; }
      showError(null);
      lastLookupPhone = phone;
      try { await renderMyBookings(phone); } catch (e) { showError(e.message); }
    };

    setRole('customer');
    await renderAll();
    renderSales($('salesDate').value).catch(() => {});
  };
  ready().catch((e) => showError(e.message));
});
