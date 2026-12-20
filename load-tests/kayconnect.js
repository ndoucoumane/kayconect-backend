// Test de charge KayConnect (k6) : trafic réaliste d'une carte partagée — consultations publiques et scans
// de QR Code majoritaires, API authentifiée, connexions. Les seuils (p95, taux d'erreur) font échouer le test.
//
// docker run --rm --network <réseau> -v "$PWD/load-tests:/scripts" grafana/k6:<version> run \
//   -e BASE_URL=http://app:8080 -e MAILPIT_URL=http://mailpit:8025 /scripts/kayconnect.js
// MAILPIT_URL : boîte de test qui reçoit l'email de vérification du compte créé par setup().
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const MAILPIT_URL = __ENV.MAILPIT_URL || 'http://localhost:8026';
const PASSWORD = 'Load-test-password-2026';
const JSON_HEADERS = { 'Content-Type': 'application/json' };

export const options = {
  scenarios: {
    visitors: {
      executor: 'ramping-arrival-rate', exec: 'visitor', startRate: 20, timeUnit: '1s', preAllocatedVUs: 50,
      maxVUs: 200, stages: [{ target: 100, duration: '30s' }, { target: 100, duration: '1m' }, { target: 0, duration: '10s' }],
    },
    members: {
      executor: 'constant-arrival-rate', exec: 'member', rate: 20, timeUnit: '1s', duration: '1m40s',
      preAllocatedVUs: 20, maxVUs: 60,
    },
    logins: {
      executor: 'constant-arrival-rate', exec: 'login', rate: 2, timeUnit: '1s', duration: '1m40s',
      preAllocatedVUs: 5, maxVUs: 20,
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{scenario:visitors}': ['p(95)<300'],
    'http_req_duration{scenario:members}': ['p(95)<300'],
    'http_req_duration{scenario:logins}': ['p(95)<800'],
    checks: ['rate>0.99'],
  },
};

export function setup() {
  const email = `load-${Date.now()}@kayconnect.test`;
  ok(http.post(`${BASE_URL}/api/v1/auth/register`, JSON.stringify({ email, password: PASSWORD, firstName: 'Awa', lastName: 'Diop' }),
    { headers: JSON_HEADERS }), 'register', 202);
  let token;
  for (let attempt = 0; attempt < 20 && !token; attempt++) {
    sleep(0.5);
    const search = http.get(`${MAILPIT_URL}/api/v1/search?query=${encodeURIComponent('to:' + email)}`).json();
    if (search.messages && search.messages.length > 0) {
      const message = http.get(`${MAILPIT_URL}/api/v1/message/${search.messages[0].ID}`).json();
      token = decodeURIComponent(/token=([^\s]+)/.exec(message.Text)[1]);
    }
  }
  ok(http.post(`${BASE_URL}/api/v1/auth/verify-email`, JSON.stringify({ token }), { headers: JSON_HEADERS }), 'verify', 200, 204);
  const access = ok(authenticate(email), 'login', 200).json('accessToken');
  const auth = { headers: Object.assign({ Authorization: `Bearer ${access}` }, JSON_HEADERS) };
  const profile = ok(http.post(`${BASE_URL}/api/v1/profiles`, JSON.stringify({ firstName: 'Awa', lastName: 'Diop',
    jobTitle: 'Directrice commerciale' }), auth), 'profile', 201).json();
  const card = ok(http.post(`${BASE_URL}/api/v1/cards`, JSON.stringify({ profileId: profile.id, label: 'Carte salon' }), auth),
    'card', 201).json();
  ok(http.post(`${BASE_URL}/api/v1/cards/${card.id}/publish`, null, auth), 'publish', 200);
  return { email, publicId: card.publicId, access };
}

export function visitor(data) {
  const page = http.get(`${BASE_URL}/api/v1/public/cards/${data.publicId}`, { tags: { name: 'public card' } });
  check(page, { 'public card 200': (r) => r.status === 200 });
  const scan = http.get(`${BASE_URL}/p/${data.publicId}?src=qr`, { redirects: 0, tags: { name: 'qr redirect' } });
  check(scan, { 'qr redirect 302': (r) => r.status === 302 });
}

export function member(data) {
  const auth = { headers: { Authorization: `Bearer ${data.access}` } };
  check(http.get(`${BASE_URL}/api/v1/users/me`, Object.assign({ tags: { name: 'me' } }, auth)),
    { 'me 200': (r) => r.status === 200 });
  check(http.get(`${BASE_URL}/api/v1/cards`, Object.assign({ tags: { name: 'my cards' } }, auth)),
    { 'cards 200': (r) => r.status === 200 });
}

export function login(data) {
  check(authenticate(data.email), { 'login 200': (r) => r.status === 200 });
}

function authenticate(email) {
  return http.post(`${BASE_URL}/api/v1/auth/login`, JSON.stringify({ email, password: PASSWORD }),
    { headers: JSON_HEADERS, tags: { name: 'login' } });
}

function ok(response, step, ...statuses) {
  if (!statuses.includes(response.status)) {
    throw new Error(`${step} failed: ${response.status} ${response.body}`);
  }
  return response;
}
