/* Zero-dependency STOMP-over-WebSocket client with graceful reconnect */
window.CafeSocket = (function () {
  function connect(subscriptions, onStatus) {
    const proto = location.protocol === 'https:' ? 'wss://' : 'ws://';
    const url = proto + location.host + '/ws';
    let ws = null;
    let closedByUser = false;
    let reconnectTimer = null;

    function open() {
      if (closedByUser) return;
      try {
        ws = new WebSocket(url);
      } catch (e) {
        if (onStatus) onStatus('polling');
        scheduleReconnect();
        return;
      }

      ws.onopen = function () {
        ws.send('CONNECT\naccept-version:1.2,1.1,1.0\nheart-beat:0,0\n\n\0');
      };

      let buffer = '';
      ws.onmessage = function (evt) {
        buffer += evt.data;
        let nullIdx;
        while ((nullIdx = buffer.indexOf('\0')) !== -1) {
          const rawFrame = buffer.slice(0, nullIdx).replace(/^\r?\n+/, '');
          buffer = buffer.slice(nullIdx + 1);
          if (!rawFrame) continue;
          handleFrame(rawFrame);
        }
      };

      ws.onerror = function () {
        if (onStatus) onStatus('polling');
      };

      ws.onclose = function () {
        if (onStatus) onStatus('polling');
        scheduleReconnect();
      };
    }

    function handleFrame(frame) {
      const splitIdx = frame.indexOf('\n\n');
      const head = splitIdx === -1 ? frame : frame.slice(0, splitIdx);
      const body = splitIdx === -1 ? '' : frame.slice(splitIdx + 2);
      const lines = head.split(/\r?\n/);
      const command = lines[0];
      const headers = {};
      for (let i = 1; i < lines.length; i++) {
        const colon = lines[i].indexOf(':');
        if (colon > 0) {
          headers[lines[i].slice(0, colon)] = lines[i].slice(colon + 1);
        }
      }

      if (command === 'CONNECTED') {
        if (onStatus) onStatus('live');
        subscriptions.forEach((sub, idx) => {
          ws.send(`SUBSCRIBE\nid:sub-${idx}\ndestination:${sub.topic}\n\n\0`);
        });
      } else if (command === 'MESSAGE') {
        const dest = headers.destination;
        const match = subscriptions.find(s => s.topic === dest);
        if (match && match.handler) {
          let payload = body;
          try { payload = JSON.parse(body); } catch (_) {}
          match.handler(payload);
        }
      }
    }

    function scheduleReconnect() {
      if (closedByUser || reconnectTimer) return;
      reconnectTimer = setTimeout(() => {
        reconnectTimer = null;
        open();
      }, 6000);
    }

    open();

    return {
      close: function () {
        closedByUser = true;
        if (reconnectTimer) clearTimeout(reconnectTimer);
        if (ws) ws.close();
      }
    };
  }

  return { connect };
})();
