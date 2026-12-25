/* Zero-dependency crisp SVG bar charts for BNMIT Smart Cafe Admin Analytics */
window.CafeCharts = (function () {
  function esc(s) {
    return String(s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  function barChart(containerId, items, valueKey, labelKey, opts = {}) {
    const el = document.getElementById(containerId);
    if (!el) return;
    if (!items || items.length === 0) {
      el.innerHTML = '<div class="text-muted small text-center" style="padding:28px;">No data available yet.</div>';
      return;
    }
    const maxVal = Math.max(1, ...items.map(i => Number(i[valueKey] || 0)));
    const barColor = opts.color || '#f97316';
    const fmt = opts.format || (v => v);

    const rows = items.map(item => {
      const val = Number(item[valueKey] || 0);
      const pct = Math.max(2, Math.round((val / maxVal) * 100));
      const label = esc(item[labelKey]);
      const sub = opts.subKey ? `<span class="text-muted small"> • ${esc(item[opts.subKey])}</span>` : '';
      return `
        <div style="margin-bottom:12px;">
          <div class="d-flex justify-between align-center small mb-1" style="gap:8px;">
            <span class="fw-600" style="color:#0f2744; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${label}${sub}</span>
            <span class="fw-700" style="color:#0f2744; white-space:nowrap;">${esc(fmt(val, item))}</span>
          </div>
          <div style="height:10px; background:#e2e8f0; border-radius:999px; overflow:hidden;">
            <div style="height:100%; width:${pct}%; background:${barColor}; border-radius:999px; transition:width 0.3s ease;"></div>
          </div>
        </div>`;
    }).join('');
    el.innerHTML = rows;
  }

  function verticalTrendChart(containerId, items) {
    const el = document.getElementById(containerId);
    if (!el) return;
    if (!items || items.length === 0) {
      el.innerHTML = '<div class="text-muted small text-center" style="padding:28px;">No orders in selected range.</div>';
      return;
    }
    const maxVal = Math.max(10, ...items.map(i => Number(i.revenue || 0)));
    const cols = items.map(item => {
      const rev = Number(item.revenue || 0);
      const h = Math.max(6, Math.round((rev / maxVal) * 140));
      return `
        <div style="flex:1; min-width:44px; display:flex; flex-direction:column; align-items:center; justify-content:flex-end; height:190px;">
          <div class="small fw-700" style="color:#0f2744; margin-bottom:4px;">₹${Math.round(rev)}</div>
          <div title="${esc(item.dateLabel)}: ${item.ordersCount} orders, ₹${rev}" style="width:70%; max-width:42px; height:${h}px; background:linear-gradient(180deg,#f97316,#0f2744); border-radius:8px 8px 3px 3px; transition:height 0.3s ease;"></div>
          <div class="small text-muted mt-1" style="font-size:0.73rem;">${esc(item.dateLabel)}</div>
          <div class="small text-muted" style="font-size:0.68rem;">${item.ordersCount} ord</div>
        </div>`;
    }).join('');
    el.innerHTML = `<div style="display:flex; align-items:flex-end; gap:8px; overflow-x:auto; padding:6px 4px 0;">${cols}</div>`;
  }

  return { barChart, verticalTrendChart };
})();
