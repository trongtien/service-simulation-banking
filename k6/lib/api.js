import { send } from './http.js';

export const auth = {
  register: (body) => send('POST', '/auth/register', { body, token: null }),
  login: (body) => send('POST', '/auth/login', { body, token: null }),
  me: (token) => send('GET', '/auth/me', { token }),
};

export const provinces = {
  list: () => send('GET', '/provinces'),
};

export const customers = {
  create: (body) => send('POST', '/customers', { body }),
  get: (id) => send('GET', `/customers/${id}`),
  update: (id, body, token) => send('PUT', `/customers/${id}`, { body, token }),
  remove: (id) => send('DELETE', `/customers/${id}`),
  search: (query) => send('GET', '/customers', { query }),
};

export const accounts = {
  open: (body) => send('POST', '/accounts', { body }),
  close: (id, reason) => send('DELETE', `/accounts/${id}`, { query: { reason } }),
};

export const reports = {
  exportFinancial: (query) => send('GET', '/reports/financial/export', { query }),
};
