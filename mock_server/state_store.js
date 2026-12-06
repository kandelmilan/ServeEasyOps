const key = 'serveeasy:mock:state';

async function command(parts) {
  const url = process.env.KV_REST_API_URL ?? process.env.UPSTASH_REDIS_REST_URL;
  const token = process.env.KV_REST_API_TOKEN ?? process.env.UPSTASH_REDIS_REST_TOKEN;
  if (!url || !token) throw new Error('Upstash Redis is not configured');

  const response = await fetch(url, {
    method: 'POST',
    headers: { authorization: `Bearer ${token}`, 'content-type': 'application/json' },
    body: JSON.stringify(parts),
  });
  if (!response.ok) throw new Error(`Redis request failed: ${response.status}`);
  const data = await response.json();
  if (data.error) throw new Error(`Redis request failed: ${data.error}`);
  return data.result;
}

export async function loadState(seed) {
  if (!process.env.VERCEL) return null;
  let value = await command(['GET', key]);
  if (!value) {
    await command(['SET', key, JSON.stringify(seed()), 'NX']);
    value = await command(['GET', key]);
  }
  if (!value) throw new Error('Mock state is unavailable');
  return JSON.parse(value);
}

export async function saveState(state) {
  if (!process.env.VERCEL) return;
  await command(['SET', key, JSON.stringify(state)]);
}
