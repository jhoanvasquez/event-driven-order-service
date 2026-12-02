import http from 'k6/http';
import { check } from 'k6';

// Load profile for POST /orders. Ramps to a target VU count, holds, then ramps down.
// Thresholds fail the run if tail latency or error rate regress — adjust to your SLOs.
export const options = {
  stages: [
    { duration: '30s', target: 50 },
    { duration: '2m', target: 50 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],      // < 1% errors
    http_req_duration: ['p(95)<500'],    // p95 under 500ms
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const BODY = JSON.stringify({
  lines: [{ sku: 'SKU-1', quantity: 1, unitPrice: { amount: 10.0, currency: 'USD' } }],
});

export default function () {
  // Unique idempotency key per request so each creates a new order.
  const key = `load-${__VU}-${__ITER}-${Date.now()}`;
  const res = http.post(`${BASE_URL}/orders`, BODY, {
    headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key },
  });
  check(res, { 'created (201)': (r) => r.status === 201 });
}
