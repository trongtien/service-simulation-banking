// Kiểm thử đúng/sai theo module. MODULE: chỉ chạy một số module, vd customer
import { group } from 'k6';
import customerCreate from './customer/create.js';
import customerUpdate from './customer/update.js';
import customerDelete from './customer/delete.js';
import customerSearch from './customer/search.js';

const MODULES = {
  customer: { create: customerCreate, update: customerUpdate, delete: customerDelete, search: customerSearch },
};

const selected = __ENV.MODULE ? __ENV.MODULE.split(',') : Object.keys(MODULES);
const unknown = selected.filter((name) => !MODULES[name]);
if (unknown.length > 0) {
  throw new Error(`Không có module ${unknown.join(', ')}. Các module: ${Object.keys(MODULES).join(', ')}`);
}

export const options = {
  vus: 1,
  iterations: 1,
  thresholds: {
    checks: ['rate==1'],
    http_req_failed: ['rate==0'],
  },
};

export default function () {
  selected.forEach((module) => Object.entries(MODULES[module])
    .forEach(([file, run]) => group(`${module}/${file}`, run)));
}
