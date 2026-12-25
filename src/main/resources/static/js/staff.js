/* BNMIT Smart Cafe - Staff Dashboard Controller */
(function () {
  const { apiFetch, esc, money, toast, statusBadge, startIstClock, wireSidebarToggle } = window.CafeCore;

  const state = {
    dashboard: null,
    items: [],
    tickets: [],
    history: [],
    activeSection: 'overview'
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
    setInterval(refreshDashboard, 20000);
  }

  function switchSection(section) {
    state.activeSection = section;
    document.querySelectorAll('.sidebar .nav-item[data-section]').forEach(b => {
      b.classList.toggle('active', b.dataset.section === section);
    });
    document.querySelectorAll('.staff-section').forEach(el => {
      el.classList.toggle('hidden', el.id !== 'sec-' + section);
    });
    if (section === 'history') loadHistory();
  }

  function setupWebSocket() {
    const statusEl = document.getElementById('ws-status');
    window.CafeSocket.connect([
      {
        topic: '/topic/staff/orders',
        handler: async (orderDto) => {
          toast(`Order ${orderDto.tokenNumber} • ${orderDto.statusLabel}`, 'success');
          await refreshDashboard();
        }
      },
      {
        topic: '/topic/menu/availability',
        handler: async () => {
          state.items = await apiFetch('/api/staff/items');
          renderAvailability();
        }
      }
    ], (mode) => {
      if (statusEl) {
        statusEl.innerHTML = mode === 'live'
          ? '<span class="pulse-dot"></span> Live Kitchen Feed'
          : '<span class="badge badge-warning">Auto-Sync</span>';
      }
    });
  }

  async function loadAll() {
    try {
      const [dashboard, items, tickets] = await Promise.all([
        apiFetch('/api/staff/dashboard'),
        apiFetch('/api/staff/items'),
        apiFetch('/api/staff/tickets')
      ]);
      state.dashboard = dashboard;
      state.items = items;
      state.tickets = tickets;
      renderOverview();
      renderAvailability();
      renderTickets();
    } catch (err) {
      toast('Failed to load staff dashboard: ' + err.message, 'error');
    }
  }

  async function refreshDashboard() {
    try {
      const [dashboard, tickets] = await Promise.all([
        apiFetch('/api/staff/dashboard'),
        apiFetch('/api/staff/tickets')
      ]);
      state.dashboard = dashboard;
      state.tickets = tickets;
      renderOverview();
      renderTickets();
    } catch (_) {}
  }

  function renderOverview() {
    const d = state.dashboard;
    if (!d) return;

    const kpis = document.getElementById('staff-kpis');
    if (kpis) {
      kpis.innerHTML = `
        <div class="kpi-card"><div class="kpi-label">Orders Today</div><div class="kpi-value">${d.totalOrdersToday}</div></div>
        <div class="kpi-card amber"><div class="kpi-label">Pending Confirmation</div><div class="kpi-value">${d.pendingCount}</div></div>
        <div class="kpi-card orange"><div class="kpi-label">Preparing</div><div class="kpi-value">${d.preparingCount}</div></div>
        <div class="kpi-card green"><div class="kpi-label">Ready for Pickup</div><div class="kpi-value">${d.readyCount}</div></div>
        <div class="kpi-card blue"><div class="kpi-label">Upcoming Pre-Orders</div><div class="kpi-value">${d.upcomingPreOrdersCount}</div></div>
        <div class="kpi-card"><div class="kpi-label">Collected Today</div><div class="kpi-value">${d.collectedCount}</div></div>`;
    }

    const badgePending = document.getElementById('nav-pending-badge');
    if (badgePending) badgePending.textContent = d.pendingCount + d.acceptedCount + d.preparingCount + d.readyCount;
    const badgeTickets = document.getElementById('nav-tickets-badge');
    if (badgeTickets) badgeTickets.textContent = d.openTicketsCount;

    const currentEl = document.getElementById('staff-current-orders');
    if (currentEl) {
      currentEl.innerHTML = d.currentOrders.length === 0
        ? '<div class="card text-center text-muted" style="grid-column:1/-1; padding:32px;">No active current-slot orders right now.</div>'
        : d.currentOrders.map(orderCardHtml).join('');
    }

    const preEl = document.getElementById('staff-preorders-list');
    if (preEl) {
      preEl.innerHTML = d.upcomingPreOrders.length === 0
        ? '<div class="card text-center text-muted" style="grid-column:1/-1; padding:32px;">No upcoming pre-orders queued.</div>'
        : d.upcomingPreOrders.map(orderCardHtml).join('');
    }
  }

  function orderCardHtml(o) {
    const actions = [];
    if (o.status === 'PENDING_CONFIRMATION') {
      actions.push(`<button class="btn btn-success btn-sm" onclick="StaffApp.updateStatus(${o.orderId}, 'ACCEPTED')">Accept</button>`);
      actions.push(`<button class="btn btn-danger btn-sm" onclick="StaffApp.rejectOrder(${o.orderId})">Reject</button>`);
    } else if (o.status === 'ACCEPTED') {
      actions.push(`<button class="btn btn-warning btn-sm" onclick="StaffApp.updateStatus(${o.orderId}, 'PREPARING')">Start Prep</button>`);
      actions.push(`<button class="btn btn-danger btn-sm" onclick="StaffApp.rejectOrder(${o.orderId})">Reject</button>`);
    } else if (o.status === 'PREPARING') {
      actions.push(`<button class="btn btn-success btn-sm" onclick="StaffApp.updateStatus(${o.orderId}, 'READY_FOR_PICKUP')">Mark Ready</button>`);
    } else if (o.status === 'READY_FOR_PICKUP') {
      actions.push(`<button class="btn btn-navy btn-sm" onclick="StaffApp.updateStatus(${o.orderId}, 'COLLECTED')">Mark Collected</button>`);
    }

    return `
      <div class="order-card status-${esc(o.status)}">
        <div class="d-flex justify-between align-center gap-2 flex-wrap">
          <div class="d-flex align-center gap-2">
            <span class="token-pill">${esc(o.tokenNumber)}</span>
            <div>
              <div class="fw-700" style="color:var(--navy-900);">${esc(o.studentName)}</div>
              <div class="small text-muted">${esc(o.studentUsn)} • ${esc(o.orderType)}</div>
            </div>
          </div>
          ${statusBadge(o.status, o.statusLabel)}
        </div>
        <div class="small fw-600 mt-2" style="color:var(--navy-700);">
          ${esc(o.menuName)} • ${esc(o.serviceDateDisplay)} (${esc(o.slotWindowDisplay)})
        </div>
        <div class="mt-2 small" style="background:#f8fafc; padding:10px; border-radius:8px;">
          ${o.items.map(i => `<div><strong>${i.quantity}×</strong> ${esc(i.name)}</div>`).join('')}
          ${o.specialInstructions ? `<div class="mt-1" style="color:#9a3412;"><strong>Note:</strong> ${esc(o.specialInstructions)}</div>` : ''}
        </div>
        <div class="d-flex justify-between align-center flex-wrap gap-2 mt-2">
          <span class="fw-800">${money(o.totalAmount)} <span class="small text-muted">(${esc(o.paymentStatus)})</span></span>
          <div class="d-flex gap-1 flex-wrap">${actions.join('')}</div>
        </div>
        <div class="small text-muted mt-1">Placed: ${esc(o.placedAtDisplay)}</div>
      </div>`;
  }

  async function updateStatus(orderId, status) {
    try {
      await apiFetch(`/api/staff/orders/${orderId}/status`, { method: 'POST', body: { status } });
      toast('Order updated to ' + status.replace(/_/g, ' '), 'success');
      await refreshDashboard();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function rejectOrder(orderId) {
    const reason = prompt('Reason for rejecting this order:', 'Ingredient temporarily out of stock');
    if (reason === null) return;
    try {
      await apiFetch(`/api/staff/orders/${orderId}/status`, { method: 'POST', body: { status: 'REJECTED', reason } });
      toast('Order rejected & student notified.', 'success');
      await refreshDashboard();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function verifyToken(e) {
    if (e) e.preventDefault();
    const token = document.getElementById('verify-token-input')?.value?.trim();
    const date = document.getElementById('verify-date-input')?.value || '';
    const out = document.getElementById('verify-result');
    if (!token || !out) return;
    try {
      const qs = date ? `?token=${encodeURIComponent(token)}&date=${encodeURIComponent(date)}` : `?token=${encodeURIComponent(token)}`;
      const results = await apiFetch('/api/staff/orders/verify' + qs);
      if (results.length === 0) {
        out.innerHTML = `<div class="alert alert-danger mt-2">No order found matching <strong>${esc(token)}</strong>.</div>`;
        return;
      }
      out.innerHTML = `<div class="grid-2 mt-2">${results.map(orderCardHtml).join('')}</div>`;
    } catch (err) {
      out.innerHTML = `<div class="alert alert-danger mt-2">${esc(err.message)}</div>`;
    }
  }

  function renderAvailability() {
    const tbody = document.getElementById('staff-availability-tbody');
    if (!tbody) return;
    const q = (document.getElementById('avail-search')?.value || '').trim().toLowerCase();
    const rows = state.items.filter(i => !q || i.name.toLowerCase().includes(q) || i.categoryName.toLowerCase().includes(q));
    tbody.innerHTML = rows.map(i => `
      <tr>
        <td class="fw-700">${esc(i.name)}</td>
        <td>${esc(i.categoryName)}</td>
        <td>${(i.menuCodes || []).map(c => `<span class="badge ${c === 'SNACKS' ? 'badge-success' : 'badge-navy'}">${esc(c)}</span>`).join(' ')}</td>
        <td class="fw-700">${money(i.price)}</td>
        <td>${i.availability ? '<span class="badge badge-success">Available</span>' : '<span class="badge badge-danger">Out of Stock</span>'}</td>
        <td>
          <label class="switch">
            <input type="checkbox" ${i.availability ? 'checked' : ''} onchange="StaffApp.toggleItem(${i.foodId}, this.checked)">
            <span class="slider"></span>
          </label>
        </td>
      </tr>`).join('');
  }

  async function toggleItem(foodId, available) {
    try {
      await apiFetch(`/api/staff/items/${foodId}/availability`, { method: 'PATCH', body: { availability: available } });
      const item = state.items.find(x => x.foodId === foodId);
      if (item) item.availability = available;
      renderAvailability();
      toast(`Item marked ${available ? 'Available' : 'Out of Stock'} — students updated live!`, 'success');
    } catch (err) {
      toast(err.message, 'error');
      renderAvailability();
    }
  }

  function renderTickets() {
    const el = document.getElementById('staff-tickets-list');
    if (!el) return;
    if (state.tickets.length === 0) {
      el.innerHTML = '<div class="card text-muted text-center" style="padding:32px;">No customer support tickets yet.</div>';
      return;
    }
    el.innerHTML = state.tickets.map(t => `
      <div class="card mb-3">
        <div class="d-flex justify-between align-center flex-wrap gap-2">
          <div>
            <strong>${esc(t.ticketCode)}</strong> — ${esc(t.subject)}
            <div class="small text-muted">${esc(t.studentName)} (${esc(t.studentUsn)}) • ${esc(t.categoryLabel)} ${t.tokenNumber ? '• Token ' + esc(t.tokenNumber) : ''}</div>
          </div>
          <div class="d-flex gap-2 align-center">
            ${statusBadge(t.status, t.statusLabel)}
            <select class="form-control" style="width:auto; padding:5px 10px; font-size:0.82rem;" onchange="StaffApp.updateTicketStatus(${t.ticketId}, this.value)">
              ${['OPEN', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'].map(st => `<option value="${st}" ${t.status === st ? 'selected' : ''}>${st}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="mt-2">
          ${t.messages.map(m => `
            <div class="msg-bubble ${m.senderRole !== 'STUDENT' ? 'staff' : ''}">
              <div class="small fw-700">${esc(m.senderName)} (${esc(m.senderRole)}) • ${esc(m.createdAtDisplay)}</div>
              <div>${esc(m.message)}</div>
            </div>`).join('')}
        </div>
        <div class="d-flex gap-2 mt-2">
          <input class="form-control" id="staff-reply-${t.ticketId}" placeholder="Respond to student...">
          <button class="btn btn-primary btn-sm" onclick="StaffApp.replyTicket(${t.ticketId})">Reply</button>
        </div>
      </div>`).join('');
  }

  async function replyTicket(ticketId) {
    const inp = document.getElementById('staff-reply-' + ticketId);
    const message = inp?.value?.trim();
    if (!message) return;
    try {
      await apiFetch(`/api/staff/tickets/${ticketId}/reply`, { method: 'POST', body: { message } });
      inp.value = '';
      toast('Reply sent to student.', 'success');
      await refreshDashboard();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function updateTicketStatus(ticketId, status) {
    try {
      await apiFetch(`/api/staff/tickets/${ticketId}/status`, { method: 'PATCH', body: { status } });
      toast('Ticket status updated.', 'success');
      await refreshDashboard();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function loadHistory() {
    try {
      state.history = await apiFetch('/api/staff/orders');
      const tbody = document.getElementById('staff-history-tbody');
      if (!tbody) return;
      tbody.innerHTML = state.history.map(o => `
        <tr>
          <td><span class="token-pill" style="font-size:0.84rem; padding:3px 9px;">${esc(o.tokenNumber)}</span></td>
          <td>${esc(o.studentName)}<div class="small text-muted">${esc(o.studentUsn)}</div></td>
          <td>${esc(o.serviceDateDisplay)}<div class="small text-muted">${esc(o.slotWindowDisplay)}</div></td>
          <td class="small">${o.items.map(i => `${i.quantity}× ${esc(i.name)}`).join(', ')}</td>
          <td class="fw-700">${money(o.totalAmount)}</td>
          <td>${statusBadge(o.status, o.statusLabel)}</td>
        </tr>`).join('');
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  window.StaffApp = {
    updateStatus,
    rejectOrder,
    verifyToken,
    toggleItem,
    filterAvailability: renderAvailability,
    replyTicket,
    updateTicketStatus,
    refreshDashboard
  };

  document.addEventListener('DOMContentLoaded', init);
})();
