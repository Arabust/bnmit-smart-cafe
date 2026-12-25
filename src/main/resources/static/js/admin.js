/* BNMIT Smart Cafe - Administrator Dashboard Controller */
(function () {
  const { apiFetch, esc, money, toast, statusBadge, openModal, closeModal, startIstClock, wireSidebarToggle } = window.CafeCore;

  const state = {
    analytics: null,
    overview: null,
    items: [],
    slots: [],
    users: [],
    orders: [],
    tickets: [],
    settings: {}
  };

  function init() {
    startIstClock('ist-clock');
    wireSidebarToggle();
    document.querySelectorAll('.sidebar .nav-item[data-section]').forEach(btn => {
      btn.addEventListener('click', () => {
        switchSection(btn.dataset.section);
        document.querySelector('.sidebar')?.classList.remove('open');
      });
    });
    loadAll();
    setupWebSocket();
  }

  function switchSection(section) {
    document.querySelectorAll('.sidebar .nav-item[data-section]').forEach(b => {
      b.classList.toggle('active', b.dataset.section === section);
    });
    document.querySelectorAll('.admin-section').forEach(el => {
      el.classList.toggle('hidden', el.id !== 'sec-' + section);
    });
  }

  function setupWebSocket() {
    window.CafeSocket.connect([
      {
        topic: '/topic/admin/stats',
        handler: async () => {
          state.analytics = await apiFetch('/api/admin/analytics?days=7');
          state.orders = await apiFetch('/api/admin/orders');
          renderAnalytics();
          renderOrders();
        }
      }
    ]);
  }

  async function loadAll() {
    try {
      const [analytics, overview, items, slots, users, orders, tickets, settings] = await Promise.all([
        apiFetch('/api/admin/analytics?days=7'),
        apiFetch('/api/admin/menus'),
        apiFetch('/api/admin/items'),
        apiFetch('/api/admin/slots?daysAhead=2'),
        apiFetch('/api/admin/users'),
        apiFetch('/api/admin/orders'),
        apiFetch('/api/admin/tickets'),
        apiFetch('/api/admin/settings')
      ]);
      state.analytics = analytics;
      state.overview = overview;
      state.items = items;
      state.slots = slots;
      state.users = users;
      state.orders = orders;
      state.tickets = tickets;
      state.settings = settings;

      renderAnalytics();
      renderMenus();
      renderItems();
      renderSlots();
      renderUsers();
      renderOrders();
      renderTickets();
      renderSettings();
    } catch (err) {
      toast('Failed to load admin console: ' + err.message, 'error');
    }
  }

  function renderAnalytics() {
    const a = state.analytics;
    if (!a) return;
    const kpiEl = document.getElementById('admin-kpis');
    if (kpiEl) {
      kpiEl.innerHTML = `
        <div class="kpi-card orange"><div class="kpi-label">Total Sales</div><div class="kpi-value">${money(a.totalSales)}</div><div class="kpi-sub">Today: ${money(a.salesToday)}</div></div>
        <div class="kpi-card"><div class="kpi-label">Total Orders</div><div class="kpi-value">${a.totalOrders}</div><div class="kpi-sub">Today: ${a.ordersToday} • Active: ${a.activeOrders}</div></div>
        <div class="kpi-card green"><div class="kpi-label">Collection Rate</div><div class="kpi-value">${a.collectionRatePercent}%</div><div class="kpi-sub">Completed: ${a.completedOrders}</div></div>
        <div class="kpi-card amber"><div class="kpi-label">Avg Prep Time</div><div class="kpi-value">${a.averagePrepMinutes}m</div><div class="kpi-sub">Cancelled: ${a.cancelledOrders} • Rejected: ${a.rejectedOrders}</div></div>
        <div class="kpi-card blue"><div class="kpi-label">Registered Students</div><div class="kpi-value">${a.activeStudents}</div><div class="kpi-sub">Open Tickets: ${a.openTickets}</div></div>`;
    }
    window.CafeCharts.verticalTrendChart('chart-daily-trend', a.dailyTrend);
    window.CafeCharts.barChart('chart-top-items', a.topItems, 'quantitySold', 'itemName', {
      color: '#f97316',
      subKey: 'categoryName',
      format: (v, item) => `${v} sold (${money(item.revenue)})`
    });
    window.CafeCharts.barChart('chart-menu-rev', a.revenueByMenu, 'revenue', 'menuName', {
      color: '#0f2744',
      format: (v, item) => `${money(v)} • ${item.ordersCount} ord`
    });
    window.CafeCharts.barChart('chart-slot-util', a.slotUtilization, 'percent', 'label', {
      color: '#16a34a',
      subKey: 'menuName',
      format: (v, item) => `${item.reserved}/${item.capacity} (${v}%)`
    });
  }

  function renderMenus() {
    const el = document.getElementById('admin-menus-list');
    if (!el || !state.overview) return;
    el.innerHTML = state.overview.menus.map(m => `
      <div class="card">
        <div class="d-flex justify-between align-center flex-wrap gap-2 mb-2">
          <div>
            <h4 class="card-title">${esc(m.menuName)} <span class="badge badge-navy">${esc(m.menuCode)}</span></h4>
            <div class="small text-muted">${esc(m.subtitle)}</div>
          </div>
          ${statusBadge(m.liveStatus, m.liveStatusLabel)}
        </div>
        <div class="small mb-2">
          <strong>Hours:</strong> ${m.alwaysAvailable ? 'Always Available (All Day)' : `${esc(m.startTimeDisplay)} – ${esc(m.endTimeDisplay)} IST`} •
          <strong>Prefix:</strong> ${esc(m.tokenPrefix)} •
          <strong>Items:</strong> ${m.items.length} •
          <strong>Days:</strong> ${esc(m.activeDays)}
        </div>
        <div class="d-flex gap-2">
          <button class="btn btn-navy btn-sm" onclick="AdminApp.openEditMenu(${m.menuId})">Edit Schedule &amp; Settings</button>
        </div>
      </div>`).join('');
  }

  function openEditMenu(menuId) {
    const m = state.overview.menus.find(x => x.menuId === menuId);
    if (!m) return;
    openModal('Edit Menu: ' + m.menuName, `
      <form onsubmit="AdminApp.saveMenu(event, ${m.menuId})">
        <div class="form-group"><label class="form-label">Menu Name</label><input class="form-control" id="m-name" value="${esc(m.menuName)}" required></div>
        <div class="form-group"><label class="form-label">Subtitle / Cuisines</label><input class="form-control" id="m-sub" value="${esc(m.subtitle)}"></div>
        <div class="grid-2">
          <div class="form-group"><label class="form-label">Token Prefix</label><input class="form-control" id="m-prefix" value="${esc(m.tokenPrefix)}" maxlength="4" required></div>
          <div class="form-group"><label class="form-label">Display Order</label><input type="number" class="form-control" id="m-order" value="${m.displayOrder}"></div>
        </div>
        <div class="grid-2">
          <div class="form-group"><label class="form-label">Start Time</label><input type="time" class="form-control" id="m-start" value="${esc(m.startTime.slice(0,5))}" required></div>
          <div class="form-group"><label class="form-label">End Time</label><input type="time" class="form-control" id="m-end" value="${esc(m.endTime.slice(0,5))}" required></div>
        </div>
        <div class="form-group"><label class="form-label">Active Days</label><input class="form-control" id="m-days" value="${esc(m.activeDays)}"></div>
        <div class="d-flex gap-3 flex-wrap mb-3">
          <label><input type="checkbox" id="m-always" ${m.alwaysAvailable ? 'checked' : ''}> Always Available (All Slots)</label>
          <label><input type="checkbox" id="m-preorder" ${m.preOrderAllowed ? 'checked' : ''}> Allow Pre-Order</label>
          <label><input type="checkbox" id="m-enabled" ${m.enabled ? 'checked' : ''}> Enabled</label>
        </div>
        <button class="btn btn-primary w-100" type="submit">Save Menu Schedule</button>
      </form>`);
  }

  async function saveMenu(e, menuId) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/menus/' + menuId, {
        method: 'PUT',
        body: {
          menuName: document.getElementById('m-name').value,
          subtitle: document.getElementById('m-sub').value,
          tokenPrefix: document.getElementById('m-prefix').value,
          displayOrder: Number(document.getElementById('m-order').value || 0),
          startTime: document.getElementById('m-start').value,
          endTime: document.getElementById('m-end').value,
          activeDays: document.getElementById('m-days').value,
          alwaysAvailable: document.getElementById('m-always').checked,
          preOrderAllowed: document.getElementById('m-preorder').checked,
          enabled: document.getElementById('m-enabled').checked
        }
      });
      closeModal();
      toast('Menu schedule updated!', 'success');
      await loadAll();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  function renderItems() {
    const tbody = document.getElementById('admin-items-tbody');
    if (!tbody) return;
    const q = (document.getElementById('admin-item-search')?.value || '').trim().toLowerCase();
    const rows = state.items.filter(i => !q || i.name.toLowerCase().includes(q) || i.categoryName.toLowerCase().includes(q));
    tbody.innerHTML = rows.map(i => `
      <tr>
        <td class="fw-700">${esc(i.name)} ${i.featured ? '<span class="badge badge-orange">★</span>' : ''}</td>
        <td>${esc(i.categoryName)}</td>
        <td>${(i.menuCodes || []).map(c => `<span class="badge ${c === 'SNACKS' ? 'badge-success' : 'badge-navy'}">${esc(c)}</span>`).join(' ')}</td>
        <td class="fw-700">${money(i.price)}</td>
        <td>${i.prepTimeMinutes}m</td>
        <td>${i.availability ? '<span class="badge badge-success">Available</span>' : '<span class="badge badge-danger">Unavailable</span>'}</td>
        <td class="d-flex gap-1">
          <button class="btn btn-outline btn-sm" onclick="AdminApp.openItemModal(${i.foodId})">Edit</button>
          <button class="btn btn-danger btn-sm" onclick="AdminApp.deleteItem(${i.foodId})">Remove</button>
        </td>
      </tr>`).join('');
  }

  function openItemModal(foodId = null) {
    const item = foodId ? state.items.find(x => x.foodId === foodId) : null;
    const cats = state.overview.categories || [];
    const menus = state.overview.menus || [];
    const selectedCodes = item ? (item.menuCodes || []) : [];

    openModal(item ? 'Edit Food Item' : 'Add New Food Item', `
      <form onsubmit="AdminApp.saveItem(event, ${foodId ? foodId : 'null'})">
        <div class="form-group"><label class="form-label">Food Name</label><input class="form-control" id="f-name" value="${esc(item?.name || '')}" required></div>
        <div class="form-group"><label class="form-label">Description</label><textarea class="form-control" id="f-desc" rows="2">${esc(item?.description || '')}</textarea></div>
        <div class="grid-2">
          <div class="form-group"><label class="form-label">Price (₹)</label><input type="number" step="0.50" min="1" class="form-control" id="f-price" value="${item ? item.price : 50}" required></div>
          <div class="form-group"><label class="form-label">Prep Time (min)</label><input type="number" min="1" max="120" class="form-control" id="f-prep" value="${item ? item.prepTimeMinutes : 10}" required></div>
        </div>
        <div class="grid-2">
          <div class="form-group">
            <label class="form-label">Category</label>
            <select class="form-control" id="f-cat">
              ${cats.map(c => `<option value="${c.categoryId}" ${item && item.categoryId === c.categoryId ? 'selected' : ''}>${esc(c.categoryName)}</option>`).join('')}
            </select>
          </div>
          <div class="form-group">
            <label class="form-label">Illustration</label>
            <select class="form-control" id="f-img">
              ${[
                ['/images/dish-south.svg', 'South Indian'],
                ['/images/dish-dosa.svg', 'Dosa Special'],
                ['/images/dish-chinese.svg', 'Chinese / Noodles'],
                ['/images/dish-north.svg', 'North Indian'],
                ['/images/dish-snacks.svg', 'Snacks & Chaats'],
                ['/images/dish-drink.svg', 'Beverages & Shakes']
              ].map(([u, l]) => `<option value="${u}" ${item?.imageUrl === u ? 'selected' : ''}>${l}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">Assign to Menus</label>
          <div class="d-flex gap-3 flex-wrap">
            ${menus.map(m => `<label><input type="checkbox" class="f-menu-cb" value="${m.menuId}" ${selectedCodes.includes(m.menuCode) ? 'checked' : ''}> ${esc(m.menuName)}</label>`).join('')}
          </div>
        </div>
        <div class="d-flex gap-3 mb-3">
          <label><input type="checkbox" id="f-avail" ${!item || item.availability ? 'checked' : ''}> Available Now</label>
          <label><input type="checkbox" id="f-featured" ${item?.featured ? 'checked' : ''}> Featured</label>
        </div>
        <button type="submit" class="btn btn-primary w-100">${item ? 'Update Item' : 'Create Item'}</button>
      </form>`);
  }

  async function saveItem(e, foodId) {
    e.preventDefault();
    const menuIds = Array.from(document.querySelectorAll('.f-menu-cb:checked')).map(cb => Number(cb.value));
    const payload = {
      name: document.getElementById('f-name').value,
      description: document.getElementById('f-desc').value,
      price: Number(document.getElementById('f-price').value),
      prepTimeMinutes: Number(document.getElementById('f-prep').value),
      categoryId: Number(document.getElementById('f-cat').value),
      imageUrl: document.getElementById('f-img').value,
      availability: document.getElementById('f-avail').checked,
      featured: document.getElementById('f-featured').checked,
      vegetarian: true,
      menuIds
    };
    try {
      if (foodId) {
        await apiFetch('/api/admin/items/' + foodId, { method: 'PUT', body: payload });
      } else {
        await apiFetch('/api/admin/items', { method: 'POST', body: payload });
      }
      closeModal();
      toast('Food catalog updated!', 'success');
      await loadAll();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function deleteItem(foodId) {
    if (!confirm('Remove this item from active menus?')) return;
    try {
      await apiFetch('/api/admin/items/' + foodId, { method: 'DELETE' });
      toast('Item removed from active catalog.', 'success');
      await loadAll();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  function renderSlots() {
    const tbody = document.getElementById('admin-slots-tbody');
    if (!tbody) return;
    tbody.innerHTML = state.slots.map(s => `
      <tr>
        <td class="fw-600">${esc(s.serviceDateDisplay)}</td>
        <td>${esc(s.windowDisplay)}</td>
        <td><span class="badge ${s.menuCode === 'SNACKS' ? 'badge-success' : 'badge-navy'}">${esc(s.menuName)}</span></td>
        <td>${s.reservedCount} / <strong>${s.capacity}</strong></td>
        <td class="small text-muted">${esc(s.orderDeadlineDisplay)}</td>
        <td>${s.active ? (s.full ? '<span class="badge badge-danger">Full</span>' : '<span class="badge badge-success">Active</span>') : '<span class="badge badge-navy">Disabled</span>'}</td>
        <td><button class="btn btn-outline btn-sm" onclick="AdminApp.editSlot(${s.slotId})">Edit</button></td>
      </tr>`).join('');
  }

  function editSlot(slotId) {
    const s = state.slots.find(x => x.slotId === slotId);
    if (!s) return;
    openModal(`Edit Slot • ${s.windowDisplay}`, `
      <form onsubmit="AdminApp.saveSlot(event, ${s.slotId})">
        <div class="form-group"><label class="form-label">Maximum Capacity (Currently Reserved: ${s.reservedCount})</label>
          <input type="number" class="form-control" id="s-cap" min="${Math.max(1, s.reservedCount)}" value="${s.capacity}" required>
        </div>
        <div class="form-group"><label><input type="checkbox" id="s-active" ${s.active ? 'checked' : ''}> Slot Active</label></div>
        <button class="btn btn-primary w-100" type="submit">Update Slot</button>
      </form>`);
  }

  async function saveSlot(e, slotId) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/slots/' + slotId, {
        method: 'PUT',
        body: {
          capacity: Number(document.getElementById('s-cap').value),
          active: document.getElementById('s-active').checked
        }
      });
      closeModal();
      toast('Pickup slot updated!', 'success');
      await loadAll();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function generateSlots() {
    try {
      const res = await apiFetch('/api/admin/slots/generate?days=3', { method: 'POST' });
      toast(`Generated ${res.created} new pickup slots.`, 'success');
      await loadAll();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  function renderUsers() {
    const tbody = document.getElementById('admin-users-tbody');
    if (!tbody) return;
    tbody.innerHTML = state.users.map(u => `
      <tr>
        <td class="fw-700">${esc(u.fullName)}</td>
        <td>${esc(u.email)}<div class="small text-muted">@${esc(u.username)}</div></td>
        <td><span class="badge ${u.role === 'ADMIN' ? 'badge-orange' : (u.role === 'STAFF' ? 'badge-info' : 'badge-navy')}">${esc(u.role)}</span></td>
        <td>${esc(u.identifier)}<div class="small text-muted">${esc(u.detail)}</div></td>
        <td>${u.enabled ? '<span class="badge badge-success">Active</span>' : '<span class="badge badge-danger">Disabled</span>'}</td>
        <td>
          ${u.role === 'ADMIN' ? '<span class="small text-muted">Protected</span>' : `
            <button class="btn btn-outline btn-sm" onclick="AdminApp.toggleUser(${u.userId}, ${!u.enabled})">
              ${u.enabled ? 'Disable' : 'Enable'}
            </button>`}
        </td>
      </tr>`).join('');
  }

  function openAddStaffModal() {
    openModal('Create Cafe Staff Account', `
      <form onsubmit="AdminApp.createStaff(event)">
        <div class="form-group"><label class="form-label">Full Name</label><input class="form-control" id="st-name" required></div>
        <div class="grid-2">
          <div class="form-group"><label class="form-label">Employee ID</label><input class="form-control" id="st-emp" placeholder="BNM-STF-003" required></div>
          <div class="form-group"><label class="form-label">Username</label><input class="form-control" id="st-user" required></div>
        </div>
        <div class="form-group"><label class="form-label">Email</label><input type="email" class="form-control" id="st-email" required></div>
        <div class="grid-2">
          <div class="form-group"><label class="form-label">Designation / Role</label><input class="form-control" id="st-role" value="Counter Staff" required></div>
          <div class="form-group"><label class="form-label">Temporary Password</label><input type="password" class="form-control" id="st-pass" minlength="6" required></div>
        </div>
        <button class="btn btn-primary w-100" type="submit">Create Staff Account</button>
      </form>`);
  }

  async function createStaff(e) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/staff', {
        method: 'POST',
        body: {
          fullName: document.getElementById('st-name').value,
          employeeId: document.getElementById('st-emp').value,
          username: document.getElementById('st-user').value,
          email: document.getElementById('st-email').value,
          designation: document.getElementById('st-role').value,
          password: document.getElementById('st-pass').value
        }
      });
      closeModal();
      toast('Staff account created!', 'success');
      await loadAll();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function toggleUser(userId, enabled) {
    try {
      await apiFetch(`/api/admin/users/${userId}/status`, { method: 'PATCH', body: { enabled } });
      toast('Account status updated.', 'success');
      await loadAll();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  function renderOrders() {
    const tbody = document.getElementById('admin-orders-tbody');
    if (!tbody) return;
    tbody.innerHTML = state.orders.map(o => `
      <tr>
        <td><span class="token-pill" style="font-size:0.84rem; padding:3px 9px;">${esc(o.tokenNumber)}</span></td>
        <td class="small">${esc(o.orderCode)}</td>
        <td>${esc(o.studentName)}<div class="small text-muted">${esc(o.studentUsn)}</div></td>
        <td class="small">${esc(o.serviceDateDisplay)}<div class="text-muted">${esc(o.slotWindowDisplay)}</div></td>
        <td>${esc(o.menuName)}</td>
        <td class="fw-700">${money(o.totalAmount)}</td>
        <td>${statusBadge(o.status, o.statusLabel)}</td>
      </tr>`).join('');
  }

  function renderTickets() {
    const el = document.getElementById('admin-tickets-list');
    if (!el) return;
    if (state.tickets.length === 0) {
      el.innerHTML = '<div class="card text-muted text-center" style="padding:32px;">No support tickets.</div>';
      return;
    }
    el.innerHTML = state.tickets.map(t => `
      <div class="card mb-2">
        <div class="d-flex justify-between align-center flex-wrap gap-2">
          <div>
            <strong>${esc(t.ticketCode)}</strong> — ${esc(t.subject)}
            <div class="small text-muted">${esc(t.studentName)} (${esc(t.studentUsn)}) • ${esc(t.categoryLabel)}</div>
          </div>
          ${statusBadge(t.status, t.statusLabel)}
        </div>
        <div class="small mt-1">${esc(t.description)}</div>
      </div>`).join('');
  }

  function renderSettings() {
    const s = state.settings || {};
    const set = (id, key) => { const el = document.getElementById(id); if (el) el.value = s[key] || ''; };
    set('set-open', 'opening_time');
    set('set-close', 'closing_time');
    set('set-deadline', 'order_deadline_minutes_before_slot');
    set('set-cancel', 'cancel_cutoff_minutes_before_slot');
    set('set-days', 'pre_order_days_ahead');
    set('set-loc', 'cafe_location');
    set('set-phone', 'cafe_phone');
    set('set-ann', 'cafe_announcement');
  }

  async function saveSettings(e) {
    e.preventDefault();
    try {
      state.settings = await apiFetch('/api/admin/settings', {
        method: 'PUT',
        body: {
          opening_time: document.getElementById('set-open').value,
          closing_time: document.getElementById('set-close').value,
          order_deadline_minutes_before_slot: document.getElementById('set-deadline').value,
          cancel_cutoff_minutes_before_slot: document.getElementById('set-cancel').value,
          pre_order_days_ahead: document.getElementById('set-days').value,
          cafe_location: document.getElementById('set-loc').value,
          cafe_phone: document.getElementById('set-phone').value,
          cafe_announcement: document.getElementById('set-ann').value
        }
      });
      toast('Cafe settings saved!', 'success');
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  window.AdminApp = {
    openEditMenu,
    saveMenu,
    openItemModal,
    saveItem,
    deleteItem,
    filterItems: renderItems,
    editSlot,
    saveSlot,
    generateSlots,
    openAddStaffModal,
    createStaff,
    toggleUser,
    saveSettings
  };

  document.addEventListener('DOMContentLoaded', init);
})();
