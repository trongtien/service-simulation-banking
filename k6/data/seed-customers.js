// Tạo số lượng lớn khách hàng mẫu. TOTAL: số khách hàng, VUS: số luồng tạo cùng lúc
import exec from 'k6/execution';
import { customers, provinces } from '../lib/api.js';
import { checkBulk, expectEqual, must, testCase } from '../lib/assert.js';
import { adminSession, shareAdminSession } from '../lib/http.js';
import { EMAIL_DOMAIN, customerBody, pick, randomStart } from './customer.js';

const TOTAL = Number(__ENV.TOTAL || 10000);

export const options = {
  scenarios: {
    seed: { executor: 'shared-iterations', vus: Number(__ENV.VUS || 20), iterations: TOTAL, maxDuration: '2h' },
  },
  thresholds: {
    checks: ['rate==1'],
    http_req_failed: ['rate==0'],
  },
};

const countSeeded = () => must(customers.search({ keyword: EMAIL_DOMAIN, size: 1 }), 200).totalElements;

export function setup() {
  return {
    session: adminSession(),
    start: randomStart(),
    before: countSeeded(),
    provinceCodes: must(provinces.list(), 200).map((province) => province.code),
  };
}

export default function ({ session, start, provinceCodes }) {
  shareAdminSession(session);
  const body = customerBody(start + exec.scenario.iterationInTest, { provinceCode: pick(provinceCodes) });
  checkBulk('tạo khách hàng thành công', customers.create(body), 200, (saved) => saved.cccd === body.cccd);
}

export function teardown({ before }) {
  testCase('Sau khi tạo', () => {
    const total = countSeeded();
    expectEqual(`database tăng đúng ${TOTAL} khách hàng`, total - before, TOTAL);
    console.log(`Đang có ${total} khách hàng mẫu`);
  });
}
