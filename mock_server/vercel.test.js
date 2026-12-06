import assert from 'node:assert/strict';
import http from 'node:http';
import { after, before, test } from 'node:test';
import WebSocket from 'ws';

const values = new Map();
const redis = http.createServer((req, res) => {
  let body = '';
  req.on('data', chunk => { body += chunk; });
  req.on('end', () => {
    const [action, key, value, option] = JSON.parse(body);
    let result = null;
    if (action === 'GET') result = values.get(key) ?? null;
    if (action === 'SET' && (option !== 'NX' || !values.has(key))) {
      values.set(key, value);
      result = 'OK';
    }
    res.writeHead(200, { 'content-type': 'application/json' });
    res.end(JSON.stringify({ result }));
  });
});

let first;
let second;
let firstUrl;
let secondUrl;
let token;

before(async () => {
  await new Promise(resolve => redis.listen(0, '127.0.0.1', resolve));
  process.env.VERCEL = '1';
  process.env.UPSTASH_REDIS_REST_URL = `http://127.0.0.1:${redis.address().port}`;
  process.env.UPSTASH_REDIS_REST_TOKEN = 'test-token';
  process.env.MOCK_JWT_SECRET = 'test-secret';
  process.env.ADMIN_PASSWORD = 'test-admin-password';
  process.env.STAFF_PASSWORD = 'test-staff-password';
  const { createServer } = await import('./server.js');
  first = createServer();
  second = createServer();
  await Promise.all([first, second].map(server => new Promise(resolve => server.listen(0, '127.0.0.1', resolve))));
  firstUrl = `http://127.0.0.1:${first.address().port}`;
  secondUrl = `http://127.0.0.1:${second.address().port}`;
});

after(async () => {
  await Promise.all([first, second, redis].filter(Boolean).map(server => new Promise(resolve => server.close(resolve))));
});

async function call(base, path, method = 'GET', data) {
  const response = await fetch(base + path, {
    method,
    headers: { ...(data ? { 'content-type': 'application/json' } : {}), ...(token ? { authorization: `Bearer ${token}` } : {}) },
    body: data ? JSON.stringify(data) : undefined,
  });
  return { status: response.status, body: await response.json() };
}

test('Vercel instances share bookings, services and registered devices', async () => {
  assert.equal((await call(firstUrl, '/health')).status, 200);
  const login = await call(firstUrl, '/auth/login', 'POST', { email: 'admin@serveeasy.test', password: 'test-admin-password' });
  assert.equal(login.status, 200);
  token = login.body.token;

  const changed = await call(firstUrl, '/admin/bookings/booking-1/status', 'PATCH', { status: 'CONFIRMED', expectedVersion: 1 });
  assert.equal(changed.status, 200);
  const booking = await call(secondUrl, '/admin/bookings/booking-1');
  assert.equal(booking.body.status, 'CONFIRMED');
  assert.equal((await call(secondUrl, '/admin/bookings/booking-1/status', 'PATCH', { status: 'CANCELLED', expectedVersion: 1 })).status, 409);

  const service = await call(secondUrl, '/services', 'POST', { name: 'Test service', price: 200 });
  assert.equal((await call(firstUrl, `/services/${service.body.id}`)).body.name, 'Test service');
  await call(firstUrl, '/devices', 'POST', { token: 'test-device-token' });
  assert.equal((await call(secondUrl, '/__test/devices/latest')).body.token, 'test-device-token');

  await call(secondUrl, '/__test/reset', 'POST');
  assert.equal((await call(firstUrl, '/admin/bookings/booking-1')).body.status, 'PENDING');
});

test('a WebSocket sees a booking changed by another instance', async () => {
  const socket = new WebSocket(firstUrl.replace('http', 'ws') + `/ws/admin/bookings?token=${token}`);
  await new Promise((resolve, reject) => { socket.once('open', resolve); socket.once('error', reject); });
  try {
    await new Promise(resolve => setTimeout(resolve, 100));
    const event = new Promise((resolve, reject) => {
      const timeout = setTimeout(() => reject(new Error('Booking event did not arrive')), 7_000);
      socket.on('message', data => {
        const message = JSON.parse(data.toString());
        if (message.booking?.id === 'booking-2') {
          clearTimeout(timeout);
          resolve(message);
        }
      });
    });
    const changed = await call(secondUrl, '/admin/bookings/booking-2/status', 'PATCH', { status: 'IN_PROGRESS', expectedVersion: 1 });
    assert.equal(changed.status, 200);
    assert.equal((await event).booking.status, 'IN_PROGRESS');
  } finally {
    socket.close();
  }
});
