import { customers } from '../lib/api.js';
import { expectEqual, expectError, expectInvalid, must, testCase } from '../lib/assert.js';
import { UNKNOWN_ID, createCustomer } from '../data/customer.js';

/** Từ khoá chỉ có trong các khách hàng của 1 ca. */
const uniqueKeyword = () => `Tim${Date.now()}${Math.floor(Math.random() * 10000)}`;

export default function () {
  testCase('Xem khách hàng', () => {
    const { id, cusNo } = createCustomer();
    expectEqual('đúng khách hàng', must(customers.get(id), 200).cusNo, cusNo);
    expectError('không tồn tại', customers.get(UNKNOWN_ID), 404, 'Customer ID not found');
    expectError('id không phải số', customers.get('abc'), 400, 'id: invalid value');
  });

  testCase('Tìm kiếm khách hàng', () => {
    const keyword = uniqueKeyword();
    const south = createCustomer({ fullName: `${keyword} Nam` });
    const north = createCustomer({ fullName: `${keyword} Bac`, provinceCode: '01' });
    const today = south.createdAt.slice(0, 10);
    const idsOf = (query) => must(customers.search(query), 200).items.map((item) => item.id);

    expectEqual('theo họ tên, không phân biệt hoa thường, mới nhất trước',
      idsOf({ keyword: keyword.toUpperCase() }), [north.id, south.id]);
    expectEqual('theo email', idsOf({ keyword: south.email }), [south.id]);
    expectEqual('theo SĐT', idsOf({ keyword: south.phone }), [south.id]);
    expectEqual('theo cusNo', idsOf({ cusNo: north.cusNo }), [north.id]);
    expectEqual('theo CCCD', idsOf({ cccd: north.cccd }), [north.id]);
    expectEqual('theo tỉnh', idsOf({ keyword, provinceCode: '01' }), [north.id]);
    expectEqual('theo vùng miền', idsOf({ keyword, region: 'SOUTH' }), [south.id]);
    expectEqual('theo ngày tạo, tính trọn ngày cuối', idsOf({ keyword, createdFrom: today, createdTo: today }),
      [north.id, south.id]);
    expectEqual('không có kết quả', idsOf({ keyword, region: 'CENTRAL' }), []);
    expectError('khoảng ngày ngược', customers.search({ createdFrom: '2026-12-31', createdTo: '2026-01-01' }), 400,
      'createdFrom must be before or equal to createdTo');
  });

  testCase('Phân trang', () => {
    const keyword = uniqueKeyword();
    const [first, second, third] = [1, 2, 3].map(() => createCustomer({ fullName: keyword }));
    const pageOf = (page) => {
      const result = must(customers.search({ keyword, page, size: 2 }), 200);
      return [result.items.map((item) => item.id), result.totalElements, result.totalPages];
    };

    expectEqual('trang 1', pageOf(1), [[third.id, second.id], 3, 2]);
    expectEqual('trang 2 không lặp, không sót', pageOf(2), [[first.id], 3, 2]);
    expectInvalid('trang 0', customers.search({ page: 0 }), 'page');
    expectInvalid('quá 100 dòng mỗi trang', customers.search({ size: 101 }), 'size');
  });
}
