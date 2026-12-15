// Đo thời gian export và mức độ export làm chậm API khác. App phải có sẵn dữ liệu giao dịch.
import { customers, reports } from '../lib/api.js';
import { checkBulk } from '../lib/assert.js';
import { adminSession, shareAdminSession } from '../lib/http.js';
import { check } from 'k6';

const VUS = Number(__ENV.VUS || 1); // số người export cùng lúc
const QUERY = {
  fromDate: __ENV.FROM || '2026-01-01',
  toDate: __ENV.TO || '2026-12-31',
  format: __ENV.FORMAT || 'PDF',
};

// idle: 30 giây đầu chưa có export. busy: 30 giây sau, cùng lúc với export
const normalApi = (startTime) => ({
  executor: 'constant-arrival-rate', exec: 'searchCustomers', rate: 20, duration: '30s',
  preAllocatedVUs: 20, maxVUs: 100, startTime,
});

export const options = {
  scenarios: {
    idle: normalApi('0s'),
    busy: normalApi('30s'),
    export: { executor: 'constant-vus', exec: 'exportReport', vus: VUS, duration: '30s', startTime: '30s' },
  },
  thresholds: {
    checks: ['rate==1'],
    'http_req_duration{scenario:idle}': ['p(95)<300'],
    'http_req_duration{scenario:busy}': ['p(95)<300'],
    'http_req_duration{scenario:export}': ['p(95)<3000'],
    'http_reqs{scenario:export}': ['count>0'],
  },
  summaryTrendStats: ['med', 'p(95)', 'max'],
};

export const setup = () => adminSession();

export function searchCustomers(session) {
  shareAdminSession(session);
  checkBulk('tìm khách hàng: 200', customers.search({ page: 1, size: 20 }), 200);
}

export function exportReport(session) {
  shareAdminSession(session);
  check(reports.exportFinancial(QUERY), { 'export: 200': (res) => res.status === 200 });
}
