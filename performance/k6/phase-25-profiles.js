import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const baseUrl = (__ENV.BASE_URL || '').replace(/\/$/, '');
const username = __ENV.PERF_USERNAME || '';
const password = __ENV.PERF_PASSWORD || '';
const profile = (__ENV.PROFILE || 'smoke').toLowerCase();
const thinkTime = Number(__ENV.THINK_TIME_SECONDS || 0.2);
const requestTimeout = __ENV.REQUEST_TIMEOUT || '10s';
const tokenRefreshSeconds = Number(__ENV.TOKEN_REFRESH_INTERVAL_SECONDS || 600);

let vuToken;
let vuTokenExpiresAt = 0;
const failedChecks = new Counter('phase25_failed_checks');
const searchLatency = new Trend('phase25_search_latency', true);

const profiles = {
  smoke: {
    scenarios: { smoke: { executor: 'constant-vus', vus: 1, duration: '15s', exec: 'search' } },
    thresholds: { 'phase25_search_latency': ['p(95)<5000', 'p(99)<10000'] },
  },
  ramp: {
    scenarios: {
      ramp: {
        executor: 'ramping-vus',
        startVUs: 1,
        stages: [
          { duration: '15s', target: 3 },
          { duration: '15s', target: 5 },
          { duration: '15s', target: 10 },
          { duration: '10s', target: 0 },
        ],
        gracefulRampDown: '5s',
        exec: 'search',
      },
    },
    thresholds: { 'phase25_search_latency': ['p(95)<5000', 'p(99)<10000'] },
  },
  steady: {
    scenarios: { steady: { executor: 'constant-vus', vus: 5, duration: '30s', exec: 'search' } },
    thresholds: { 'phase25_search_latency': ['p(95)<5000', 'p(99)<10000'] },
  },
};

if (!profiles[profile]) throw new Error('PROFILE must be smoke, ramp, or steady');
if (!Number.isFinite(thinkTime) || thinkTime < 0) throw new Error('THINK_TIME_SECONDS must be zero or greater');
if (!Number.isFinite(tokenRefreshSeconds) || tokenRefreshSeconds <= 0) throw new Error('TOKEN_REFRESH_INTERVAL_SECONDS must be positive');

export const options = {
  scenarios: profiles[profile].scenarios,
  thresholds: {
    http_req_failed: ['rate<0.01'],
    phase25_failed_checks: ['count==0'],
    ...profiles[profile].thresholds,
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
};

export function setup() {
  if (!baseUrl) throw new Error('BASE_URL is required');
  if (!username || !password) throw new Error('PERF_USERNAME and PERF_PASSWORD are required');
  return { token: authenticate() };
}

function authenticate() {
  const response = http.post(
    `${baseUrl}/api/auth/login`,
    JSON.stringify({ username, password }),
    { headers: { 'Content-Type': 'application/json' }, tags: { name: 'POST /api/auth/login' }, timeout: requestTimeout },
  );
  const ok = check(response, {
    'login returns HTTP 200': (r) => r.status === 200,
    'login includes access token': (r) => Boolean(r.json('accessToken')),
  });
  if (!ok) {
    failedChecks.add(1);
    throw new Error(`Authentication failed (HTTP ${response.status})`);
  }
  return response.json('accessToken');
}

function tokenForVu(data) {
  if (!vuToken || Date.now() >= vuTokenExpiresAt) {
    vuToken = vuToken ? authenticate() : data.token;
    vuTokenExpiresAt = Date.now() + tokenRefreshSeconds * 1000;
  }
  return vuToken;
}

export function search(data) {
  const response = http.get(
    `${baseUrl}/api/transactions?page=0&size=20&sort=transactionTimestamp,desc`,
    {
      headers: { Authorization: `Bearer ${tokenForVu(data)}` },
      timeout: requestTimeout,
      tags: { name: 'GET /api/transactions' },
    },
  );
  const ok = check(response, {
    'search returns HTTP 200': (r) => r.status === 200,
    'search response contains a page': (r) =>
      r.status === 200 && Array.isArray(r.json('content')),
  });
  if (!ok) failedChecks.add(1);
  searchLatency.add(response.timings.duration, { profile });
  sleep(thinkTime);
}
