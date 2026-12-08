/* Static port of the Java service layer (Stream D web UI).
 * Service functions mirror DefaultBillingService / DefaultReservationService /
 * DefaultTableService. Rendering code only calls these services — no business
 * logic lives in the DOM handlers beyond input parsing.
 */
'use strict';

const STORE_KEY = 'restaurant-web-v1';
const SLOT_MINUTES = 90;
const DRINK_DISCOUNT = 0.20; // CategoryDiscountRule("Drinks", 0.20)
const TAX_RATE = 0.10;       // PercentageTaxPolicy(0.10)
const SERVICE_FLAT = 2.00;   // FlatServiceCharge(2.00)

/* ---------- helpers ---------- */
const uid = () => (crypto.randomUUID ? crypto.randomUUID() : String(Date.now()) + Math.random().toString(16).slice(2));
const round2 = (n) => Math.round((Number(n) + Number.EPSILON) * 100) / 100;
const fmt = (n) => round2(n).toFixed(2);
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
function showError(msg) {
  const el = document.getElementById('error');
  if (!msg) { el.hidden = true; el.textContent = ''; return; }
  el.hidden = false; el.textContent = msg;
}

/* ---------- store (replaces file repositories) ---------- */
let db = null;
function save() { localStorage.setItem(STORE_KEY, JSON.stringify(db)); }
function load() {
  try {
    const raw = localStorage.getItem(STORE_KEY);
    if (raw) { db = JSON.parse(raw); migrateStore(); save(); return; }
  } catch { /* corrupt -> reseed below */ }
  db = seedData();
  save();
}
// Bookings made before statuses existed were accepted bookings.
function migrateStore() {
  db.reservations = db.reservations || [];
  for (const r of db.reservations) {
    if (!r.status) r.status = 'CONFIRMED';
  }
  db.orders = db.orders || [];
}
function seedData() {
  const categories = ['Starters', 'Mains', 'Drinks', 'Desserts'].map((name) => ({ id: uid(), name }));
  const catId = (n) => categories.find((c) => c.name === n).id;
  const items = [
    ['Garlic Bread', 4.50, 'Starters'], ['Soup of the Day', 5.50, 'Starters'], ['Chicken Wings', 7.50, 'Starters'],
    ['Grilled Chicken', 12.50, 'Mains'], ['Beef Burger', 13.50, 'Mains'],
    ['Orange Juice', 3.50, 'Drinks'], ['Iced Tea', 3.00, 'Drinks'], ['Mineral Water', 2.50, 'Drinks'],
    ['Chocolate Cake', 6.00, 'Desserts'], ['Fruit Salad', 5.00, 'Desserts'],
  ].map(([name, price, cat]) => ({ id: uid(), name, price, categoryId: catId(cat) }));
  const tables = [];
  for (let n = 1; n <= 10; n++) tables.push({ number: n, capacity: n <= 4 ? 2 : n <= 8 ? 4 : 6, status: 'AVAILABLE' });
  return { categories, items, tables, reservations: [], orders: [] };
}

/* ---------- lookups ---------- */
const catById = (id) => db.categories.find((c) => c.id === id);
const itemById = (id) => db.items.find((i) => i.id === id);
const tableByNo = (no) => db.tables.find((t) => t.number === no);
const activeOrderFor = (tableNo) => db.orders.find((o) => o.tableNumber === tableNo && o.status !== 'PAID');

/* ---------- billing (mirrors DefaultBillingService) ---------- */
function generateBill(order) {
  const byCategory = {};
  let subtotal = 0;
  for (const l of order.lines) {
    const t = round2(l.price * l.qty);
    subtotal = round2(subtotal + t);
    byCategory[l.category] = round2((byCategory[l.category] || 0) + t);
  }
  let drinkBase = 0;
  for (const l of order.lines) {
    if (l.category.toLowerCase() === 'drinks') drinkBase = round2(drinkBase + round2(l.price * l.qty));
  }
  let discount = round2(drinkBase * DRINK_DISCOUNT);
  if (discount > subtotal) discount = subtotal;
  const taxable = round2(subtotal - discount);
  let tax = 0, service = 0;
  if (taxable > 0) { tax = round2(taxable * TAX_RATE); service = round2(SERVICE_FLAT); }
  const grand = round2(taxable + tax + service);
  return { byCategory, subtotal, discount, tax, service, grand };
}
function splitBill(grand, people) {
  if (!Number.isInteger(people) || people <= 0) throw new Error('Split count must be a positive integer.');
  const totalCents = Math.round(round2(grand) * 100);
  const each = Math.floor(totalCents / people), rem = totalCents % people;
  return Array.from({ length: people }, (_, i) => ((each + (i < rem ? 1 : 0)) / 100).toFixed(2));
}

/* ---------- reservations (90-min slots, mirrors Java) ---------- */
// Reservation status is separate from table status: a booking does not occupy
// a table until the party is seated. Staff approval: bookings made by customers
// enter PENDING; staff confirms or declines them. Desk bookings made by staff
// enter CONFIRMED directly.
const RES_STATUSES = ['PENDING', 'CONFIRMED', 'ARRIVED', 'SEATED', 'COMPLETED', 'CANCELLED', 'NO_SHOW'];
const isActiveRes = (r) => r.status === 'PENDING' || r.status === 'CONFIRMED' || r.status === 'ARRIVED' || r.status === 'SEATED';
const refOf = (r) => r.id.slice(0, 8).toUpperCase();
const overlaps = (aMs, bMs) => {
  const slot = SLOT_MINUTES * 60 * 1000;
  return aMs < bMs + slot && bMs < aMs + slot;
};
function requireRes(id) {
  const r = db.reservations.find((x) => x.id === id);
  if (!r) throw new Error('Reservation does not exist.');
  return r;
}
function activeForTable(no, skipId) {
  return db.reservations.filter((r) => r.tableNumber === no && isActiveRes(r) && r.id !== skipId);
}
function freeTableIfIdle(no) {
  const t = tableByNo(no);
  if (t && t.status === 'RESERVED' && !activeForTable(no).length) t.status = 'AVAILABLE';
}
function availableTables(dateMs, party) {
  return db.tables
    .filter((t) => t.status !== 'OCCUPIED' && t.capacity >= party)
    .filter((t) => !activeForTable(t.number).some((r) => overlaps(new Date(r.dateTime).getTime(), dateMs)))
    .sort((a, b) => a.capacity - b.capacity || a.number - b.number);
}
function reserve(guestName, phone, partySize, dateMs, tableNo, confirmed) {
  guestName = guestName.trim(); phone = phone.trim();
  if (!guestName) throw new Error('Guest name must not be blank.');
  if (!phone) throw new Error('Phone must not be blank.');
  if (!Number.isInteger(partySize) || partySize <= 0) throw new Error('Party size must be positive.');
  if (!Number.isFinite(dateMs) || dateMs <= Date.now()) throw new Error('Reservation date and time must be in the future.');
  let table = tableNo ? tableByNo(tableNo) : availableTables(dateMs, partySize)[0];
  if (!table) throw new Error(tableNo ? `Table ${tableNo} does not exist.` : 'No table fits that party size and time.');
  if (table.capacity < partySize) throw new Error(`Table ${table.number} cannot fit party of ${partySize}.`);
  if (table.status === 'OCCUPIED') throw new Error(`Table ${table.number} is occupied.`);
  if (activeForTable(table.number).some((r) => overlaps(new Date(r.dateTime).getTime(), dateMs))) {
    throw new Error(`Table ${table.number} is already reserved during that time slot.`);
  }
  const res = { id: uid(), guestName, phone, partySize, dateTime: new Date(dateMs).toISOString(), tableNumber: table.number, status: confirmed ? 'CONFIRMED' : 'PENDING' };
  db.reservations.push(res);
  if (table.status === 'AVAILABLE') table.status = 'RESERVED';
  return res;
}
function cancelReservation(id) {
  const r = requireRes(id);
  if (r.status === 'SEATED' || r.status === 'COMPLETED') throw new Error('That visit has already started; close it through billing.');
  if (r.status === 'CANCELLED' || r.status === 'NO_SHOW') throw new Error('That booking is already closed.');
  r.status = 'CANCELLED';
  freeTableIfIdle(r.tableNumber);
}
function confirmReservation(id) {
  const r = requireRes(id);
  if (r.status !== 'PENDING') throw new Error('Only pending bookings can be confirmed.');
  r.status = 'CONFIRMED';
}
function markArrived(id) {
  const r = requireRes(id);
  if (r.status !== 'CONFIRMED') throw new Error('Only confirmed bookings can be marked arrived.');
  r.status = 'ARRIVED';
}
function markNoShow(id) {
  const r = requireRes(id);
  if (r.status !== 'CONFIRMED' && r.status !== 'ARRIVED') throw new Error('Only upcoming bookings can be marked no-show.');
  r.status = 'NO_SHOW';
  freeTableIfIdle(r.tableNumber);
}
// Seats the booking's party: table becomes OCCUPIED, booking becomes SEATED,
// and a table order is opened so staff can enter the selections.
function seatReservation(id) {
  const r = requireRes(id);
  if (r.status !== 'CONFIRMED' && r.status !== 'ARRIVED') throw new Error('Only upcoming bookings can be seated.');
  const t = tableByNo(r.tableNumber);
  if (!t) throw new Error(`Table ${r.tableNumber} does not exist.`);
  if (t.status !== 'OCCUPIED') t.status = 'OCCUPIED';
  r.status = 'SEATED';
  return openOrder(t.number);
}
function completeVisit(tableNo) {
  for (const r of db.reservations) {
    if (r.tableNumber === tableNo && r.status === 'SEATED') r.status = 'COMPLETED';
  }
}

/* ---------- tables (mirrors DefaultTableService) ---------- */
function seat(tableNo) {
  const t = tableByNo(tableNo);
  if (!t) throw new Error(`Table ${tableNo} does not exist.`);
  if (t.status === 'OCCUPIED') throw new Error(`Table ${tableNo} is already occupied.`);
  t.status = 'OCCUPIED';
}
function release(tableNo) {
  const t = tableByNo(tableNo);
  if (!t) throw new Error(`Table ${tableNo} does not exist.`);
  if (t.status !== 'OCCUPIED') throw new Error(`Table ${tableNo} is not occupied.`);
  t.status = 'AVAILABLE';
  if (db.reservations.some((r) => isActiveRes(r) && r.tableNumber === tableNo && new Date(r.dateTime).getTime() > Date.now())) t.status = 'RESERVED';
}
function addTable(no, cap) {
  if (!Number.isInteger(no) || no <= 0 || !Number.isInteger(cap) || cap <= 0) throw new Error('Table number and capacity must be positive.');
  if (tableByNo(no)) throw new Error(`Table ${no} already exists.`);
  db.tables.push({ number: no, capacity: cap, status: 'AVAILABLE' });
}
function removeTable(no) {
  const t = tableByNo(no);
  if (!t) throw new Error(`Table ${no} does not exist.`);
  if (t.status !== 'AVAILABLE' || db.reservations.some((r) => isActiveRes(r) && r.tableNumber === no)) {
    throw new Error(`Cannot remove table ${no} while it is in use or reserved.`);
  }
  db.tables = db.tables.filter((x) => x.number !== no);
}

/* ---------- orders ---------- */
function openOrder(tableNo) {
  const t = tableByNo(tableNo);
  if (!t) throw new Error(`Table ${tableNo} does not exist.`);
  if (t.status !== 'OCCUPIED') throw new Error(`Seat table ${tableNo} first (it is ${t.status}).`);
  let order = activeOrderFor(tableNo);
  if (!order) {
    order = { id: uid(), tableNumber: tableNo, status: 'OPEN', createdAt: new Date().toISOString(), lines: [] };
    db.orders.push(order);
  }
  return order;
}
function addToOrder(order, itemId, qty, note) {
  const item = itemById(itemId);
  if (!item) throw new Error('Menu item does not exist.');
  if (!Number.isInteger(qty) || qty <= 0) throw new Error('Quantity must be positive.');
  const existing = order.lines.find((l) => l.itemId === itemId && (l.note || '') === (note || '').trim());
  if (existing) { existing.qty += qty; return; }
  order.lines.push({ id: uid(), itemId, name: item.name, price: item.price, category: catById(item.categoryId)?.name || '?', qty, note: (note || '').trim() });
}
function markPaid(order) { order.status = 'PAID'; }

/* ---------- rendering ---------- */
const $ = (id) => document.getElementById(id);
let currentOrderId = null;
let staffTableNo = null; // shared staff context: orders + billing follow this table
const currentOrder = () => db.orders.find((o) => o.id === currentOrderId) || null;

function selectedTableNo(id) {
  const v = $(id).value;
  return v ? Number(v) : null;
}
function updateTableStatusLine() {
  const no = selectedTableNo('tableActionSel');
  const t = no ? tableByNo(no) : null;
  $('tableStatusLine').textContent = t ? `Seats ${t.capacity}, currently ${t.status}.` : '';
}
function renderTables() {
  const rows = [...db.tables].sort((a, b) => a.number - b.number);
  const sel = $('tableActionSel');
  const prev = sel.value;
  sel.innerHTML = rows.map((t) => `<option value="${t.number}">Table ${t.number} — seats ${t.capacity} — ${t.status}</option>`).join('')
    || '<option value="">No tables</option>';
  if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
  updateTableStatusLine();
  $('tablesTable').innerHTML = '<thead><tr><th>Table</th><th>Seats</th><th>Status</th></tr></thead><tbody>'
    + rows.map((t) => `<tr><td>${t.number}</td><td>${t.capacity}</td><td>${t.status}</td></tr>`).join('')
    + '</tbody>';
}
function renderResTables() {
  const sel = $('resTable');
  const prev = sel.value;
  sel.innerHTML = '<option value="">Auto (best fit)</option>' + [...db.tables].sort((a, b) => a.number - b.number)
    .map((t) => `<option value="${t.number}">Table ${t.number} (seats ${t.capacity}, ${t.status})</option>`).join('');
  if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
}
function statusTag(s) {
  return `<span class="tag">${s.replace('_', ' ')}</span>`;
}
function renderReservations(dateStr) {
  const q = ($('resSearch').value || '').trim().toLowerCase();
  const list = $('resList');
  const rows = db.reservations
    .filter((r) => !dateStr || r.dateTime.slice(0, 10) === dateStr)
    .filter((r) => !q || r.guestName.toLowerCase().includes(q) || refOf(r).toLowerCase().includes(q) || r.phone.includes(q))
    .sort((a, b) => a.dateTime.localeCompare(b.dateTime));
  list.innerHTML = rows.map((r) => {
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
    return `<li><b>${esc(r.guestName)}</b> ${statusTag(r.status)} <span class="ref">${refOf(r)}</span><br/>`
      + `party of ${r.partySize} · table ${r.tableNumber} · ${esc(r.dateTime.replace('T', ' ').slice(0, 16))}<br/>`
      + `<span class="meta">${esc(r.phone)}</span>`
      + (btns.length ? `<div class="row">${btns.join('')}</div>` : '')
      + `</li>`;
  }).join('') || '<li class="hint">No bookings match.</li>';
  const bind = (attr, fn) => list.querySelectorAll(`[${attr}]`).forEach((b) => b.onclick = () => mutate(() => fn(b.getAttribute(attr))));
  bind('data-cancel', cancelReservation);
  bind('data-confirm', confirmReservation);
  bind('data-arrived', markArrived);
  bind('data-noshow', markNoShow);
  bind('data-seatres', (id) => {
    const no = requireRes(id).tableNumber;
    if (mutate(() => seatReservation(id))) { setStaffTable(no); setSection('orders'); }
  });
}
function renderOrderSelects() {
  const tables = [...db.tables].sort((a, b) => a.number - b.number);
  for (const id of ['orderTable', 'billTable']) {
    const sel = $(id);
    const prev = staffTableNo != null ? String(staffTableNo) : sel.value;
    sel.innerHTML = tables.map((t) => `<option value="${t.number}">Table ${t.number} (${t.status})</option>`).join('');
    if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
  }
  const ocPrev = $('orderCat').value;
  $('orderCat').innerHTML = db.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  if ([...$('orderCat').options].some((o) => o.value === ocPrev)) $('orderCat').value = ocPrev;
  renderOrderItems();
}
function renderOrderItems() {
  const catId = $('orderCat').value;
  $('orderItem').innerHTML = db.items.filter((i) => i.categoryId === catId)
    .map((i) => `<option value="${i.id}">${esc(i.name)} — $${fmt(i.price)}</option>`).join('')
    || '<option value="">(no items)</option>';
}
function renderOrder() {
  const o = currentOrder();
  const ul = $('orderLines');
  if (!o || !o.lines.length) { ul.innerHTML = '<li class="hint">No lines yet.</li>'; $('orderTotal').textContent = ''; return; }
  ul.innerHTML = o.lines.map((l) => `<li><b>${esc(l.name)}</b> <span class="meta">[${esc(l.category)}] $${fmt(l.price)}${l.note ? ` · “${esc(l.note)}”` : ''}</span><br/>
    qty <input type="number" min="1" value="${l.qty}" data-qty="${l.id}" style="width:64px" />
    <button class="btn btn-plain btn-sm" data-rm="${l.id}">Remove</button></li>`).join('');
  const b = generateBill(o);
  $('orderTotal').textContent = `Subtotal $${fmt(b.subtotal)} · Discount -$${fmt(b.discount)} · Total $${fmt(b.grand)} (${o.status})`;
  ul.querySelectorAll('[data-rm]').forEach((btn) => btn.onclick = () => mutate(() => {
    o.lines = o.lines.filter((l) => l.id !== btn.dataset.rm);
  }));
  ul.querySelectorAll('[data-qty]').forEach((inp) => inp.onchange = () => mutate(() => {
    const line = o.lines.find((l) => l.id === inp.dataset.qty);
    const q = Number(inp.value);
    if (!Number.isInteger(q) || q <= 0) throw new Error('Quantity must be positive.');
    line.qty = q;
  }));
}
function renderBill() {
  const tableNo = Number($('billTable').value);
  const o = activeOrderFor(tableNo);
  const out = $('billOut');
  $('splitOut').textContent = '';
  if (!o || !o.lines.length) { out.textContent = `No open order for table ${tableNo}.`; return null; }
  const b = generateBill(o);
  const lines = o.lines.map((l) => `  ${l.name}  ${l.qty} x ${fmt(l.price)} = ${fmt(l.price * l.qty)}`).join('\n');
  const cats = Object.entries(b.byCategory).map(([k, v]) => `  Subtotal (${k})  ${fmt(v)}`).join('\n');
  out.textContent = `Bill for table ${tableNo} (order ${o.id.slice(0, 8)})\n---\n${lines}\n---\n${cats}\n  Subtotal  ${fmt(b.subtotal)}\n  Discount -${fmt(b.discount)}\n  Tax  ${fmt(b.tax)}\n  Service  ${fmt(b.service)}\n  TOTAL  ${fmt(b.grand)}`;
  return o;
}
function renderSales(dateStr) {
  const paid = db.orders.filter((o) => o.status === 'PAID' && (!dateStr || o.createdAt.slice(0, 10) === dateStr));
  if (!paid.length) { $('salesOut').textContent = 'No paid orders for this date.'; return; }
  let grand = 0; const perCat = {}; const top = {};
  for (const o of paid) {
    const b = generateBill(o);
    grand = round2(grand + b.grand);
    for (const l of o.lines) {
      perCat[l.category] = round2((perCat[l.category] || 0) + round2(l.price * l.qty));
      top[l.name] = (top[l.name] || 0) + l.qty;
    }
  }
  const top3 = Object.entries(top).sort((a, b) => b[1] - a[1]).slice(0, 3).map(([k, v]) => `  ${k} x${v}`).join('\n');
  $('salesOut').textContent = `Paid orders: ${paid.length}\nRevenue: $${fmt(grand)}\n${Object.entries(perCat).map(([k, v]) => `  ${k}: $${fmt(v)}`).join('\n')}\nTop items:\n${top3}`;
}
function fillCategoryFilter(selId, preserve) {
  const sel = $(selId);
  const prev = preserve ? sel.value : 'all';
  sel.innerHTML = '<option value="all">All</option>' + db.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  if ([...sel.options].some((o) => o.value === prev)) sel.value = prev;
}
function itemRow(i, removable) {
  return `<div class="menu-item"><span>${esc(i.name)} — $${fmt(i.price)}</span>`
    + (removable ? `<button class="btn btn-plain btn-sm" data-delitem="${i.id}">Remove</button>` : '')
    + '</div>';
}
function menuGroups(filter, removable) {
  return db.categories
    .filter((c) => filter === 'all' || c.id === filter)
    .map((c) => {
      const items = db.items.filter((i) => i.categoryId === c.id);
      return `<div class="menu-cat"><h4>${esc(c.name)}</h4>`
        + (items.map((i) => itemRow(i, removable)).join('') || '<p class="hint">No items.</p>') + '</div>';
    }).join('') || '<p class="hint">No menu yet.</p>';
}
function renderMenu() {
  fillCategoryFilter('menuFilter', true);
  $('menuList').innerHTML = menuGroups($('menuFilter').value || 'all', true);
  $('menuList').querySelectorAll('[data-delitem]').forEach((b) => b.onclick = () => mutate(() => {
    db.items = db.items.filter((i) => i.id !== b.dataset.delitem);
  }));
  const nicPrev = $('newItemCat').value;
  $('newItemCat').innerHTML = db.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  if ([...$('newItemCat').options].some((o) => o.value === nicPrev)) $('newItemCat').value = nicPrev;
}
function renderCustMenu() {
  fillCategoryFilter('custMenuFilter', true);
  $('custMenuList').innerHTML = menuGroups($('custMenuFilter').value || 'all', false);
}
function renderMyBookings(phone) {
  const list = $('myBookings');
  const rows = db.reservations
    .filter((r) => r.phone === phone)
    .sort((a, b) => a.dateTime.localeCompare(b.dateTime));
  list.innerHTML = rows.map((r) => {
    const cancellable = r.status === 'PENDING' || r.status === 'CONFIRMED' || r.status === 'ARRIVED';
    return `<li><b>Ref ${refOf(r)}</b> ${statusTag(r.status)}<br/>`
      + `Party of ${r.partySize} on ${esc(r.dateTime.replace('T', ' ').slice(0, 16))}<br/>`
      + `<span class="meta">Booked as ${esc(r.guestName)}</span>`
      + (cancellable ? ` <button class="btn btn-plain btn-sm" data-cancelmine="${r.id}">Cancel</button>` : '');
  }).join('') || '<li class="hint">No bookings under that phone number.</li>';
  list.querySelectorAll('[data-cancelmine]').forEach((b) => b.onclick = () => mutate(() => {
    cancelReservation(b.dataset.cancelmine);
    renderMyBookings(phone);
  }));
}
function renderAll() {
  renderTables(); renderResTables(); renderOrderSelects(); renderOrder(); renderMenu(); renderCustMenu();
  renderReservations($('resDate').value);
}

function mutate(fn) {
  try { fn(); save(); showError(null); renderAll(); return true; }
  catch (e) { showError(e.message); return false; }
}
// One staff table context: orders and billing follow the same table, so staff
// never reselect it when moving between sections.
function setStaffTable(no) {
  staffTableNo = no;
  for (const id of ['orderTable', 'billTable']) {
    const sel = $(id);
    if (no != null && [...sel.options].some((o) => Number(o.value) === no)) sel.value = String(no);
  }
  const o = no != null ? activeOrderFor(no) : null;
  currentOrderId = o ? o.id : null;
  renderOrder();
}

/* ---------- wiring ---------- */
const STAFF_SECTIONS = ['tables', 'reservations', 'orders', 'billing', 'menu'];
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
  load();
  $('roleSel').onchange = () => setRole($('roleSel').value);
  $('sectionSel').onchange = () => { setSection($('sectionSel').value); showError(null); };
  const pad = (n) => String(n).padStart(2, '0');
  const now = new Date();
  const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
  $('resDate').value = today; $('salesDate').value = today;
  $('resWhen').value = `${today}T19:00`;
  $('custWhen').value = `${today}T19:00`;

  // Staff: tables (single selected table, actions apply to it).
  $('tableActionSel').onchange = updateTableStatusLine;
  $('seatBtn').onclick = () => {
    const no = selectedTableNo('tableActionSel');
    if (mutate(() => seat(no))) { setStaffTable(no); setSection('orders'); }
  };
  $('releaseBtn').onclick = () => mutate(() => release(selectedTableNo('tableActionSel')));
  $('removeTableBtn').onclick = () => mutate(() => removeTable(selectedTableNo('tableActionSel')));
  $('addTableBtn').onclick = () => mutate(() => addTable(Number($('newTableNo').value), Number($('newTableCap').value)));
  $('checkBtn').onclick = () => {
    try {
      const dateMs = new Date($('resWhen').value).getTime();
      const party = Number($('resParty').value);
      if (!Number.isFinite(dateMs)) throw new Error('Pick a valid date and time.');
      const avail = availableTables(dateMs, party);
      $('availList').textContent = avail.length ? 'Available (best fit first): ' + avail.map((t) => `Table ${t.number} (seats ${t.capacity})`).join(', ') : 'Nothing available for that time/party.';
      showError(null);
    } catch (e) { showError(e.message); }
  };
  $('bookBtn').onclick = () => mutate(() => {
    const r = reserve($('resName').value, $('resPhone').value, Number($('resParty').value), new Date($('resWhen').value).getTime(), $('resTable').value ? Number($('resTable').value) : null, true);
    $('availList').textContent = `Booked table ${r.tableNumber} for ${r.guestName} — ref ${refOf(r)} (${r.status}).`;
  });
  $('resDate').onchange = () => renderReservations($('resDate').value);
  $('resSearch').oninput = () => renderReservations($('resDate').value);

  $('openOrderBtn').onclick = () => mutate(() => {
    const o = openOrder(Number($('orderTable').value));
    currentOrderId = o.id;
    setStaffTable(o.tableNumber);
  });
  $('orderTable').onchange = () => { setStaffTable(Number($('orderTable').value)); showError(null); };
  $('billTable').onchange = () => { setStaffTable(Number($('billTable').value)); showError(null); };
  $('billFromOrderBtn').onclick = () => {
    setStaffTable(Number($('orderTable').value));
    setSection('billing');
    try { renderBill(); showError(null); } catch (e) { showError(e.message); }
  };
  $('orderCat').onchange = renderOrderItems;
  $('addItemBtn').onclick = () => mutate(() => {
    let o = currentOrder();
    if (!o) o = openOrder(Number($('orderTable').value));
    else if (o.tableNumber !== Number($('orderTable').value)) { o = openOrder(Number($('orderTable').value)); }
    currentOrderId = o.id;
    addToOrder(o, $('orderItem').value, Number($('orderQty').value), $('orderNote').value);
    $('orderNote').value = '';
  });

  $('billBtn').onclick = () => { try { renderBill(); showError(null); } catch (e) { showError(e.message); } };
  $('splitBtn').onclick = () => {
    try {
      const o = renderBill();
      if (!o) return;
      const shares = splitBill(generateBill(o).grand, Number($('splitN').value));
      $('splitOut').textContent = 'Each pays: ' + shares.map((s) => '$' + s).join(' · ');
      showError(null);
    } catch (e) { showError(e.message); }
  };
  $('payBtn').onclick = () => mutate(() => {
    const tableNo = Number($('billTable').value);
    const o = activeOrderFor(tableNo);
    if (!o || !o.lines.length) throw new Error('Nothing to pay for.');
    markPaid(o); completeVisit(tableNo); release(tableNo); currentOrderId = null;
  });
  $('salesDate').onchange = () => renderSales($('salesDate').value);
  renderSales($('salesDate').value);

  $('addCatBtn').onclick = () => mutate(() => {
    const name = $('newCat').value.trim();
    if (!name) throw new Error('Category name must not be blank.');
    if (db.categories.some((c) => c.name.toLowerCase() === name.toLowerCase())) throw new Error('Category already exists.');
    db.categories.push({ id: uid(), name }); $('newCat').value = '';
  });
  $('addItemMenuBtn').onclick = () => mutate(() => {
    const name = $('newItemName').value.trim();
    const price = Number($('newItemPrice').value);
    if (!name) throw new Error('Item name must not be blank.');
    if (db.items.some((i) => i.name.toLowerCase() === name.toLowerCase())) throw new Error('Item already exists.');
    if (!Number.isFinite(price) || price <= 0) throw new Error('Price must be positive.');
    db.items.push({ id: uid(), name, price: round2(price), categoryId: $('newItemCat').value });
    $('newItemName').value = '';
  });

  $('menuFilter').onchange = renderMenu;
  $('custMenuFilter').onchange = renderCustMenu;

  // Customer self-service booking (auto best-fit, no table numbers shown).
  $('custCheck').onclick = () => {
    try {
      const dateMs = new Date($('custWhen').value).getTime();
      const party = Number($('custParty').value);
      if (!Number.isFinite(dateMs)) throw new Error('Pick a valid date and time.');
      if (!Number.isInteger(party) || party <= 0) throw new Error('Party size must be positive.');
      const avail = availableTables(dateMs, party);
      $('custAvail').textContent = avail.length
        ? 'Good news — we can seat a party of ' + party + ' at that time. Confirm to book.'
        : 'Sorry, nothing free for that time and party size. Try another time.';
      showError(null);
    } catch (e) { showError(e.message); }
  };
  $('custBook').onclick = () => mutate(() => {
    const r = reserve($('custName').value, $('custPhone').value, Number($('custParty').value), new Date($('custWhen').value).getTime(), null, false);
    $('custConfirm').hidden = false;
    $('custConfirmRef').textContent = refOf(r);
    $('custConfirmDetail').textContent = `Party of ${r.partySize} on ${r.dateTime.replace('T', ' ').slice(0, 16)} for ${r.guestName}. The restaurant will confirm it shortly — quote this reference on arrival.`;
    $('custAvail').textContent = '';
    renderMyBookings(r.phone);
  });
  $('lookupBtn').onclick = () => {
    const phone = $('lookupPhone').value.trim();
    if (!phone) { showError('Enter the phone number used for the booking.'); return; }
    showError(null);
    renderMyBookings(phone);
  };

  $('resetBtn').onclick = () => {
    if (!confirm('Reset demo data to seed values?')) return;
    db = seedData(); currentOrderId = null; save(); showError(null); renderAll();
  };

  setRole('customer');
  renderAll();
});
