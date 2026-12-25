/* BNMIT Smart Cafe - Student Dashboard Controller */
(function () {
  const { apiFetch, esc, money, toast, statusBadge, openModal, closeModal, startIstClock, wireSidebarToggle } = window.CafeCore;

  const state = {
    profile: null,
    overview: null,
    cart: { items: [], totalQuantity: 0, totalAmount: 0, requiredMenuCode: 'ANY', requiredMenuHint: '', hasMixedTimedMenus: false },
    orders: [],
    tickets: [],
    notifications: [],
    unreadCount: 0,
    slots: [],
    selectedMenuCode: 'ALL',
    selectedCategory: 'ALL',
    searchQuery: '',
    selectedDate: null,
    selectedSlotId: null,
    orderFilter: 'ACTIVE',
    activeSection: 'home'
  };

  function init() {
    startIstClock('ist-clock');
    wireSidebarToggle();
    wireNav();
    loadAll();
  }

  function wireNav() {
    document.querySelectorAll('.sidebar .nav-item[data-section]').forEach(btn => {
      btn.addEventListener('click', () => {
        switchSection(btn.dataset.section);
        document.querySelector('.sidebar')?.classList.remove('open');
      });
    });
  }

  function switchSection(section) {
    state.activeSection = section;
    document.querySelectorAll('.sidebar .nav-item[data-section]').forEach(b => {
      b.classList.toggle('active', b.dataset.section === section);
    });
    document.querySelectorAll('.student-section').forEach(el => {
      el.classList.toggle('hidden', el.id !== 'sec-' + section);
    });
    if (section === 'cart') {
      loadSlots();
    } else if (section === 'notifications') {
      renderNotifications();
    } else if (section === 'support') {
      renderSupport();
    } else if (section === 'orders' || section === 'track') {
      renderOrders();
      renderTrack();
    } else if (section === 'profile') {
      renderProfile();
    }
  }

  async function loadAll() {
    try {
      const [profile, overview, cart, orders, tickets, notifs] = await Promise.all([
        apiFetch('/api/student/profile'),
        apiFetch('/api/student/menus'),
        apiFetch('/api/student/cart'),
        apiFetch('/api/student/orders'),
        apiFetch('/api/student/tickets'),
        apiFetch('/api/student/notifications')
      ]);
      state.profile = profile;
      state.overview = overview;
      state.cart = cart;
      state.orders = orders;
      state.tickets = tickets;
      state.notifications = notifs.items || [];
      state.unreadCount = notifs.unreadCount || 0;
      if (!state.selectedDate) state.selectedDate = profile.today;

      updateBadges();
      renderHome();
      renderMenuExplorer();
      renderCart();
      renderOrders();
      renderTrack();
      renderSupport();
      renderNotifications();
      renderProfile();
      setupWebSocket();
      await loadSlots();
    } catch (err) {
      toast('Failed to load dashboard: ' + err.message, 'error');
    }
  }

  let wsConnected = false;
  function setupWebSocket() {
    if (wsConnected || !state.profile) return;
    wsConnected = true;
    const statusEl = document.getElementById('ws-status');
    window.CafeSocket.connect([
      {
        topic: '/topic/orders/' + state.profile.studentId,
        handler: async (updatedOrder) => {
          toast(`Token ${updatedOrder.tokenNumber}: ${updatedOrder.statusLabel}`, 'success');
          await refreshOrdersAndNotifs();
        }
      },
      {
        topic: '/topic/notifications/' + state.profile.userId,
        handler: async (notif) => {
          state.notifications.unshift(notif);
          state.unreadCount++;
          updateBadges();
          renderNotifications();
          toast(notif.title, 'info');
        }
      },
      {
        topic: '/topic/menu/availability',
        handler: async () => {
          state.overview = await apiFetch('/api/student/menus');
          state.cart = await apiFetch('/api/student/cart');
          updateBadges();
          renderHome();
          renderMenuExplorer();
          renderCart();
        }
      }
    ], (mode) => {
      if (statusEl) {
        statusEl.innerHTML = mode === 'live'
          ? '<span class="pulse-dot"></span> Live Updates'
          : '<span class="badge badge-warning">Auto-Sync</span>';
      }
    });

    // Lightweight safety fallback sync every 25s
    setInterval(refreshOrdersAndNotifs, 25000);
  }

  async function refreshOrdersAndNotifs() {
    try {
      const [orders, notifs, tickets] = await Promise.all([
        apiFetch('/api/student/orders'),
        apiFetch('/api/student/notifications'),
        apiFetch('/api/student/tickets')
      ]);
      state.orders = orders;
      state.notifications = notifs.items || [];
      state.unreadCount = notifs.unreadCount || 0;
      state.tickets = tickets;
      updateBadges();
      renderHome();
      renderOrders();
      renderTrack();
      renderSupport();
      renderNotifications();
    } catch (_) {}
  }

  function updateBadges() {
    const cartBadge = document.getElementById('nav-cart-badge');
    if (cartBadge) cartBadge.textContent = state.cart.totalQuantity || 0;
    const notifBadge = document.getElementById('nav-notif-badge');
    if (notifBadge) notifBadge.textContent = state.unreadCount || 0;
    const activeOrdersCount = state.orders.filter(o => !['COLLECTED', 'REJECTED', 'CANCELLED', 'REFUNDED'].includes(o.status)).length;
    const ordersBadge = document.getElementById('nav-orders-badge');
    if (ordersBadge) ordersBadge.textContent = activeOrdersCount;
    const topCartBtn = document.getElementById('topbar-cart-count');
    if (topCartBtn) topCartBtn.textContent = state.cart.totalQuantity || 0;
  }

  function renderHome() {
    const target = document.getElementById('home-content');
    if (!target || !state.overview || !state.profile) return;

    const activeOrder = state.orders.find(o => ['READY_FOR_PICKUP', 'PREPARING', 'ACCEPTED', 'PENDING_CONFIRMATION'].includes(o.status));
    const menus = state.overview.menus || [];
    const featured = [];
    const seen = new Set();
    menus.forEach(m => m.items.forEach(i => {
      if (i.featured && !seen.has(i.foodId)) {
        seen.add(i.foodId);
        featured.push({ ...i, menuLabel: m.menuName, alwaysAvailable: m.alwaysAvailable });
      }
    }));

    const menuCards = menus.map(m => `
      <div class="card" style="display:flex; flex-direction:column; gap:10px;">
        <div class="d-flex justify-between align-center" style="gap:8px;">
          <div>
            <div class="fw-800" style="color:var(--navy-900); font-size:1.08rem;">${esc(m.menuName)}</div>
            <div class="small text-muted">${esc(m.subtitle)}</div>
          </div>
          ${statusBadge(m.liveStatus, m.liveStatusLabel)}
        </div>
        <div class="small fw-600" style="color:var(--navy-700);">
          ${m.alwaysAvailable ? 'Open All Day • Eligible in Every Pickup Slot' : `${esc(m.startTimeDisplay)} – ${esc(m.endTimeDisplay)} (IST)`}
        </div>
        <div class="small text-muted">${m.items.length} dishes • Token prefix <strong>${esc(m.tokenPrefix)}</strong></div>
        <div class="mt-1">
          <button class="btn btn-navy btn-sm" onclick="StudentApp.openMenu('${esc(m.menuCode)}')">Browse ${esc(m.menuName)} →</button>
        </div>
      </div>`).join('');

    target.innerHTML = `
      <div class="alert alert-info d-flex justify-between align-center flex-wrap gap-2">
        <span><strong>Campus Update:</strong> ${esc(state.profile.announcement || 'Welcome to BNMIT Smart Cafe!')}</span>
        <span class="small fw-700">IST: ${esc(state.overview.serverTimeDisplay)} • ${state.overview.cafeOpenNow ? 'Cafe Open' : 'Pre-Orders Open'}</span>
      </div>

      ${activeOrder ? `
      <div class="card mb-3" style="border-left:5px solid var(--orange-500); background:linear-gradient(90deg,#fff7ed,#ffffff);">
        <div class="d-flex justify-between align-center flex-wrap gap-3">
          <div>
            <div class="small fw-700 text-muted">ACTIVE ORDER STATUS</div>
            <div class="d-flex align-center gap-2 mt-1 flex-wrap">
              <span class="token-pill">${esc(activeOrder.tokenNumber)}</span>
              ${statusBadge(activeOrder.status, activeOrder.statusLabel)}
              <span class="fw-700">${esc(activeOrder.serviceDateDisplay)} • ${esc(activeOrder.slotWindowDisplay)}</span>
            </div>
            <div class="small text-muted mt-1">${activeOrder.items.map(i => `${i.quantity}× ${esc(i.name)}`).join(', ')}</div>
          </div>
          <div class="d-flex gap-2">
            <button class="btn btn-outline btn-sm" onclick="StudentApp.showQrModal(${activeOrder.orderId})">View QR</button>
            <button class="btn btn-primary btn-sm" onclick="StudentApp.goTo('track')">Track Live</button>
          </div>
        </div>
      </div>` : ''}

      <div class="d-flex justify-between align-center mb-2">
        <h3 class="card-title" style="font-size:1.15rem;">Today's Menus &amp; Pre-Ordering</h3>
        <button class="btn btn-primary btn-sm" onclick="StudentApp.goTo('menu')">Explore Full Menu</button>
      </div>
      <div class="grid-3 mb-4">${menuCards}</div>

      <div class="d-flex justify-between align-center mb-2">
        <h3 class="card-title" style="font-size:1.15rem;">Campus Favorites</h3>
        <span class="small text-muted">Morning South Indian • Lunch Specials • Always-Available Snacks</span>
      </div>
      <div class="grid-auto mb-4">
        ${featured.slice(0, 8).map(itemCardHtml).join('')}
      </div>

      <div class="card">
        <div class="card-header">
          <h3 class="card-title">Recent Orders</h3>
          <button class="btn btn-outline btn-sm" onclick="StudentApp.goTo('orders')">View All Orders</button>
        </div>
        ${state.orders.length === 0 ? '<div class="text-muted small">No orders yet. Pick your favorite dish to skip the queue!</div>' : `
          <div class="table-wrap">
            <table class="data-table">
              <thead><tr><th>Token</th><th>Date &amp; Slot</th><th>Items</th><th>Total</th><th>Status</th><th></th></tr></thead>
              <tbody>
                ${state.orders.slice(0, 5).map(o => `
                  <tr>
                    <td><span class="token-pill" style="font-size:0.86rem; padding:4px 10px;">${esc(o.tokenNumber)}</span></td>
                    <td>${esc(o.serviceDateDisplay)}<div class="small text-muted">${esc(o.slotWindowDisplay)}</div></td>
                    <td>${o.items.map(i => `${i.quantity}× ${esc(i.name)}`).join(', ')}</td>
                    <td class="fw-700">${money(o.totalAmount)}</td>
                    <td>${statusBadge(o.status, o.statusLabel)}</td>
                    <td><button class="btn btn-outline btn-sm" onclick="StudentApp.showQrModal(${o.orderId})">QR</button></td>
                  </tr>`).join('')}
              </tbody>
            </table>
          </div>`}
      </div>`;
  }

  function itemCardHtml(item) {
    const cartRow = state.cart.items.find(c => c.foodId === item.foodId);
    const inCartQty = cartRow ? cartRow.quantity : 0;
    const isSnacks = (item.menuCodes || []).includes('SNACKS');
    return `
      <div class="food-card ${item.availability ? '' : 'unavailable'}">
        <div class="food-card-img">
          <img src="${esc(item.imageUrl || '/images/dish-snacks.svg')}" alt="${esc(item.name)}" loading="lazy">
          <div class="food-card-badges">
            ${!item.availability ? '<span class="badge badge-danger">Out of Stock</span>' : ''}
            ${isSnacks ? '<span class="badge badge-success">Always Available</span>' : ''}
            ${item.featured && item.availability && !isSnacks ? '<span class="badge badge-orange">Popular</span>' : ''}
          </div>
        </div>
        <div class="food-card-body">
          <div class="d-flex align-center gap-1">
            <span class="badge-veg" title="Vegetarian"></span>
            <h4 class="food-card-title">${esc(item.name)}</h4>
          </div>
          <div class="small text-muted fw-600 mt-1">${esc(item.categoryName)} • ~${item.prepTimeMinutes} min</div>
          <p class="food-card-desc">${esc(item.description)}</p>
          <div class="food-card-footer">
            <span class="price">${money(item.price)}</span>
            ${!item.availability
              ? '<button class="btn btn-outline btn-sm" disabled>Unavailable</button>'
              : inCartQty > 0
                ? `<div class="qty-control">
                     <button onclick="StudentApp.changeQty(${item.foodId}, ${inCartQty - 1})">−</button>
                     <span>${inCartQty}</span>
                     <button onclick="StudentApp.changeQty(${item.foodId}, ${inCartQty + 1})">+</button>
                   </div>`
                : `<button class="btn btn-primary btn-sm" onclick="StudentApp.addToCart(${item.foodId})">+ Add</button>`
            }
          </div>
        </div>
      </div>`;
  }

  function renderMenuExplorer() {
    const tabsEl = document.getElementById('menu-tabs');
    const catsEl = document.getElementById('category-filters');
    const gridEl = document.getElementById('menu-items-grid');
    const bannerEl = document.getElementById('menu-status-banner');
    if (!tabsEl || !gridEl || !state.overview) return;

    const menus = state.overview.menus || [];
    tabsEl.innerHTML = [
      `<button class="pill-btn ${state.selectedMenuCode === 'ALL' ? 'active' : ''}" onclick="StudentApp.filterMenu('ALL')">All Menus</button>`,
      ...menus.map(m => `
        <button class="pill-btn ${state.selectedMenuCode === m.menuCode ? 'active' : ''}" onclick="StudentApp.filterMenu('${esc(m.menuCode)}')">
          ${esc(m.menuName)} ${m.alwaysAvailable ? '★' : ''}
        </button>`)
    ].join('');

    const activeMenu = menus.find(m => m.menuCode === state.selectedMenuCode);
    if (bannerEl) {
      if (activeMenu) {
        bannerEl.innerHTML = `
          <div class="card mb-3 d-flex justify-between align-center flex-wrap gap-2" style="background:var(--navy-900); color:#fff; border:0;">
            <div>
              <div class="fw-800" style="font-size:1.1rem;">${esc(activeMenu.menuName)} — ${esc(activeMenu.subtitle)}</div>
              <div class="small" style="color:#dbeafe;">
                ${activeMenu.alwaysAvailable
                  ? 'Available ALL DAY! You can add snacks to Morning, Lunch, or Evening orders.'
                  : `Serving window: ${esc(activeMenu.startTimeDisplay)} – ${esc(activeMenu.endTimeDisplay)} IST • Pre-order available for upcoming slots!`}
              </div>
            </div>
            ${statusBadge(activeMenu.liveStatus, activeMenu.liveStatusLabel)}
          </div>`;
      } else {
        bannerEl.innerHTML = '';
      }
    }

    const itemMap = new Map();
    menus.forEach(m => {
      if (state.selectedMenuCode !== 'ALL' && m.menuCode !== state.selectedMenuCode) return;
      m.items.forEach(i => itemMap.set(i.foodId, i));
    });
    const scopedItems = Array.from(itemMap.values());
    const catNames = Array.from(new Set(scopedItems.map(i => i.categoryName)));
    if (state.selectedCategory !== 'ALL' && !catNames.includes(state.selectedCategory)) {
      state.selectedCategory = 'ALL';
    }

    if (catsEl) {
      catsEl.innerHTML = [
        `<button class="pill-btn ${state.selectedCategory === 'ALL' ? 'active' : ''}" onclick="StudentApp.filterCategory('ALL')">All Categories</button>`,
        ...catNames.map(c => `<button class="pill-btn ${state.selectedCategory === c ? 'active' : ''}" onclick="StudentApp.filterCategory('${esc(c)}')">${esc(c)}</button>`)
      ].join('');
    }

    const q = state.searchQuery.trim().toLowerCase();
    const filtered = scopedItems.filter(i => {
      if (state.selectedCategory !== 'ALL' && i.categoryName !== state.selectedCategory) return false;
      if (q && !(i.name.toLowerCase().includes(q) || (i.description || '').toLowerCase().includes(q) || (i.categoryName || '').toLowerCase().includes(q))) {
        return false;
      }
      return true;
    });

    gridEl.innerHTML = filtered.length === 0
      ? '<div class="card text-center text-muted" style="grid-column:1/-1; padding:36px;">No dishes match your search. Try another filter.</div>'
      : filtered.map(itemCardHtml).join('');
  }

  async function addToCart(foodId) {
    try {
      state.cart = await apiFetch('/api/student/cart/items', { method: 'POST', body: { foodId, quantity: 1 } });
      updateBadges();
      renderMenuExplorer();
      renderHome();
      renderCart();
      toast('Added to cart', 'success');
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function changeQty(foodId, nextQty) {
    try {
      if (nextQty <= 0) {
        state.cart = await apiFetch('/api/student/cart/items/' + foodId, { method: 'DELETE' });
      } else {
        state.cart = await apiFetch('/api/student/cart/items/' + foodId, { method: 'PUT', body: { quantity: nextQty } });
      }
      updateBadges();
      renderMenuExplorer();
      renderHome();
      renderCart();
      if (state.activeSection === 'cart') await loadSlots();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function loadSlots() {
    if (!state.selectedDate) return;
    const menuFilter = (state.cart.requiredMenuCode && state.cart.requiredMenuCode !== 'MIXED')
      ? state.cart.requiredMenuCode : 'ANY';
    try {
      state.slots = await apiFetch(`/api/student/slots?date=${encodeURIComponent(state.selectedDate)}&menuCode=${encodeURIComponent(menuFilter)}`);
      if (!state.slots.some(s => s.slotId === state.selectedSlotId && s.eligibleNow)) {
        const firstOpen = state.slots.find(s => s.eligibleNow);
        state.selectedSlotId = firstOpen ? firstOpen.slotId : null;
      }
      renderCartSlots();
    } catch (err) {
      toast('Could not load pickup slots: ' + err.message, 'error');
    }
  }

  function renderCart() {
    const itemsEl = document.getElementById('cart-items-box');
    const summaryEl = document.getElementById('cart-summary-box');
    const hintEl = document.getElementById('cart-menu-hint');
    if (!itemsEl || !summaryEl) return;

    if (hintEl) {
      hintEl.className = 'alert ' + (state.cart.hasMixedTimedMenus ? 'alert-warning' : 'alert-info');
      hintEl.textContent = state.cart.requiredMenuHint || '';
    }

    if (!state.cart.items || state.cart.items.length === 0) {
      itemsEl.innerHTML = `
        <div class="card text-center" style="padding:40px;">
          <h3 class="card-title mb-2">Your cart is empty</h3>
          <p class="text-muted small mb-3">Browse Morning South Indian classics, Lunch specials, or Always-Available Snacks.</p>
          <button class="btn btn-primary" onclick="StudentApp.goTo('menu')">Browse Menu</button>
        </div>`;
      summaryEl.innerHTML = '<div class="text-muted small">Add items to see your pickup slot &amp; payment summary.</div>';
      return;
    }

    itemsEl.innerHTML = state.cart.items.map(item => `
      <div class="card mb-2 d-flex justify-between align-center flex-wrap gap-2">
        <div class="d-flex align-center gap-2">
          <img src="${esc(item.imageUrl || '/images/dish-snacks.svg')}" alt="" style="width:68px; height:48px; object-fit:cover; border-radius:8px;">
          <div>
            <div class="fw-700" style="color:var(--navy-900);">${esc(item.name)}</div>
            <div class="small text-muted">${money(item.unitPrice)} each • ${esc(item.categoryName)} ${!item.available ? '<span class="badge badge-danger">Unavailable</span>' : ''}</div>
          </div>
        </div>
        <div class="d-flex align-center gap-3">
          <div class="qty-control">
            <button onclick="StudentApp.changeQty(${item.foodId}, ${item.quantity - 1})">−</button>
            <span>${item.quantity}</span>
            <button onclick="StudentApp.changeQty(${item.foodId}, ${item.quantity + 1})">+</button>
          </div>
          <div class="fw-800" style="min-width:64px; text-align:right;">${money(item.lineTotal)}</div>
          <button class="btn btn-outline btn-sm" onclick="StudentApp.changeQty(${item.foodId}, 0)">✕</button>
        </div>
      </div>`).join('');

    const daysAhead = state.profile ? (state.profile.preOrderDaysAhead || 2) : 2;
    const dateBtns = [];
    const base = new Date((state.profile?.today || new Date().toISOString().slice(0, 10)) + 'T00:00:00');
    for (let i = 0; i <= daysAhead; i++) {
      const d = new Date(base);
      d.setDate(base.getDate() + i);
      const iso = d.toISOString().slice(0, 10);
      const label = i === 0 ? 'Today' : i === 1 ? 'Tomorrow' : d.toLocaleDateString('en-IN', { weekday: 'short', day: '2-digit', month: 'short' });
      dateBtns.push(`<button class="pill-btn ${state.selectedDate === iso ? 'active' : ''}" onclick="StudentApp.selectDate('${iso}')">${esc(label)}</button>`);
    }

    summaryEl.innerHTML = `
      <div class="d-flex justify-between mb-2"><span class="text-muted">Total Items</span><strong>${state.cart.totalQuantity}</strong></div>
      <div class="d-flex justify-between mb-3" style="font-size:1.15rem;"><span class="fw-700">Total Payable</span><strong style="color:var(--navy-900);">${money(state.cart.totalAmount)}</strong></div>
      <div class="form-group">
        <label class="form-label">Pickup Date</label>
        <div class="pill-group">${dateBtns.join('')}</div>
      </div>
      <div class="form-group">
        <label class="form-label">Pickup Time Slot (Live Capacity)</label>
        <div id="checkout-slot-grid" class="slot-grid"></div>
      </div>
      <div class="form-group">
        <label class="form-label" for="payment-method-select">Payment Mode</label>
        <select id="payment-method-select" class="form-control">
          <option value="PAY_AT_COUNTER">Pay at Counter (Cash / UPI on pickup)</option>
          <option value="UPI_SIMULATED">UPI Instant (Demo Payment)</option>
          <option value="CAMPUS_WALLET">BNMIT Campus Wallet (Demo)</option>
        </select>
      </div>
      <div class="form-group">
        <label class="form-label" for="special-instructions">Special Instructions (Optional)</label>
        <textarea id="special-instructions" class="form-control" rows="2" placeholder="e.g., Less spicy, extra chutney, no onion"></textarea>
      </div>
      <button class="btn btn-primary btn-lg w-100" id="place-order-btn" ${state.cart.hasMixedTimedMenus ? 'disabled' : ''} onclick="StudentApp.placeOrder()">
        Confirm Order &amp; Generate Token →
      </button>
      <div class="small text-muted text-center mt-2">Prices &amp; slot capacity are re-verified on the server atomically.</div>`;

    renderCartSlots();
  }

  function renderCartSlots() {
    const grid = document.getElementById('checkout-slot-grid');
    if (!grid) return;
    if (!state.slots || state.slots.length === 0) {
      grid.innerHTML = '<div class="small text-muted">No pickup slots available for this date. Try selecting Tomorrow.</div>';
      return;
    }
    grid.innerHTML = state.slots.map(s => {
      const usedPct = s.capacity === 0 ? 100 : Math.min(100, Math.round((s.reservedCount / s.capacity) * 100));
      const barCls = s.full ? 'full' : (s.remainingCapacity <= 5 ? 'warn' : '');
      const selected = s.slotId === state.selectedSlotId;
      return `
        <button type="button" class="slot-card ${selected ? 'selected' : ''} ${s.eligibleNow ? '' : 'disabled'}"
                ${s.eligibleNow ? `onclick="StudentApp.selectSlot(${s.slotId})"` : 'disabled'}>
          <div class="d-flex justify-between align-center">
            <span class="fw-700 small" style="color:var(--navy-900);">${esc(s.windowDisplay)}</span>
          </div>
          <div class="small text-muted mt-1">${esc(s.menuName)} • Token ${esc(s.tokenPrefix)}xxx</div>
          <div class="d-flex justify-between align-center mt-1 small">
            <span class="${s.full || s.deadlinePassed ? 'text-muted' : 'fw-600'}">${s.remainingCapacity}/${s.capacity} left</span>
            <span class="badge ${s.eligibleNow ? (s.remainingCapacity <= 5 ? 'badge-warning' : 'badge-success') : 'badge-danger'}">${esc(s.statusLabel)}</span>
          </div>
          <div class="capacity-bar ${barCls}"><span style="width:${usedPct}%"></span></div>
        </button>`;
    }).join('');
  }

  async function placeOrder() {
    if (!state.selectedSlotId) {
      toast('Please select an available pickup time slot.', 'error');
      return;
    }
    const btn = document.getElementById('place-order-btn');
    if (btn) { btn.disabled = true; btn.textContent = 'Confirming order...'; }
    try {
      const paymentMethod = document.getElementById('payment-method-select')?.value || 'PAY_AT_COUNTER';
      const specialInstructions = document.getElementById('special-instructions')?.value || '';
      const order = await apiFetch('/api/student/orders', {
        method: 'POST',
        body: { slotId: state.selectedSlotId, paymentMethod, specialInstructions }
      });
      state.cart = await apiFetch('/api/student/cart');
      await refreshOrdersAndNotifs();
      await loadSlots();
      renderCart();
      renderMenuExplorer();
      toast(`Order confirmed! Token ${order.tokenNumber}`, 'success');
      showQrModal(order.orderId, true);
      switchSection('track');
    } catch (err) {
      toast(err.message, 'error');
      await loadSlots();
    } finally {
      if (btn) { btn.disabled = false; btn.textContent = 'Confirm Order & Generate Token →'; }
    }
  }

  function renderOrders() {
    const box = document.getElementById('orders-list-box');
    const tabs = document.getElementById('order-filter-tabs');
    if (!box || !tabs) return;
    const filters = [
      ['ACTIVE', 'Active'],
      ['PREORDER', 'Upcoming Pre-Orders'],
      ['COMPLETED', 'Completed'],
      ['CANCELLED', 'Cancelled / Rejected']
    ];
    tabs.innerHTML = filters.map(([k, lbl]) => `
      <button class="pill-btn ${state.orderFilter === k ? 'active' : ''}" onclick="StudentApp.setOrderFilter('${k}')">${lbl}</button>
    `).join('');

    const filtered = state.orders.filter(o => {
      if (state.orderFilter === 'ACTIVE') return ['PENDING_CONFIRMATION', 'ACCEPTED', 'PREPARING', 'READY_FOR_PICKUP'].includes(o.status);
      if (state.orderFilter === 'PREORDER') return o.orderType === 'Pre-Order' && ['PENDING_CONFIRMATION', 'ACCEPTED', 'PREPARING', 'READY_FOR_PICKUP'].includes(o.status);
      if (state.orderFilter === 'COMPLETED') return o.status === 'COLLECTED';
      return ['CANCELLED', 'REJECTED', 'REFUND_PENDING', 'REFUNDED'].includes(o.status);
    });

    if (filtered.length === 0) {
      box.innerHTML = '<div class="card text-center text-muted" style="padding:36px;">No orders in this category.</div>';
      return;
    }

    box.innerHTML = filtered.map(o => `
      <div class="card mb-3">
        <div class="d-flex justify-between align-center flex-wrap gap-2">
          <div class="d-flex align-center gap-2 flex-wrap">
            <span class="token-pill">${esc(o.tokenNumber)}</span>
            <div>
              <div class="fw-700" style="color:var(--navy-900);">${esc(o.orderCode)} <span class="badge badge-navy">${esc(o.orderType)}</span></div>
              <div class="small text-muted">${esc(o.menuName)} • Pickup: ${esc(o.serviceDateDisplay)} (${esc(o.slotWindowDisplay)})</div>
            </div>
          </div>
          <div class="d-flex align-center gap-2">${statusBadge(o.status, o.statusLabel)} <strong class="price">${money(o.totalAmount)}</strong></div>
        </div>
        <div class="mt-2 small" style="padding:10px 12px; background:#f8fafc; border-radius:8px;">
          ${o.items.map(i => `<span class="fw-600">${i.quantity}× ${esc(i.name)}</span> (${money(i.lineTotal)})`).join(' • ')}
          ${o.specialInstructions ? `<div class="text-muted mt-1"><em>Note: ${esc(o.specialInstructions)}</em></div>` : ''}
          ${o.rejectionReason ? `<div style="color:var(--danger);" class="mt-1"><strong>Rejected:</strong> ${esc(o.rejectionReason)}</div>` : ''}
          ${o.cancellationReason ? `<div style="color:var(--danger);" class="mt-1"><strong>Cancelled:</strong> ${esc(o.cancellationReason)}</div>` : ''}
        </div>
        <div class="d-flex justify-between align-center flex-wrap gap-2 mt-2">
          <span class="small text-muted">Placed: ${esc(o.placedAtDisplay)} • ${esc(o.paymentMethodLabel)} (${esc(o.paymentStatus)})</span>
          <div class="d-flex gap-2">
            <button class="btn btn-outline btn-sm" onclick="StudentApp.showQrModal(${o.orderId})">Token &amp; QR</button>
            <button class="btn btn-navy btn-sm" onclick="StudentApp.goTo('track')">Track</button>
            ${o.cancellable ? `<button class="btn btn-danger btn-sm" onclick="StudentApp.cancelOrder(${o.orderId})">Cancel Order</button>` : ''}
          </div>
        </div>
      </div>`).join('');
  }

  function renderTrack() {
    const box = document.getElementById('track-orders-box');
    if (!box) return;
    const active = state.orders.filter(o => !['COLLECTED', 'REJECTED', 'CANCELLED', 'REFUNDED'].includes(o.status));
    if (active.length === 0) {
      box.innerHTML = '<div class="card text-center text-muted" style="padding:40px;">No active orders to track right now. Place an order to watch live kitchen status!</div>';
      return;
    }
    const steps = ['PENDING_CONFIRMATION', 'ACCEPTED', 'PREPARING', 'READY_FOR_PICKUP', 'COLLECTED'];
    const labels = ['Pending', 'Accepted', 'Preparing', 'Ready', 'Collected'];

    box.innerHTML = active.map(o => {
      const idx = steps.indexOf(o.status);
      return `
        <div class="card mb-3">
          <div class="d-flex justify-between align-center flex-wrap gap-2 mb-2">
            <div class="d-flex align-center gap-2">
              <span class="token-pill lg">${esc(o.tokenNumber)}</span>
              <div>
                <div class="fw-800" style="color:var(--navy-900); font-size:1.08rem;">${esc(o.menuName)} • ${esc(o.slotWindowDisplay)}</div>
                <div class="small text-muted">${esc(o.serviceDateDisplay)} • ${esc(o.orderCode)}</div>
              </div>
            </div>
            <div class="d-flex gap-2 align-center">
              ${statusBadge(o.status, o.statusLabel)}
              <button class="btn btn-outline btn-sm" onclick="StudentApp.showQrModal(${o.orderId})">Show QR</button>
            </div>
          </div>
          <div class="timeline">
            ${steps.map((s, i) => `
              <div class="timeline-step ${i < idx ? 'done' : (i === idx ? 'current' : '')}">
                <div class="timeline-dot">${i < idx ? '✓' : (i + 1)}</div>
                <div>${labels[i]}</div>
              </div>`).join('')}
          </div>
          <div class="small text-muted mt-2">
            Items: ${o.items.map(i => `${i.quantity}× ${esc(i.name)}`).join(', ')} • Total: <strong>${money(o.totalAmount)}</strong>
          </div>
        </div>`;
    }).join('');
  }

  function showQrModal(orderId, justPlaced = false) {
    const o = state.orders.find(x => x.orderId === orderId);
    if (!o) return;
    openModal(justPlaced ? 'Order Confirmed! 🎉' : 'Pickup Token & QR Code', `
      <div class="text-center">
        <div class="small text-muted fw-700">SHOW THIS AT THE BNMIT CAFE COUNTER</div>
        <div class="mt-2"><span class="token-pill lg">${esc(o.tokenNumber)}</span></div>
        <div class="mt-3" style="display:flex; justify-content:center;">
          <img src="/api/student/tokens/${o.orderId}/qr" alt="QR Code" style="width:200px; height:200px; border:2px solid var(--border); border-radius:12px; padding:8px; background:#fff;">
        </div>
        <div class="mt-2 fw-700">${esc(o.serviceDateDisplay)} • ${esc(o.slotWindowDisplay)}</div>
        <div class="small text-muted">${esc(o.orderCode)} • ${statusBadge(o.status, o.statusLabel)}</div>
        <div class="small mt-2" style="background:#f8fafc; padding:10px; border-radius:8px; text-align:left;">
          ${o.items.map(i => `<div class="d-flex justify-between"><span>${i.quantity}× ${esc(i.name)}</span><strong>${money(i.lineTotal)}</strong></div>`).join('')}
          <div class="d-flex justify-between mt-1" style="border-top:1px solid var(--border); padding-top:6px;">
            <strong>Total</strong><strong>${money(o.totalAmount)}</strong>
          </div>
        </div>
      </div>`);
  }

  async function cancelOrder(orderId) {
    const reason = prompt('Optional reason for cancelling this order:', 'Schedule changed');
    if (reason === null) return;
    try {
      await apiFetch(`/api/student/orders/${orderId}/cancel`, { method: 'POST', body: { reason } });
      toast('Order cancelled and slot capacity released.', 'success');
      await refreshOrdersAndNotifs();
      await loadSlots();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  function renderSupport() {
    const orderSel = document.getElementById('ticket-order-select');
    if (orderSel) {
      orderSel.innerHTML = '<option value="">None (General Enquiry)</option>' +
        state.orders.map(o => `<option value="${o.orderId}">${esc(o.tokenNumber)} — ${esc(o.orderCode)} (${esc(o.serviceDateDisplay)})</option>`).join('');
    }
    const listEl = document.getElementById('student-tickets-list');
    if (!listEl) return;
    if (state.tickets.length === 0) {
      listEl.innerHTML = '<div class="text-muted small">No support tickets raised yet.</div>';
      return;
    }
    listEl.innerHTML = state.tickets.map(t => `
      <div class="card mb-2">
        <div class="d-flex justify-between align-center flex-wrap gap-2">
          <div>
            <strong>${esc(t.ticketCode)}</strong> — ${esc(t.subject)}
            <div class="small text-muted">${esc(t.categoryLabel)} ${t.tokenNumber ? '• Token ' + esc(t.tokenNumber) : ''} • ${esc(t.updatedAtDisplay)}</div>
          </div>
          ${statusBadge(t.status, t.statusLabel)}
        </div>
        <div class="mt-2">
          ${t.messages.map(m => `
            <div class="msg-bubble ${m.senderRole !== 'STUDENT' ? 'staff' : ''}">
              <div class="small fw-700">${esc(m.senderName)} <span class="text-muted">(${esc(m.senderRole)}) • ${esc(m.createdAtDisplay)}</span></div>
              <div>${esc(m.message)}</div>
            </div>`).join('')}
        </div>
        ${t.status !== 'CLOSED' ? `
          <div class="d-flex gap-2 mt-2">
            <input class="form-control" id="reply-input-${t.ticketId}" placeholder="Write a follow-up message...">
            <button class="btn btn-navy btn-sm" onclick="StudentApp.replyTicket(${t.ticketId})">Send</button>
          </div>` : ''}
      </div>`).join('');
  }

  async function submitTicket(e) {
    e.preventDefault();
    const orderIdRaw = document.getElementById('ticket-order-select').value;
    const category = document.getElementById('ticket-category').value;
    const subject = document.getElementById('ticket-subject').value;
    const description = document.getElementById('ticket-description').value;
    try {
      await apiFetch('/api/student/tickets', {
        method: 'POST',
        body: { orderId: orderIdRaw ? Number(orderIdRaw) : null, category, subject, description }
      });
      e.target.reset();
      toast('Support ticket submitted!', 'success');
      await refreshOrdersAndNotifs();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  async function replyTicket(ticketId) {
    const input = document.getElementById('reply-input-' + ticketId);
    const message = input?.value?.trim();
    if (!message) return;
    try {
      await apiFetch(`/api/student/tickets/${ticketId}/messages`, { method: 'POST', body: { message } });
      input.value = '';
      toast('Reply sent.', 'success');
      await refreshOrdersAndNotifs();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  function renderNotifications() {
    const el = document.getElementById('notifications-list');
    if (!el) return;
    if (state.notifications.length === 0) {
      el.innerHTML = '<div class="card text-center text-muted" style="padding:36px;">You are all caught up!</div>';
      return;
    }
    el.innerHTML = state.notifications.map(n => `
      <div class="card mb-2 d-flex justify-between align-center flex-wrap gap-2" style="${n.read ? '' : 'border-left:4px solid var(--orange-500); background:#fff7ed;'}">
        <div>
          <div class="fw-700" style="color:var(--navy-900);">${esc(n.title)} ${!n.read ? '<span class="badge badge-orange">New</span>' : ''}</div>
          <div class="small">${esc(n.message)}</div>
          <div class="small text-muted mt-1">${esc(n.createdAtDisplay)}</div>
        </div>
        ${!n.read ? `<button class="btn btn-outline btn-sm" onclick="StudentApp.markRead(${n.notificationId})">Mark Read</button>` : ''}
      </div>`).join('');
  }

  async function markRead(id) {
    await apiFetch(`/api/student/notifications/${id}/read`, { method: 'POST' });
    await refreshOrdersAndNotifs();
  }

  async function markAllRead() {
    await apiFetch('/api/student/notifications/read-all', { method: 'POST' });
    await refreshOrdersAndNotifs();
  }

  function renderProfile() {
    if (!state.profile) return;
    const setVal = (id, v) => { const el = document.getElementById(id); if (el) el.value = v || ''; };
    setVal('prof-name', state.profile.fullName);
    setVal('prof-email', state.profile.email);
    setVal('prof-usn', state.profile.usn);
    setVal('prof-dept', state.profile.department);
    setVal('prof-phone', state.profile.phone);
    const vBadge = document.getElementById('prof-verified-badge');
    if (vBadge) {
      vBadge.innerHTML = state.profile.emailVerified
        ? '<span class="badge badge-success">College Email Verified</span>'
        : '<span class="badge badge-warning">Pending Email Verification</span>';
    }
  }

  async function saveProfile(e) {
    e.preventDefault();
    try {
      state.profile = await apiFetch('/api/student/profile', {
        method: 'PUT',
        body: {
          fullName: document.getElementById('prof-name').value,
          department: document.getElementById('prof-dept').value,
          phone: document.getElementById('prof-phone').value
        }
      });
      toast('Profile updated!', 'success');
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  window.StudentApp = {
    goTo: switchSection,
    openMenu: (code) => { state.selectedMenuCode = code; state.selectedCategory = 'ALL'; renderMenuExplorer(); switchSection('menu'); },
    filterMenu: (code) => { state.selectedMenuCode = code; state.selectedCategory = 'ALL'; renderMenuExplorer(); },
    filterCategory: (cat) => { state.selectedCategory = cat; renderMenuExplorer(); },
    onSearch: (q) => { state.searchQuery = q; renderMenuExplorer(); },
    addToCart,
    changeQty,
    selectDate: async (iso) => { state.selectedDate = iso; renderCart(); await loadSlots(); },
    selectSlot: (slotId) => { state.selectedSlotId = slotId; renderCartSlots(); },
    placeOrder,
    setOrderFilter: (f) => { state.orderFilter = f; renderOrders(); },
    showQrModal,
    cancelOrder,
    submitTicket,
    replyTicket,
    markRead,
    markAllRead,
    saveProfile
  };

  document.addEventListener('DOMContentLoaded', init);
})();
