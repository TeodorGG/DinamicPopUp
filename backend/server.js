const http = require('http');
const express = require('express');
const { WebSocketServer, OPEN } = require('ws');

const app = express();
app.use(express.json());

const server = http.createServer(app);
const wss = new WebSocketServer({ server, path: '/ws' });

const now = () => new Date();
const inFuture = (minutes) => {
  const d = new Date();
  d.setMinutes(d.getMinutes() + minutes);
  return d.toISOString();
};

let notifications = [
  {
    id: 'notification_001',
    title: 'Подтвердите операцию',
    message: 'Подтвердите оплату 250.00 MDL в MAGAZIN ONLINE',
    cta: { label: 'Подтвердить', deeplink: 'bankapp://ecommerce-confirmation?operationId=op_001' },
    expiresAt: inFuture(10),
    acknowledged: false,
  },
  {
    id: 'notification_002',
    title: 'Новый перевод',
    message: 'Получен перевод 1 500.00 MDL от Ion Popescu',
    cta: { label: 'Просмотреть', deeplink: 'bankapp://transfer-details?transferId=tr_002' },
    expiresAt: inFuture(15),
    acknowledged: false,
  },
  {
    id: 'notification_003',
    title: 'Подозрительная активность',
    message: 'Обнаружена попытка входа с нового устройства. Это были вы?',
    cta: { label: 'Да, это я', deeplink: 'bankapp://security-confirm?sessionId=sess_003' },
    expiresAt: inFuture(5),
    acknowledged: false,
  },
];

let idCounter = 100;

function strip(n) {
  const { acknowledged, ...rest } = n;
  return rest;
}

function broadcast(notification) {
  const msg = JSON.stringify(strip(notification));
  wss.clients.forEach((client) => {
    if (client.readyState === OPEN) client.send(msg);
  });
}

// ── WebSocket ──────────────────────────────────────────────────────────────────

wss.on('connection', (ws) => {
  console.log(`WS client connected (total: ${wss.clients.size})`);

  const active = notifications.filter(
    (n) => !n.acknowledged && new Date(n.expiresAt) > now()
  );
  active.forEach((n) => ws.send(JSON.stringify(strip(n))));

  ws.on('close', () => console.log(`WS client disconnected (total: ${wss.clients.size})`));
  ws.on('error', (err) => console.error('WS error:', err.message));
});

// ── SDK endpoints (HTTP, kept for ACK) ────────────────────────────────────────

app.get('/notifications', (req, res) => {
  const active = notifications.filter(
    (n) => !n.acknowledged && new Date(n.expiresAt) > now()
  );
  res.json(active.map(strip));
});

app.post('/notifications/:id/ack', (req, res) => {
  const n = notifications.find((n) => n.id === req.params.id);
  if (!n) return res.status(404).json({ error: 'Not found' });
  n.acknowledged = true;
  res.status(204).send();
});

// ── Admin endpoints ────────────────────────────────────────────────────────────

app.get('/admin/notifications', (req, res) => res.json(notifications));

app.post('/admin/notifications', (req, res) => {
  const { title, message, ctaLabel, deeplink, expiresInMinutes = 10 } = req.body;
  if (!title || !message || !ctaLabel || !deeplink)
    return res.status(400).json({ error: 'title, message, ctaLabel, deeplink are required' });

  const n = {
    id: `notification_${++idCounter}`,
    title,
    message,
    cta: { label: ctaLabel, deeplink },
    expiresAt: inFuture(Number(expiresInMinutes)),
    acknowledged: false,
  };
  notifications.push(n);
  broadcast(n);
  res.status(201).json(n);
});

app.post('/admin/notifications/:id/reset', (req, res) => {
  const n = notifications.find((n) => n.id === req.params.id);
  if (!n) return res.status(404).json({ error: 'Not found' });
  n.acknowledged = false;
  n.expiresAt = inFuture(10);
  broadcast(n);
  res.json(n);
});

app.delete('/admin/notifications/:id', (req, res) => {
  const idx = notifications.findIndex((n) => n.id === req.params.id);
  if (idx === -1) return res.status(404).json({ error: 'Not found' });
  notifications.splice(idx, 1);
  res.status(204).send();
});

// ── Admin UI ───────────────────────────────────────────────────────────────────

app.get('/', (req, res) => {
  res.send(`<!DOCTYPE html>
<html lang="ru">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Notification Admin</title>
  <style>
    *, *::before, *::after { box-sizing: border-box; margin: 0; padding: 0; }
    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif; background: #f5f5f7; color: #1d1d1f; padding: 32px 24px; }
    h1 { font-size: 24px; font-weight: 600; margin-bottom: 32px; }
    h2 { font-size: 16px; font-weight: 600; margin-bottom: 16px; color: #3c3c43; }
    .card { background: #fff; border-radius: 12px; padding: 24px; box-shadow: 0 1px 3px rgba(0,0,0,.08); margin-bottom: 24px; }
    .ws-status { display: inline-flex; align-items: center; gap: 6px; font-size: 13px; color: #6e6e73; margin-bottom: 20px; }
    .ws-dot { width: 8px; height: 8px; border-radius: 50%; background: #e5e5ea; }
    .ws-dot.connected { background: #34c759; }
    table { width: 100%; border-collapse: collapse; font-size: 14px; }
    th { text-align: left; padding: 8px 12px; border-bottom: 2px solid #e5e5ea; color: #6e6e73; font-weight: 500; }
    td { padding: 10px 12px; border-bottom: 1px solid #f2f2f7; vertical-align: top; }
    tr:last-child td { border-bottom: none; }
    .badge { display: inline-block; padding: 2px 8px; border-radius: 20px; font-size: 12px; font-weight: 500; }
    .badge-active { background: #d1fadf; color: #037847; }
    .badge-acked { background: #e5e5ea; color: #6e6e73; }
    .badge-expired { background: #fde8e8; color: #c0392b; }
    .btn { display: inline-flex; align-items: center; padding: 5px 12px; border-radius: 7px; border: none; font-size: 13px; font-weight: 500; cursor: pointer; transition: opacity .15s; }
    .btn:hover { opacity: .8; }
    .btn-reset { background: #ff9500; color: #fff; }
    .btn-delete { background: #ff3b30; color: #fff; }
    .btn-submit { background: #34c759; color: #fff; padding: 9px 20px; font-size: 14px; }
    .actions { display: flex; gap: 6px; }
    form { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .form-group { display: flex; flex-direction: column; gap: 4px; }
    .form-group.full { grid-column: 1 / -1; }
    label { font-size: 12px; font-weight: 500; color: #6e6e73; }
    input { padding: 8px 10px; border: 1px solid #d1d1d6; border-radius: 8px; font-size: 14px; outline: none; transition: border-color .15s; }
    input:focus { border-color: #007aff; }
    .form-footer { grid-column: 1 / -1; display: flex; justify-content: flex-end; }
    .hint { font-size: 11px; color: #aeaeb2; margin-top: 3px; }
    #status { font-size: 13px; min-height: 18px; margin-top: 12px; }
  </style>
</head>
<body>
<h1>Notification Admin</h1>

<div class="card">
  <div class="ws-status"><span class="ws-dot" id="dot"></span><span id="ws-label">WebSocket: connecting…</span></div>
  <h2>Send New Notification</h2>
  <form id="form">
    <div class="form-group"><label>Title</label><input id="title" placeholder="Подтвердите операцию" required /></div>
    <div class="form-group"><label>Expires in (minutes)</label><input id="expires" type="number" value="10" min="1" max="60" required /></div>
    <div class="form-group full"><label>Message</label><input id="message" placeholder="Подтвердите оплату 250.00 MDL…" required /></div>
    <div class="form-group"><label>CTA Label</label><input id="ctaLabel" placeholder="Подтвердить" required /></div>
    <div class="form-group"><label>Deep Link</label><input id="deeplink" placeholder="bankapp://ecommerce-confirmation?operationId=op_123" required /><span class="hint">Scheme: bankapp://</span></div>
    <div class="form-footer"><button class="btn btn-submit" type="submit">Send to App</button></div>
  </form>
  <div id="status"></div>
</div>

<div class="card">
  <h2>Notifications</h2>
  <table>
    <thead><tr><th>ID</th><th>Title</th><th>Message</th><th>CTA</th><th>Expires</th><th>Status</th><th>Actions</th></tr></thead>
    <tbody id="tbody"></tbody>
  </table>
</div>

<script>
  const $ = id => document.getElementById(id);

  function setStatus(text, color = '#34c759') {
    $('status').style.color = color;
    $('status').textContent = text;
    setTimeout(() => { $('status').textContent = ''; }, 3000);
  }

  function badge(n) {
    if (n.acknowledged) return '<span class="badge badge-acked">Acknowledged</span>';
    if (new Date(n.expiresAt) < new Date()) return '<span class="badge badge-expired">Expired</span>';
    return '<span class="badge badge-active">Pending</span>';
  }

  function fmt(iso) { return new Date(iso).toLocaleTimeString('ru', { hour: '2-digit', minute: '2-digit', second: '2-digit' }); }

  async function load() {
    const list = await fetch('/admin/notifications').then(r => r.json());
    $('tbody').innerHTML = list.length === 0
      ? '<tr><td colspan="7" style="text-align:center;color:#aeaeb2;padding:24px">No notifications</td></tr>'
      : list.map(n => \`<tr>
          <td style="font-size:12px;color:#aeaeb2">\${n.id}</td>
          <td>\${n.title}</td>
          <td style="max-width:200px">\${n.message}</td>
          <td><div>\${n.cta.label}</div><div style="font-size:11px;color:#aeaeb2">\${n.cta.deeplink}</div></td>
          <td style="font-size:13px">\${fmt(n.expiresAt)}</td>
          <td>\${badge(n)}</td>
          <td><div class="actions">
            <button class="btn btn-reset" onclick="reset('\${n.id}')">Reset</button>
            <button class="btn btn-delete" onclick="del('\${n.id}')">Delete</button>
          </div></td>
        </tr>\`).join('');
  }

  async function reset(id) { await fetch(\`/admin/notifications/\${id}/reset\`, { method: 'POST' }); setStatus('Reset — pushed via WebSocket'); load(); }
  async function del(id) { await fetch(\`/admin/notifications/\${id}\`, { method: 'DELETE' }); setStatus('Deleted', '#ff3b30'); load(); }

  $('form').addEventListener('submit', async e => {
    e.preventDefault();
    const res = await fetch('/admin/notifications', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title: $('title').value, message: $('message').value, ctaLabel: $('ctaLabel').value, deeplink: $('deeplink').value, expiresInMinutes: $('expires').value })
    });
    if (res.ok) { setStatus('Pushed via WebSocket — app receives it instantly'); $('form').reset(); $('expires').value = 10; load(); }
    else { const e = await res.json(); setStatus(e.error, '#ff3b30'); }
  });

  // WebSocket status indicator
  const wsProto = location.protocol === 'https:' ? 'wss:' : 'ws:';
  const adminWs = new WebSocket(\`\${wsProto}//\${location.host}/ws\`);
  adminWs.onopen = () => { $('dot').classList.add('connected'); $('ws-label').textContent = 'WebSocket: connected'; };
  adminWs.onclose = () => { $('dot').classList.remove('connected'); $('ws-label').textContent = 'WebSocket: disconnected'; };

  load();
  setInterval(load, 5000);
</script>
</body>
</html>`);
});

const PORT = 3000;
server.listen(PORT, () => {
  console.log(`Backend  →  http://localhost:${PORT}`);
  console.log(`Admin UI →  http://localhost:${PORT}/`);
  console.log(`WS       →  ws://localhost:${PORT}/ws`);
});
