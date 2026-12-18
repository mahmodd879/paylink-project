import http from 'k6/http';
import { check, fail } from 'k6';
import { uuidv4 } from 'https://jslib.k6.io/k6-utils/1.4.0/index.js';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const BILLER = __ENV.BILLER_CODE || 'ELECTRO';
const SERVICE = __ENV.SERVICE_CODE || 'ELECTRICITY';
const CUSTOMERS = parseInt(__ENV.CUSTOMERS || '50');
const RATE = parseInt(__ENV.RATE || '20');
const JSON_HEADERS = { 'Content-Type': 'application/json' };

export const options = {
  setupTimeout: '10m',
  scenarios: {
    payments: {
      executor: 'constant-arrival-rate',
      rate: RATE, timeUnit: '1s', duration: '1m',
      preAllocatedVUs: Math.max(50, Math.ceil(RATE * 1.5)),
      maxVUs: Math.max(100, Math.ceil(RATE * 1.5)),
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<3000'],
  },
};

export function setup() {
  const accounts = [];
  for (let i = 0; i < CUSTOMERS; i++) {
    const phone = '010' + Math.floor(10000000 + Math.random() * 89999999);
    const c = http.post(`${BASE}/api/v1/customers`, JSON.stringify({
      fullName: 'Load Test ' + i, phone: phone,
      email: `lt${phone}@example.com`, password: 'LoadTest#123',
    }), { headers: JSON_HEADERS });
    if (c.status !== 201) fail(`customer ${i}: ${c.status} ${c.body}`);
    const { customerId, walletId } = c.json();
    const t = http.post(`${BASE}/api/v1/wallets/${walletId}/top-ups/card`,
      JSON.stringify({ amount: 9000 }), { headers: JSON_HEADERS });
    if (t.status !== 201) fail(`top-up ${i}: ${t.status} ${t.body}`);
    accounts.push({ customerId, walletId });
  }
  console.log(`prepared ${accounts.length} funded wallets`);
  return { accounts };
}

export default function (data) {
  const a = data.accounts[Math.floor(Math.random() * data.accounts.length)];
  const inquiry = http.post(`${BASE}/api/v1/bill-inquiries`, JSON.stringify({
    customerId: a.customerId, billerCode: BILLER, serviceCode: SERVICE,
    inputFields: { meterNumber: '12345' },
  }), { headers: JSON_HEADERS });
  if (!check(inquiry, { 'inquiry 2xx': (r) => r.status >= 200 && r.status < 300 })) return;

  const payment = http.post(`${BASE}/api/v1/payments`, JSON.stringify({
    customerId: a.customerId, walletId: a.walletId,
    inquiryId: inquiry.json('inquiryId'), billerCode: BILLER, serviceCode: SERVICE,
  }), { headers: { ...JSON_HEADERS, 'Idempotency-Key': uuidv4() } });
  check(payment, {
    'payment 2xx': (r) => r.status >= 200 && r.status < 300,
    'payment completed': (r) => r.json('state') === 'COMPLETED',
  });
}
