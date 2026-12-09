import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

const baseUrl = (__ENV.BASE_URL || '').replace(/\/$/, '');
const username = __ENV.PERF_USERNAME || '';
const password = __ENV.PERF_PASSWORD || '';
const duration = __ENV.DURATION || '1m';
const vus = Number(__ENV.VUS || 5);
const thinkTime = Number(__ENV.THINK_TIME_SECONDS || 1);
const enableWrites = (__ENV.ENABLE_WRITES || 'false').toLowerCase() === 'true';
const accountReference = __ENV.ACCOUNT_REFERENCE || 'PERF-SYNTHETIC-ACCOUNT';
const tokenRefreshSeconds = Number(__ENV.TOKEN_REFRESH_INTERVAL_SECONDS || 600);

// k6 runs each VU in its own JS runtime, so this cache is per virtual user.
let vuToken;
let vuTokenExpiresAt = 0;

if (!Number.isInteger(vus) || vus < 1) throw new Error('VUS must be a positive integer');
if (!Number.isFinite(thinkTime) || thinkTime < 0) throw new Error('THINK_TIME_SECONDS must be zero or greater');

const failedChecks = new Counter('failed_checks');

const scenarios = {
  transaction_search: {
    executor: 'constant-vus',
    vus,
    duration,
    exec: 'searchTransactions',
  },
};

if (enableWrites) {
  scenarios.transaction_create = {
    executor: 'constant-vus',
    vus: Math.max(1, Number(__ENV.WRITE_VUS || 1)),
    duration,
    startTime: '0s',
    exec: 'createTransaction',
  };
}

export const options = {
  scenarios,
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: [
      { threshold: `p(95)<${Number(__ENV.P95_LIMIT_MS || 750)}`, abortOnFail: false },
      { threshold: `p(99)<${Number(__ENV.P99_LIMIT_MS || 1500)}`, abortOnFail: false },
    ],
    failed_checks: ['count==0'],
  },
};

export function setup() {
  // Validate runtime configuration here so k6 inspect can load the script
  // in CI without needing credentials or contacting an application.
  if (!baseUrl) throw new Error('BASE_URL is required, for example http://localhost:8080');
  if (!username || !password) throw new Error('PERF_USERNAME and PERF_PASSWORD are required');
  if (!Number.isFinite(tokenRefreshSeconds) || tokenRefreshSeconds <= 0) {
    throw new Error('TOKEN_REFRESH_INTERVAL_SECONDS must be a positive number');
  }

  return { token: authenticate() };
}

function authenticate() {
  const response = http.post(
    `${baseUrl}/api/auth/login`,
    JSON.stringify({ username, password }),
    { headers: { 'Content-Type': 'application/json' }, tags: { name: 'POST /api/auth/login' } },
  );

  const valid = check(response, {
    'login returns HTTP 200': (r) => r.status === 200,
    'login returns an access token': (r) => Boolean(r.json('accessToken')),
  });
  if (!valid) {
    failedChecks.add(1);
    throw new Error(`Login failed (HTTP ${response.status}); verify credentials and target environment.`);
  }
  return response.json('accessToken');
}

function tokenForVu(setupData) {
  if (!vuToken || Date.now() >= vuTokenExpiresAt) {
    vuToken = vuToken ? authenticate() : setupData.token;
    vuTokenExpiresAt = Date.now() + tokenRefreshSeconds * 1000;
  }
  return vuToken;
}

function authParams(token) {
  return {
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    timeout: __ENV.REQUEST_TIMEOUT || '10s',
  };
}

export function searchTransactions(data) {
  const response = http.get(
    `${baseUrl}/api/transactions?page=0&size=20&sort=transactionTimestamp,desc`,
    { ...authParams(tokenForVu(data)), tags: { name: 'GET /api/transactions' } },
  );
  const ok = check(response, {
    'transaction search returns HTTP 200': (r) => r.status === 200,
    'transaction search returns a page': (r) =>
      r.status === 200 && r.json('content') !== undefined && Array.isArray(r.json('content')),
  });
  if (!ok) failedChecks.add(1);
  sleep(thinkTime);
}

export function createTransaction(data) {
  const unique = `${Date.now()}-${__VU}-${__ITER}`;
  const payload = {
    transactionReference: `PERF-${unique}`.slice(0, 64),
    accountReference,
    amount: '12.3400',
    currency: 'INR',
    transactionType: 'CREDIT',
    transactionTimestamp: new Date().toISOString(),
    description: 'Synthetic k6 performance-test transaction; safe test data only',
  };
  const response = http.post(
    `${baseUrl}/api/transactions`,
    JSON.stringify(payload),
    { ...authParams(tokenForVu(data)), tags: { name: 'POST /api/transactions' } },
  );
  const ok = check(response, {
    'transaction create returns HTTP 201': (r) => r.status === 201,
  });
  if (!ok) failedChecks.add(1);
  sleep(thinkTime);
}
