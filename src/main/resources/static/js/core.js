/* BNMIT Smart Cafe - Core UI & API Helpers */
window.CafeCore = (function () {
  function getCsrf() {
    const tokenMeta = document.querySelector('meta[name="_csrf"]');
    const headerMeta = document.querySelector('meta[name="_csrf_header"]');
    return {
      token: tokenMeta ? tokenMeta.getAttribute('content') : null,
      header: headerMeta ? headerMeta.getAttribute('content') : 'X-CSRF-TOKEN'
    };
  }

  async function apiFetch(url, options = {}) {
    const opts = {
      credentials: 'same-origin',
      headers: {
        'Accept': 'application/json',
        ...(options.headers || {})
      },
      ...options
    };
    const method = (opts.method || 'GET').toUpperCase();
    if (method !== 'GET' && method !== 'HEAD') {
      const csrf = getCsrf();
      if (csrf.token) {
        opts.headers[csrf.header] = csrf.token;
      }
      if (opts.body && typeof opts.body !== 'string' && !(opts.body instanceof FormData)) {
        opts.headers['Content-Type'] = 'application/json';
        opts.body = JSON.stringify(opts.body);
      }
    }
    const resp = await fetch(url, opts);
    const contentType = resp.headers.get('content-type') || '';
    const data = contentType.includes('application/json') ? await resp.json() : await resp.text();
    if (!resp.ok) {
      const msg = (data && data.message) ? data.message : (`Request failed (${resp.status})`);
      throw new Error(msg);
    }
    return data;
  }

  function esc(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function money(value) {
    const num = Number(value ?? 0);
    return '₹' + num.toFixed(num % 1 === 0 ? 0 : 2);
  }

  function toast(message, type = 'info') {
    let container = document.getElementById('toast-container');
    if (!container) {
      container = document.createElement('div');
      container.id = 'toast-container';
      container.className = 'toast-container';
      document.body.appendChild(container);
    }
    const el = document.createElement('div');
    el.className = 'toast ' + type;
    el.textContent = message;
    container.appendChild(el);
    setTimeout(() => {
      el.style.opacity = '0';
      el.style.transition = 'opacity 0.25s ease';
      setTimeout(() => el.remove(), 260);
    }, 3600);
  }

  function statusBadge(status, label) {
    const map = {
      PENDING_CONFIRMATION: 'badge-warning',
      ACCEPTED: 'badge-info',
      PREPARING: 'badge-orange',
      READY_FOR_PICKUP: 'badge-success',
      COLLECTED: 'badge-navy',
      REJECTED: 'badge-danger',
      CANCELLED: 'badge-danger',
      REFUND_PENDING: 'badge-warning',
      REFUNDED: 'badge-navy',
      OPEN: 'badge-warning',
      ASSIGNED: 'badge-info',
      IN_PROGRESS: 'badge-orange',
      RESOLVED: 'badge-success',
      CLOSED: 'badge-navy',
      ALWAYS_AVAILABLE: 'badge-success',
      ACTIVE: 'badge-success',
      UPCOMING: 'badge-warning',
      DISABLED: 'badge-danger'
    };
    const cls = map[status] || 'badge-navy';
    return `<span class="badge ${cls}">${esc(label || status)}</span>`;
  }

  function openModal(title, htmlContent) {
    closeModal();
    const backdrop = document.createElement('div');
    backdrop.id = 'cafe-modal';
    backdrop.className = 'modal-backdrop';
    backdrop.innerHTML = `
      <div class="modal-box" role="dialog" aria-modal="true">
        <div class="card-header" style="margin-bottom:12px;">
          <h3 class="card-title" style="font-size:1.15rem;">${esc(title)}</h3>
          <button type="button" class="btn btn-outline btn-sm" id="cafe-modal-close">✕</button>
        </div>
        <div id="cafe-modal-body">${htmlContent}</div>
      </div>`;
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) closeModal();
    });
    document.body.appendChild(backdrop);
    document.getElementById('cafe-modal-close').onclick = closeModal;
    return backdrop;
  }

  function closeModal() {
    const m = document.getElementById('cafe-modal');
    if (m) m.remove();
  }

  function startIstClock(targetId) {
    const el = document.getElementById(targetId);
    if (!el) return;
    const fmt = new Intl.DateTimeFormat('en-IN', {
      timeZone: 'Asia/Kolkata',
      weekday: 'short',
      day: '2-digit',
      month: 'short',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: true
    });
    const tick = () => { el.textContent = fmt.format(new Date()) + ' IST'; };
    tick();
    setInterval(tick, 1000);
  }

  function wireSidebarToggle() {
    const btn = document.getElementById('mobile-menu-btn');
    const sidebar = document.querySelector('.sidebar');
    if (btn && sidebar) {
      btn.addEventListener('click', () => sidebar.classList.toggle('open'));
    }
  }

  return { apiFetch, esc, money, toast, statusBadge, openModal, closeModal, startIstClock, wireSidebarToggle };
})();
