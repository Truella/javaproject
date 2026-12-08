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
    if (raw) { db = JSON.parse(raw); return; }
  } catch { /* corrupt -> reseed below */ }
  db = seedData();
  save();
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
const overlaps = (aMs, bMs) => {
  const slot = SLOT_MINUTES * 60 * 1000;
  return aMs < bMs + slot && bMs < aMs + slot;
};
function availableTables(dateMs, party) {
  return db.tables
    .filter((t) => t.status !== 'OCCUPIED' && t.capacity >= party)
    .filter((t) => !db.reservations.some((r) => r.tableNumber === t.number && overlaps(new Date(r.dateTime).getTime(), dateMs)))
    .sort((a, b) => a.capacity - b.capacity || a.number - b.number);
}
function reserve(guestName, phone, partySize, dateMs, tableNo) {
  guestName = guestName.trim(); phone = phone.trim();
  if (!guestName) throw new Error('Guest name must not be blank.');
  if (!phone) throw new Error('Phone must not be blank.');
  if (!Number.isInteger(partySize) || partySize <= 0) throw new Error('Party size must be positive.');
  if (!Number.isFinite(dateMs) || dateMs <= Date.now()) throw new Error('Reservation date and time must be in the future.');
  let table = tableNo ? tableByNo(tableNo) : availableTables(dateMs, partySize)[0];
  if (!table) throw new Error(tableNo ? `Table ${tableNo} does not exist.` : 'No table fits that party size and time.');
  if (table.capacity < partySize) throw new Error(`Table ${table.number} cannot fit party of ${partySize}.`);
  if (table.status === 'OCCUPIED') throw new Error(`Table ${table.number} is occupied.`);
  if (db.reservations.some((r) => r.tableNumber === table.number && overlaps(new Date(r.dateTime).getTime(), dateMs))) {
    throw new Error(`Table ${table.number} is already reserved during that time slot.`);
  }
  const res = { id: uid(), guestName, phone, partySize, dateTime: new Date(dateMs).toISOString(), tableNumber: table.number };
  db.reservations.push(res);
  if (table.status === 'AVAILABLE') table.status = 'RESERVED';
  return res;
}
function cancelReservation(id) {
  const i = db.reservations.findIndex((r) => r.id === id);
  if (i < 0) throw new Error('Reservation does not exist.');
  const [removed] = db.reservations.splice(i, 1);
  const t = tableByNo(removed.tableNumber);
  if (t && t.status === 'RESERVED' && !db.reservations.some((r) => r.tableNumber === t.number)) t.status = 'AVAILABLE';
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
  if (db.reservations.some((r) => r.tableNumber === tableNo && new Date(r.dateTime).getTime() > Date.now())) t.status = 'RESERVED';
}
function addTable(no, cap) {
  if (!Number.isInteger(no) || no <= 0 || !Number.isInteger(cap) || cap <= 0) throw new Error('Table number and capacity must be positive.');
  if (tableByNo(no)) throw new Error(`Table ${no} already exists.`);
  db.tables.push({ number: no, capacity: cap, status: 'AVAILABLE' });
}
function removeTable(no) {
  const t = tableByNo(no);
  if (!t) throw new Error(`Table ${no} does not exist.`);
  if (t.status !== 'AVAILABLE' || db.reservations.some((r) => r.tableNumber === no)) {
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
const currentOrder = () => db.orders.find((o) => o.id === currentOrderId) || null;

function renderTables() {
  const grid = $('floorGrid');
  grid.innerHTML = [...db.tables].sort((a, b) => a.number - b.number).map((t) => `
    <div class="table-card ${t.status}">
      <b>Table ${t.number}</b> <span class="meta">seats ${t.capacity}</span><br/>
      <span class="st">${t.status}</span>
      <div class="btns">
        ${t.status !== 'OCCUPIED' ? `<button class="btn btn-sm" data-seat="${t.number}">Seat</button>` : ''}
        ${t.status === 'OCCUPIED' ? `<button class="btn btn-sm" data-release="${t.number}">Release</button>` : ''}
        ${t.status === 'AVAILABLE' ? `<button class="btn btn-sm btn-ghost" data-del="${t.number}">Remove</button>` : ''}
      </div>
    </div>`).join('') || '<p class="hint">No tables yet.</p>';
  grid.querySelectorAll('[data-seat]').forEach((b) => b.onclick = () => mutate(() => seat(Number(b.dataset.seat))));
  grid.querySelectorAll('[data-release]').forEach((b) => b.onclick = () => mutate(() => release(Number(b.dataset.release))));
  grid.querySelectorAll('[data-del]').forEach((b) => b.onclick = () => mutate(() => removeTable(Number(b.dataset.del))));
}
function renderResTables() {
  const sel = $('resTable');
  sel.innerHTML = '<option value="">Auto (best fit)</option>' + [...db.tables].sort((a, b) => a.number - b.number)
    .map((t) => `<option value="${t.number}">Table ${t.number} (seats ${t.capacity}, ${t.status})</option>`).join('');
}
function renderReservations(dateStr) {
  const list = $('resList');
  const rows = db.reservations
    .filter((r) => !dateStr || r.dateTime.slice(0, 10) === dateStr)
    .sort((a, b) => a.dateTime.localeCompare(b.dateTime));
  list.innerHTML = rows.map((r) => `<li><b>${esc(r.guestName)}</b> &middot; table ${r.tableNumber} &middot; party ${r.partySize}<br/>
    <span class="meta">${esc(r.dateTime.replace('T', ' ').slice(0, 16))} &middot; ${esc(r.phone)} &middot; ${esc(r.id.slice(0, 8))}</span>
    <div><button class="btn btn-sm btn-ghost" data-cancel="${r.id}">Cancel</button></div></li>`).join('')
    || '<li class="hint">No reservations for this date.</li>';
  list.querySelectorAll('[data-cancel]').forEach((b) => b.onclick = () => mutate(() => cancelReservation(b.dataset.cancel)));
}
function renderOrderSelects() {
  const tables = [...db.tables].sort((a, b) => a.number - b.number);
  for (const id of ['orderTable', 'billTable']) {
    const sel = $(id);
    sel.innerHTML = tables.map((t) => `<option value="${t.number}">Table ${t.number} (${t.status})</option>`).join('');
  }
  $('orderCat').innerHTML = db.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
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
    <button class="btn btn-sm btn-ghost" data-rm="${l.id}">Remove</button></li>`).join('');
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
function renderMenu() {
  $('menuList').innerHTML = db.categories.map((c) => {
    const items = db.items.filter((i) => i.categoryId === c.id);
    return `<div class="menu-cat"><h4>${esc(c.name)}</h4>` + (items.map((i) =>
      `<div class="menu-item"><span>${esc(i.name)} — $${fmt(i.price)}</span><button class="btn btn-sm btn-ghost" data-delitem="${i.id}">Remove</button></div>`).join('') || '<p class="hint">No items.</p>') + '</div>';
  }).join('');
  $('menuList').querySelectorAll('[data-delitem]').forEach((b) => b.onclick = () => mutate(() => {
    db.items = db.items.filter((i) => i.id !== b.dataset.delitem);
  }));
  $('newItemCat').innerHTML = db.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
}
function renderAll() {
  renderTables(); renderResTables(); renderOrderSelects(); renderOrder(); renderMenu();
  renderReservations($('resDate').value);
}

function mutate(fn) {
  try { fn(); save(); showError(null); renderAll(); }
  catch (e) { showError(e.message); }
}

/* ---------- wiring ---------- */
function switchTab(name) {
  document.querySelectorAll('.tab').forEach((t) => t.classList.toggle('active', t.dataset.tab === name));
  for (const s of ['tables', 'reservations', 'orders', 'billing', 'menu']) $('tab-' + s).hidden = s !== name;
}
document.addEventListener('DOMContentLoaded', () => {
  load();
  document.querySelectorAll('.tab').forEach((t) => t.onclick = () => switchTab(t.dataset.tab));
  const pad = (n) => String(n).padStart(2, '0');
  const now = new Date();
  const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
  $('resDate').value = today; $('salesDate').value = today;
  $('resWhen').value = `${today}T19:00`;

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
    const r = reserve($('resName').value, $('resPhone').value, Number($('resParty').value), new Date($('resWhen').value).getTime(), $('resTable').value ? Number($('resTable').value) : null);
    $('availList').textContent = `Reserved table ${r.tableNumber} for ${r.guestName}.`;
  });
  $('resListBtn').onclick = () => renderReservations($('resDate').value);

  $('openOrderBtn').onclick = () => mutate(() => {
    const o = openOrder(Number($('orderTable').value));
    currentOrderId = o.id;
  });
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
    markPaid(o); release(tableNo); currentOrderId = null;
  });
  $('salesBtn').onclick = () => renderSales($('salesDate').value);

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

  $('resetBtn').onclick = () => {
    if (!confirm('Reset demo data to seed values?')) return;
    db = seedData(); currentOrderId = null; save(); showError(null); renderAll();
  };

  renderAll();
});
