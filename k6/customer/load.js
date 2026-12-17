// Nhiều request cùng lúc trên dữ liệu lớn, mỗi response đều được kiểm tra đúng/sai.
// Chạy data/seed-customers.js trước. RATE: số lượt mỗi giây, DURATION: thời gian giữ tải
import exec from 'k6/execution';
import { customers } from '../lib/api.js';
import { checkBulk, must } from '../lib/assert.js';
import { adminSession, shareAdminSession } from '../lib/http.js';
import {
  CUSTOMER_TYPE, EMAIL_DOMAIN, customerBody, pick, randomInt, randomName, randomStart,
} from '../data/customer.js';

const RATE = Number(__ENV.RATE || 50);
const VUS = RATE; // đủ để giữ tải khi mỗi lượt mất tới 1 giây
const SAMPLE_PAGES = 20;
const MAX_PAGE = 1000; // giới hạn của API
const PROVINCE_CODES = ['01', '48', '79'];

const OPERATIONS = {
  view: { weight: 40, maxP95: 300, run: ({ sample }) => {
    const { id, cusNo } = ownCustomer(sample);
    checkBulk('xem: đúng khách hàng', customers.get(id), 200, (found) => found.cusNo === cusNo);
  } },
  search_cccd: { weight: 15, maxP95: 300, run: ({ sample }) => {
    const { id, cccd } = ownCustomer(sample);
    checkBulk('tìm theo CCCD: đúng 1 khách hàng', customers.search({ cccd }), 200,
      ({ items }) => items.length === 1 && items[0].id === id);
  } },
  search_keyword: { weight: 10, maxP95: 500, run: () => {
    const keyword = randomName();
    checkBulk('tìm theo họ tên: kết quả khớp từ khoá', customers.search({ keyword }), 200,
      ({ items }) => items.every((item) => item.fullName.includes(keyword)));
  } },
  list_page: { weight: 10, maxP95: 500, run: ({ lastPage }) => {
    const page = 1 + randomInt(lastPage);
    checkBulk('lật trang: đúng trang, mới nhất trước', customers.search({ page, size: 100 }), 200,
      (result) => result.page === page && result.items.every((item, i) => i === 0 || result.items[i - 1].id > item.id));
  } },
  update: { weight: 15, maxP95: 500, run: ({ sample }) => {
    const { id, phone, email } = ownCustomer(sample);
    const body = {
      phone, email, fullName: randomName(), address: `So ${Date.now()}`,
      provinceCode: pick(PROVINCE_CODES), customerTypeCode: CUSTOMER_TYPE,
    };
    checkBulk('admin sửa: thành công', customers.update(id, body), 200);
    checkBulk('admin sửa: đọc lại đúng thông tin vừa sửa', customers.get(id), 200,
      (saved) => Object.keys(body).every((field) => saved[field] === body[field]));
  } },
  create: { weight: 10, maxP95: 500, run: ({ start }) => {
    const body = customerBody(start + exec.scenario.iterationInTest);
    checkBulk('thêm: thành công', customers.create(body), 200, (saved) => saved.cccd === body.cccd);
  } },
};

/** Mỗi VU dùng phần khách hàng riêng, nên không VU nào sửa đè dữ liệu VU khác đang kiểm tra. */
const ownCustomer = (sample) => {
  const perVu = Math.floor(sample.length / VUS);
  return sample[(exec.vu.idInTest % VUS) + VUS * randomInt(perVu)];
};

function pickOperation() {
  let ticket = randomInt(100);
  return Object.entries(OPERATIONS).find(([, { weight }]) => (ticket -= weight) < 0);
}

export const options = {
  scenarios: {
    load: {
      executor: 'ramping-arrival-rate', timeUnit: '1s', startRate: 0, preAllocatedVUs: VUS,
      stages: [{ target: RATE, duration: '10s' }, { target: RATE, duration: __ENV.DURATION || '1m' }],
    },
  },
  thresholds: {
    checks: ['rate==1'],
    http_req_failed: ['rate==0'],
    dropped_iterations: ['count==0'], // khác 0 là app không theo kịp RATE
    ...Object.fromEntries(Object.entries(OPERATIONS)
      .map(([name, { maxP95 }]) => [`http_req_duration{op:${name}}`, [`p(95)<${maxP95}`]])),
  },
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
};

export function setup() {
  const pageOf = (page) => must(customers.search({ keyword: EMAIL_DOMAIN, page, size: 100 }), 200);

  const { totalElements, totalPages } = pageOf(1);
  const lastPage = Math.min(totalPages, MAX_PAGE);
  // Lấy mẫu rải đều trên toàn bộ dữ liệu, không chỉ các khách hàng mới nhất
  const pages = Math.min(lastPage, SAMPLE_PAGES);
  const sample = Array.from({ length: pages }, (_, i) => pageOf(1 + Math.floor((i * lastPage) / pages)).items)
    .flat()
    .map(({ id, cusNo, cccd, phone, email }) => ({ id, cusNo, cccd, phone, email }));
  if (sample.length < VUS) {
    throw new Error(`Chỉ có ${sample.length} khách hàng mẫu, cần ít nhất ${VUS}. Chạy data/seed-customers.js trước`);
  }

  console.log(`Chạy ${RATE} lượt/giây trên ${totalElements} khách hàng mẫu`);
  return { session: adminSession(), sample, lastPage, start: randomStart() };
}

export default function (data) {
  shareAdminSession(data.session);
  const [name, { run }] = pickOperation();
  exec.vu.metrics.tags.op = name;
  run(data);
}
