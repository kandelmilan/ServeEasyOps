import assert from 'node:assert/strict';
import { after, before, test } from 'node:test';
import WebSocket from 'ws';
import { createServer } from './server.js';

const server = createServer();
let base;
let adminToken;
let staffToken;

before(async () => {
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
});
after(async () => { await new Promise(resolve => server.close(resolve)); });

async function call(path, method = 'GET', data, token = adminToken, headers = {}) {
  const response = await fetch(base + path, {
    method,
    headers: { ...(data ? { 'content-type': 'application/json' } : {}), ...(token ? { authorization: `Bearer ${token}` } : {}), ...headers },
    body: data ? JSON.stringify(data) : undefined,
  });
  return { status: response.status, body: await response.json() };
}

test('login accepts only ADMIN and STAFF, and tokens restore a user', async () => {
  const admin = await call('/auth/login', 'POST', { email: 'admin@serveeasy.test', password: 'admin@123' }, null);
  assert.equal(admin.status, 200);
  adminToken = admin.body.token;
  assert.equal(admin.body.access_token, adminToken);
  assert.equal(admin.body.expires_in, 3600);
  assert.equal((await call('/auth/me')).body.role, 'ADMIN');
  const staff = await call('/auth/login', 'POST', { email: 'staff@serveeasy.test', password: 'staff@123' }, null);
  assert.equal(staff.status, 200);
  staffToken = staff.body.token;
  assert.equal((await call('/auth/login', 'POST', { email: 'guest@serveeasy.test', password: 'guest123' }, null)).status, 403);
  assert.equal((await call('/auth/login', 'POST', { email: 'admin@serveeasy.test', password: 'wrong' }, null)).status, 401);
  assert.equal((await call('/auth/login', 'POST', {}, null)).status, 400);
  assert.equal((await call('/auth/me', 'GET', undefined, 'invalid')).status, 401);
});

test('bookings paginate, filter and report conflicts', async () => {
  const list = await call('/admin/bookings?page=2');
  assert.equal(list.body.items.length, 10);
  assert.equal(list.body.total, 24);
  const demo = await call('/admin/bookings?page=1');
  assert.deepEqual(demo.body.items.slice(0, 8).map(item => item.customerName), [
    'Maya Thapa', 'Rohan Shrestha', 'Sita Gurung', 'Arjun Karki',
    'Priya Rai', 'Nabin Tamang', 'Elena Gurung', 'Dipesh Shahi',
  ]);
  assert.equal((await call('/admin/bookings?q=Asha')).body.total, 6);
  assert.equal((await call('/admin/bookings?page=0')).status, 400);
  assert.equal((await call('/admin/bookings/missing')).status, 404);
  const conflict = await call('/admin/bookings/booking-1/status', 'PATCH', { status: 'CONFIRMED', expectedVersion: 0 });
  assert.equal(conflict.status, 409);
  assert.equal(conflict.body.booking.version, 1);
  assert.equal((await call('/admin/bookings/booking-1/status', 'PATCH', { status: 'COMPLETED' })).status, 409);
  assert.equal(typeof list.body.items[0].latitude, 'number');
  assert.equal(typeof list.body.items[0].longitude, 'number');
  assert.equal((await call('/admin/bookings/booking-1/status', 'PATCH', { status: 'CONFIRMED', expectedVersion: 1 })).status, 200);
  assert.equal((await call('/admin/bookings/booking-1')).body.version, 2);
});

test('services enforce role and support write operations', async () => {
  assert.equal((await call('/services?page=1')).body.items.length, 10);
  assert.equal((await call('/services', 'POST', { name: 'Repair', price: 500 }, staffToken)).status, 403);
  const created = await call('/services', 'POST', { name: 'Repair', price: 500 });
  assert.equal(created.status, 201);
  assert.equal((await call(`/services/${created.body.id}`, 'PUT', { name: 'New Repair', price: 600 })).body.name, 'New Repair');
  assert.equal((await call(`/services/${created.body.id}/active`, 'PATCH', { active: false })).body.active, false);
  assert.equal((await call('/services/missing', 'PUT', { name: 'X', price: 1 })).status, 404);
});

test('location, device registration and failure switch work', async () => {
  const location = { booking_id: 'booking-1', lat: 27.7, lng: 85.3, recorded_at: new Date().toISOString() };
  assert.equal((await call('/staff/location', 'POST', location, staffToken)).status, 200);
  assert.equal((await call('/staff/location', 'POST', location)).status, 403);
  assert.equal((await call('/__test/locations/latest')).body.booking_id, 'booking-1');
  assert.equal((await call('/__test/locations/latest', 'GET', undefined, staffToken)).status, 403);
  assert.equal((await call('/devices', 'POST', { token: 'fcm-demo' })).status, 200);
  assert.equal((await call('/__test/devices/latest')).body.token, 'fcm-demo');
  assert.equal((await call('/__test/devices/latest', 'GET', undefined, staffToken)).status, 403);
  assert.equal((await call('/auth/me', 'GET', undefined, adminToken, { 'x-mock-failure': '500' })).status, 500);
});

test('authenticated WebSocket receives a controlled booking event', async () => {
  const socket = new WebSocket(base.replace('http', 'ws') + `/ws/admin/bookings?token=${adminToken}`);
  const event = new Promise(resolve => socket.on('message', data => {
    const message = JSON.parse(data.toString());
    if (message.booking) resolve(message);
  }));
  await new Promise((resolve, reject) => { socket.once('open', resolve); socket.once('error', reject); });
  assert.equal((await call('/__test/events', 'POST', { type: 'booking.updated', bookingId: 'booking-1' })).status, 200);
  assert.equal((await event).booking.id, 'booking-1');
  socket.close();
});

test('new booking and cancellation events carry the updated booking', async () => {
  const socket = new WebSocket(base.replace('http', 'ws') + `/ws/admin/bookings?token=${adminToken}`);
  const events = [];
  socket.on('message', data => {
    const message = JSON.parse(data.toString());
    if (message.booking) events.push(message);
  });
  await new Promise((resolve, reject) => { socket.once('open', resolve); socket.once('error', reject); });
  const created = await call('/__test/bookings', 'POST', {
    customerName: 'Test Customer', serviceName: 'AC Repair', date: '2026-12-02',
    latitude: 27.7, longitude: 85.3,
  });
  assert.equal(created.status, 201);
  assert.equal((await call(`/admin/bookings/${created.body.id}`)).body.customerName, 'Test Customer');
  assert.equal((await call(`/admin/bookings/${created.body.id}/status`, 'PATCH', {
    status: 'CANCELLED', expectedVersion: 1,
  })).status, 200);
  await new Promise(resolve => setTimeout(resolve, 20));
  assert.deepEqual(events.slice(-2).map(item => item.type), ['booking.created', 'booking.cancelled']);
  assert.equal(events.at(-1).booking.status, 'CANCELLED');
  socket.close();
});
