import http from 'node:http';
import crypto from 'node:crypto';
import { WebSocketServer } from 'ws';
import { loadState, saveState } from './state_store.js';

const secret = process.env.MOCK_JWT_SECRET ?? 'serveeasy-local-only';
const users = [
  { id: 'admin-1', email: 'admin@serveeasy.test', password: process.env.ADMIN_PASSWORD ?? 'admin@123', role: 'ADMIN' },
  { id: 'staff-1', email: 'staff@serveeasy.test', password: process.env.STAFF_PASSWORD ?? 'staff@123', role: 'STAFF' },
  { id: 'guest-1', email: 'guest@serveeasy.test', password: 'guest123', role: 'GUEST' },
];
const nextStatus = { PENDING: ['CONFIRMED', 'CANCELLED'], CONFIRMED: ['IN_PROGRESS', 'CANCELLED'], IN_PROGRESS: ['COMPLETED'], COMPLETED: [], CANCELLED: [] };

function seedBookings() {
  const today = new Date().toISOString().slice(0, 10);
  const tomorrow = new Date(Date.now() + 86_400_000).toISOString().slice(0, 10);
  const demoBookings = [
    ['booking-1', 'Maya Thapa', 'AC Repair', '12 Lazimpat Road, Kathmandu', 27.7354, 85.3178, today, '08:00-09:00', 'Call before entering; apartment 4B', 'PENDING'],
    ['booking-2', 'Rohan Shrestha', 'Plumbing', '45 Patan Dhoka, Lalitpur', 27.6727, 85.3247, today, '09:30-10:30', 'Leaking kitchen sink', 'CONFIRMED'],
    ['booking-3', 'Sita Gurung', 'Electrical', '8 Boudha Road, Kathmandu', 27.7215, 85.3621, today, '11:00-12:00', 'Power outage in the living room', 'IN_PROGRESS'],
    ['booking-4', 'Arjun Karki', 'Water Tank Cleaning', '21 Baneshwor Heights, Kathmandu', 27.6867, 85.3420, today, '13:00-14:00', 'Completed by the morning crew', 'COMPLETED'],
    ['booking-5', 'Priya Rai', 'Washing Machine Repair', '6 Jhamsikhel Lane, Lalitpur', 27.6814, 85.3136, today, '14:30-15:30', 'Customer cancelled after rescheduling', 'CANCELLED'],
    ['booking-6', 'Nabin Tamang', 'Painting', '33 Budhanilkantha Road, Kathmandu', 27.7663, 85.3624, today, '15:00-17:00', 'Bring the colour samples', 'PENDING'],
    ['booking-7', 'Elena Gurung', 'Solar Panel Check', '18 Kapan Marg, Kathmandu', 27.7476, 85.3652, tomorrow, '08:30-09:30', 'Roof access is available from the side gate', 'CONFIRMED'],
    ['booking-8', 'Dipesh Shahi', 'Pest Control', '5 Kupondole Road, Lalitpur', 27.6861, 85.3174, tomorrow, '10:00-11:00', 'Please call 15 minutes before arrival', 'IN_PROGRESS'],
  ].map(([id, customerName, serviceName, address, latitude, longitude, date, slot, notes, status]) => ({
    id, customerName, serviceName, address, latitude, longitude, date, slot, notes, status,
    version: 1,
    statusHistory: ['COMPLETED', 'CANCELLED'].includes(status)
      ? [{ status: status === 'COMPLETED' ? 'IN_PROGRESS' : 'CONFIRMED', changedAt: new Date().toISOString() }]
      : [],
  }));
  const additionalLocations = [
    [27.6936, 85.2807], [27.6710, 85.4298], [27.6794, 85.3904], [27.7048, 85.2777],
    [27.7493, 85.3330], [27.6590, 85.3245], [27.7187, 85.3450], [27.7337, 85.2902],
    [27.6972, 85.3293], [27.7122, 85.3941], [27.7570, 85.3070], [27.6683, 85.3150],
    [27.7056, 85.3580], [27.6876, 85.3650], [27.7261, 85.3822], [27.7448, 85.3905],
  ];
  const additionalBookings = Array.from({ length: 16 }, (_, i) => ({
    id: `booking-${i + 9}`, customerName: ['Asha Sharma', 'Bikash Rai', 'Nisha Gurung'][i % 3],
    serviceName: ['AC Repair', 'Plumbing', 'Electrical'][i % 3],
    address: `${i + 25} Main Street, Kathmandu`, latitude: additionalLocations[i][0], longitude: additionalLocations[i][1],
    date: i % 4 === 3 ? tomorrow : today, slot: '09:00-10:00',
    notes: i % 2 ? 'Call before arrival' : '', status: ['PENDING', 'CONFIRMED', 'IN_PROGRESS'][i % 3],
    version: 1, statusHistory: [],
  }));
  return [...demoBookings, ...additionalBookings];
}
function seedServices() {
  return Array.from({ length: 22 }, (_, i) => ({
    id: `service-${i + 1}`, name: `${['AC Repair', 'Plumbing', 'Electrical'][i % 3]} ${i + 1}`,
    description: 'Professional home service', price: 1000 + i * 100, active: true,
  }));
}
const seedState = () => ({ seedVersion: 2, bookings: seedBookings(), services: seedServices(), locations: [], devices: [] });
let localState = seedState();

async function stateForRequest() {
  const state = (await loadState(seedState)) ?? localState;
  if (state.seedVersion !== 2) {
    const refreshed = seedState();
    await saveState(refreshed);
    return refreshed;
  }
  return state;
}
async function save(res, status, response, state) {
  await saveState(state);
  send(res, status, response);
}

function send(res, status, body) {
  res.writeHead(status, { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store' });
  res.end(JSON.stringify(body));
}
function error(res, status, code, message) { send(res, status, { error: { code, message } }); }
function body(req) {
  return new Promise((resolve, reject) => {
    let value = '';
    req.on('data', chunk => {
      value += chunk;
      if (value.length > 100_000) { reject(new Error('Body too large')); req.destroy(); }
    });
    req.on('end', () => {
      try { resolve(value ? JSON.parse(value) : {}); } catch { reject(new Error('Invalid JSON')); }
    });
    req.on('error', reject);
  });
}
async function json(req, res) {
  try { return await body(req); }
  catch { error(res, 400, 'BAD_REQUEST', 'Valid JSON required'); return null; }
}
function jwt(user) {
  const head = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const data = Buffer.from(JSON.stringify({ sub: user.id, role: user.role, exp: Math.floor(Date.now() / 1000) + 3600 })).toString('base64url');
  const signed = `${head}.${data}`;
  return `${signed}.${crypto.createHmac('sha256', secret).update(signed).digest('base64url')}`;
}
function authenticate(token) {
  const parts = token?.split('.');
  if (parts?.length !== 3) return null;
  const expected = crypto.createHmac('sha256', secret).update(`${parts[0]}.${parts[1]}`).digest();
  const provided = Buffer.from(parts[2], 'base64url');
  if (expected.length !== provided.length || !crypto.timingSafeEqual(expected, provided)) return null;
  try {
    const data = JSON.parse(Buffer.from(parts[1], 'base64url').toString());
    if (data.exp <= Date.now() / 1000) return null;
    return users.find(user => user.id === data.sub && user.role === data.role) ?? null;
  } catch { return null; }
}
const publicUser = user => ({ id: user.id, email: user.email, role: user.role });
function page(items, number) {
  return { items: items.slice((number - 1) * 10, number * 10), page: number, pageSize: 10, total: items.length, totalPages: Math.ceil(items.length / 10) };
}
async function handle(req, res, broadcast) {
  const url = new URL(req.url, `http://${req.headers.host}`);
  const path = url.pathname;
  const method = req.method;
  if (req.headers['x-mock-failure'] === 'network') { req.socket.destroy(); return; }
  if (req.headers['x-mock-failure'] === '500') { error(res, 500, 'SIMULATED_ERROR', 'Simulated failure'); return; }

  if (method === 'GET' && path === '/health') {
    await stateForRequest();
    return send(res, 200, { ok: true });
  }

  if (method === 'POST' && path === '/auth/login') {
    const input = await json(req, res); if (!input) return;
    if (!input.email || !input.password) return error(res, 400, 'BAD_REQUEST', 'Email and password required');
    const user = users.find(item => item.email === input.email && item.password === input.password);
    if (!user) return error(res, 401, 'INVALID_CREDENTIALS', 'Invalid email or password');
    if (!['ADMIN', 'STAFF'].includes(user.role)) return error(res, 403, 'ROLE_FORBIDDEN', 'Role not allowed');
    const accessToken = jwt(user);
    return send(res, 200, { access_token: accessToken, expires_in: 3600, token: accessToken, user: publicUser(user) });
  }

  const user = authenticate(req.headers.authorization?.replace(/^Bearer /, ''));
  if (!user) return error(res, 401, 'UNAUTHORIZED', 'Valid token required');
  if (method === 'GET' && path === '/auth/me') return send(res, 200, publicUser(user));
  const state = await stateForRequest();
  const { bookings, services, locations, devices } = state;
  if (method === 'POST' && path === '/__test/reset') {
    localState = seedState();
    return save(res, 200, { ok: true }, localState);
  }
  if (method === 'POST' && path === '/__test/events') {
    const input = await json(req, res); if (!input) return;
    const booking = bookings.find(item => item.id === input.bookingId);
    if (!input.type || !input.bookingId) return error(res, 400, 'BAD_REQUEST', 'type and bookingId required');
    if (!booking) return error(res, 404, 'NOT_FOUND', 'Booking not found');
    broadcast({ type: input.type, booking });
    return send(res, 200, { ok: true });
  }
  if (method === 'POST' && path === '/__test/bookings') {
    if (user.role !== 'ADMIN') return error(res, 403, 'ROLE_FORBIDDEN', 'Admin role required');
    const input = await json(req, res); if (!input) return;
    if (!input.customerName || !input.serviceName || !input.date) {
      return error(res, 400, 'BAD_REQUEST', 'customerName, serviceName and date required');
    }
    const booking = {
      id: `booking-${crypto.randomUUID()}`, customerName: input.customerName,
      serviceName: input.serviceName, address: input.address ?? '',
      latitude: input.latitude ?? null, longitude: input.longitude ?? null,
      date: input.date, slot: input.slot ?? '', notes: input.notes ?? '',
      status: 'PENDING', version: 1, statusHistory: [],
    };
    bookings.push(booking);
    await saveState(state);
    broadcast({ type: 'booking.created', booking });
    return send(res, 201, booking);
  }
  if (method === 'GET' && path === '/__test/devices/latest') {
    if (user.role !== 'ADMIN') return error(res, 403, 'ROLE_FORBIDDEN', 'Admin role required');
    const latest = devices.at(-1);
    return latest ? send(res, 200, { token: latest.token }) : error(res, 404, 'NOT_FOUND', 'No device registered');
  }
  if (method === 'GET' && path === '/__test/locations/latest') {
    if (user.role !== 'ADMIN') return error(res, 403, 'ROLE_FORBIDDEN', 'Admin role required');
    const latest = locations.at(-1);
    return latest ? send(res, 200, latest) : error(res, 404, 'NOT_FOUND', 'No location received');
  }
  if (method === 'GET' && path === '/admin/bookings') {
    const number = Number(url.searchParams.get('page') ?? 1);
    if (!Number.isInteger(number) || number < 1) return error(res, 400, 'BAD_PAGE', 'page must be positive');
    const status = url.searchParams.get('status');
    const from = url.searchParams.get('from');
    const to = url.searchParams.get('to');
    const q = url.searchParams.get('q')?.toLowerCase();
    return send(res, 200, page(bookings.filter(item => (!status || item.status === status) && (!from || item.date >= from) && (!to || item.date <= to) && (!q || item.customerName.toLowerCase().includes(q))), number));
  }
  const bookingId = path.match(/^\/admin\/bookings\/([^/]+)$/)?.[1];
  if (method === 'GET' && bookingId) {
    const booking = bookings.find(item => item.id === bookingId);
    return booking ? send(res, 200, booking) : error(res, 404, 'NOT_FOUND', 'Booking not found');
  }
  const statusId = path.match(/^\/admin\/bookings\/([^/]+)\/status$/)?.[1];
  if (method === 'PATCH' && statusId) {
    const booking = bookings.find(item => item.id === statusId);
    if (!booking) return error(res, 404, 'NOT_FOUND', 'Booking not found');
    const input = await json(req, res); if (!input) return;
    if (req.headers['x-mock-failure'] === 'conflict' || (input.expectedVersion != null && input.expectedVersion !== booking.version)) {
      return send(res, 409, { error: { code: 'CONFLICT', message: 'Booking changed on server' }, booking });
    }
    if (!nextStatus[booking.status]?.includes(input.status)) return error(res, 409, 'INVALID_TRANSITION', 'Status transition not allowed');
    booking.statusHistory.push({ status: booking.status, changedAt: new Date().toISOString() });
    booking.status = input.status; booking.version += 1;
    await saveState(state);
    broadcast({ type: booking.status === 'CANCELLED' ? 'booking.cancelled' : 'booking.updated', booking });
    return send(res, 200, booking);
  }
  if (method === 'POST' && path === '/staff/location') {
    if (user.role !== 'STAFF') return error(res, 403, 'ROLE_FORBIDDEN', 'Staff role required');
    const input = await json(req, res); if (!input) return;
    if (!input.booking_id || !Number.isFinite(input.lat) || !Number.isFinite(input.lng) || !input.recorded_at) {
      return error(res, 400, 'BAD_REQUEST', 'booking_id, lat, lng and recorded_at required');
    }
    locations.push({ ...input, userId: user.id });
    return save(res, 200, { ok: true }, state);
  }
  if (method === 'POST' && path === '/devices') {
    const input = await json(req, res); if (!input) return;
    if (!input.token) return error(res, 400, 'BAD_REQUEST', 'token required');
    devices.push({ ...input, userId: user.id });
    return save(res, 200, { ok: true }, state);
  }
  if (method === 'GET' && path === '/services') {
    const number = Number(url.searchParams.get('page') ?? 1);
    if (!Number.isInteger(number) || number < 1) return error(res, 400, 'BAD_PAGE', 'page must be positive');
    const q = url.searchParams.get('q')?.toLowerCase();
    return send(res, 200, page(services.filter(item => !q || item.name.toLowerCase().includes(q)), number));
  }
  if (path.startsWith('/services') && user.role !== 'ADMIN') return error(res, 403, 'ROLE_FORBIDDEN', 'Admin role required');
  if (method === 'POST' && path === '/services') {
    const input = await json(req, res); if (!input) return;
    if (!input.name || !Number.isFinite(input.price) || input.price < 0) return error(res, 400, 'BAD_REQUEST', 'Valid name and price required');
    const service = { id: `service-${services.length + 1}`, name: input.name, description: input.description ?? '', price: input.price, active: true };
    services.push(service); return save(res, 201, service, state);
  }
  const serviceId = path.match(/^\/services\/([^/]+)$/)?.[1];
  if (method === 'GET' && serviceId) {
    const service = services.find(item => item.id === serviceId);
    return service ? send(res, 200, service) : error(res, 404, 'NOT_FOUND', 'Service not found');
  }
  if (method === 'PUT' && serviceId) {
    const service = services.find(item => item.id === serviceId);
    if (!service) return error(res, 404, 'NOT_FOUND', 'Service not found');
    const input = await json(req, res); if (!input) return;
    if (!input.name || !Number.isFinite(input.price) || input.price < 0) return error(res, 400, 'BAD_REQUEST', 'Valid name and price required');
    Object.assign(service, { name: input.name, description: input.description ?? '', price: input.price });
    return save(res, 200, service, state);
  }
  const activeId = path.match(/^\/services\/([^/]+)\/active$/)?.[1];
  if (method === 'PATCH' && activeId) {
    const service = services.find(item => item.id === activeId);
    if (!service) return error(res, 404, 'NOT_FOUND', 'Service not found');
    const input = await json(req, res); if (!input) return;
    if (typeof input.active !== 'boolean') return error(res, 400, 'BAD_REQUEST', 'active must be boolean');
    service.active = input.active; return save(res, 200, service, state);
  }
  return error(res, 404, 'NOT_FOUND', 'Route not found');
}

export function createServer() {
  const hasRedis = (process.env.KV_REST_API_URL || process.env.UPSTASH_REDIS_REST_URL) &&
    (process.env.KV_REST_API_TOKEN || process.env.UPSTASH_REDIS_REST_TOKEN);
  if (process.env.VERCEL && (!hasRedis || [
    'MOCK_JWT_SECRET', 'ADMIN_PASSWORD', 'STAFF_PASSWORD',
  ].some(name => !process.env[name]))) {
    throw new Error('Set the mock credentials and Upstash Redis variables in Vercel');
  }
  const clients = new Set();
  const broadcast = value => {
    for (const client of clients) if (client.readyState === 1) client.send(JSON.stringify(value));
  };
  const server = http.createServer((req, res) => { handle(req, res, broadcast).catch(() => error(res, 500, 'INTERNAL_ERROR', 'Unexpected server error')); });
  const sockets = new WebSocketServer({ noServer: true });
  server.on('upgrade', (req, socket, head) => {
    const url = new URL(req.url, `http://${req.headers.host}`);
    const token = url.searchParams.get('token') ?? req.headers.authorization?.replace(/^Bearer /, '');
    if (url.pathname !== '/ws/admin/bookings' || !authenticate(token)) {
      socket.write('HTTP/1.1 401 Unauthorized\r\n\r\n'); socket.destroy(); return;
    }
    sockets.handleUpgrade(req, socket, head, client => {
      clients.add(client);
      client.on('close', () => clients.delete(client));
      client.send(JSON.stringify({ type: 'connected' }));
      if (process.env.VERCEL) watchBookings(client);
    });
  });
  return server;
}

async function watchBookings(client) {
  let knownVersions = new Map();
  let checking = false;
  async function check() {
    if (checking || client.readyState !== 1) return;
    checking = true;
    try {
      const { bookings } = await stateForRequest();
      const current = new Map(bookings.map(booking => [booking.id, booking.version]));
      for (const booking of bookings) {
        const previous = knownVersions.get(booking.id);
        if (previous != null && previous === booking.version) continue;
        if (knownVersions.size) {
          const type = previous == null ? 'booking.created' : booking.status === 'CANCELLED' ? 'booking.cancelled' : 'booking.updated';
          client.send(JSON.stringify({ type, booking }));
        }
      }
      knownVersions = current;
    } catch (cause) {
      console.error('Booking update check failed:', cause);
    } finally {
      checking = false;
    }
  }
  await check();
  if (client.readyState !== 1) return;
  const timer = setInterval(check, 5_000);
  client.on('close', () => clearInterval(timer));
}

const server = createServer();
export default server;

if (process.argv[1] && import.meta.url === new URL(`file://${process.argv[1]}`).href) {
  const port = Number(process.env.PORT ?? 3000);
  server.listen(port, process.env.HOST ?? '127.0.0.1', () => console.log(`Mock API listening on port ${port}`));
}
