-- PC Store: clean master data. Requires V1__init_schema.sql.
-- Contains only core system reference data (users, suppliers, base categories,
-- base brands, payment methods, and category-level warranty policies).
-- All real products, inventory, and persona-driven transactions are loaded in V3.

-- ============================================================================
-- MASTER DATA: 77 records across 6 core tables (zero fake/demo products)
-- Uses fixed IDs 10001..10040. All user passwords: Demo@123456 (BCrypt).
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 01. IDENTITY & AUTHENTICATION
-- ---------------------------------------------------------------------------

-- users: 40 records (10 staff/admin + 30 customers across 6 buyer personas)
INSERT INTO users (id, username, password_hash, full_name, email, phone_number, address, citizen_identification_card, role, status, token_version, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    -- Quản trị & Nhân sự vận hành (10001..10010)
    (10001, 'demo_admin',       '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Nguyễn Quản Trị',       'demo_admin@pcstore.vn',       '0901000001', '128 Thái Hà, Đống Đa, Hà Nội',        '001099000001', 0, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10002, 'demo_manager',     '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Trần Minh Quân',        'demo_manager@pcstore.vn',     '0901000002', '128 Thái Hà, Đống Đa, Hà Nội',        '001099000002', 1, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10003, 'demo_warehouse',   '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Lê Văn Kho',            'demo_warehouse@pcstore.vn',   '0901000003', '45 Giải Phóng, Hai Bà Trưng, Hà Nội', '001099000003', 3, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10004, 'demo_warehouse02', '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Phạm Đức Mạnh',         'demo_warehouse02@pcstore.vn', '0901000004', '45 Giải Phóng, Hai Bà Trưng, Hà Nội', '001099000004', 3, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10005, 'demo_sales',       '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Nguyễn Thị Thu Hà',     'demo_sales@pcstore.vn',       '0901000005', '128 Thái Hà, Đống Đa, Hà Nội',        '001099000005', 4, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10006, 'demo_sales02',     '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Hoàng Lan Anh',         'demo_sales02@pcstore.vn',     '0901000006', '128 Thái Hà, Đống Đa, Hà Nội',        '001099000006', 4, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10007, 'demo_tech',        '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Vũ Tuấn Anh',           'demo_tech@pcstore.vn',        '0901000007', '128 Thái Hà, Đống Đa, Hà Nội',        '001099000007', 5, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10008, 'demo_tech02',      '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Đặng Quang Huy',        'demo_tech02@pcstore.vn',      '0901000008', '128 Thái Hà, Đống Đa, Hà Nội',        '001099000008', 5, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10009, 'demo_manager02',   '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Bùi Quốc Bảo',          'demo_manager02@pcstore.vn',   '0901000009', '78 Hoàng Hoa Thám, Tân Bình, TP.HCM', '001099000009', 1, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10010, 'demo_tech03',      '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Đỗ Hoàng Nam',          'demo_tech03@pcstore.vn',      '0901000010', '78 Hoàng Hoa Thám, Tân Bình, TP.HCM', '001099000010', 5, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    -- Khách hàng (10011..10040)
    (10011, 'demo_customer01',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Nguyễn Minh An',        'customer01@example.com',      '0901000011', '12 Xuân Thủy, Cầu Giấy, Hà Nội',      '001099000011', 2, 1, 0, 0, 10001, '2026-07-05 08:00:00', 10001, '2026-07-05 08:00:00'),
    (10012, 'demo_customer02',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Trần Thanh Bình',       'customer02@example.com',      '0901000012', '24 Nguyễn Trãi, Thanh Xuân, Hà Nội',  '001099000012', 2, 1, 0, 0, 10001, '2026-07-06 08:00:00', 10001, '2026-07-06 08:00:00'),
    (10013, 'demo_customer03',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Lê Hoàng Chi',          'customer03@example.com',      '0901000013', '88 Láng Hạ, Đống Đa, Hà Nội',         '001099000013', 2, 1, 0, 0, 10001, '2026-07-07 08:00:00', 10001, '2026-07-07 08:00:00'),
    (10014, 'demo_customer04',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Phạm Hải Dương',        'customer04@example.com',      '0901000014', '56 Kim Mã, Ba Đình, Hà Nội',          '001099000014', 2, 1, 0, 0, 10001, '2026-07-08 08:00:00', 10001, '2026-07-08 08:00:00'),
    (10015, 'demo_customer05',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Hoàng Gia Hân',         'customer05@example.com',      '0901000015', '102 Phố Huế, Hai Bà Trưng, Hà Nội',   '001099000015', 2, 1, 0, 0, 10001, '2026-07-09 08:00:00', 10001, '2026-07-09 08:00:00'),
    (10016, 'demo_customer06',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Đặng Trung Hiếu',       'customer06@example.com',      '0901000016', '35 Cầu Giấy, Cầu Giấy, Hà Nội',       '001099000016', 2, 1, 0, 0, 10001, '2026-07-10 08:00:00', 10001, '2026-07-10 08:00:00'),
    (10017, 'demo_customer07',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Vũ Ngọc Khánh',         'customer07@example.com',      '0901000017', '19 Lê Văn Lương, Cầu Giấy, Hà Nội',   '001099000017', 2, 1, 0, 0, 10001, '2026-07-11 08:00:00', 10001, '2026-07-11 08:00:00'),
    (10018, 'demo_customer08',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Bùi Mai Linh',          'customer08@example.com',      '0901000018', '74 Trần Duy Hưng, Cầu Giấy, Hà Nội',  '001099000018', 2, 1, 0, 0, 10001, '2026-07-12 08:00:00', 10001, '2026-07-12 08:00:00'),
    (10019, 'demo_customer09',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Đỗ Quang Minh',         'customer09@example.com',      '0901000019', '210 Xã Đàn, Đống Đa, Hà Nội',         '001099000019', 2, 1, 0, 0, 10001, '2026-07-13 08:00:00', 10001, '2026-07-13 08:00:00'),
    (10020, 'demo_customer10',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Ngô Thu Trang',         'customer10@example.com',      '0901000020', '48 Chùa Bộc, Đống Đa, Hà Nội',        '001099000020', 2, 1, 0, 0, 10001, '2026-07-14 08:00:00', 10001, '2026-07-14 08:00:00'),
    (10021, 'demo_customer11',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Nguyễn Đức Anh',        'customer11@example.com',      '0901000021', '15 Cách Mạng Tháng 8, Quận 3, TP.HCM','001099000021', 2, 1, 0, 0, 10001, '2026-07-15 08:00:00', 10001, '2026-07-15 08:00:00'),
    (10022, 'demo_customer12',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Trần Quốc Hưng',        'customer12@example.com',      '0901000022', '92 Điện Biên Phủ, Bình Thạnh, TP.HCM','001099000022', 2, 1, 0, 0, 10001, '2026-07-16 08:00:00', 10001, '2026-07-16 08:00:00'),
    (10023, 'demo_customer13',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Lê Minh Khôi',          'customer13@example.com',      '0901000023', '41 Võ Văn Tần, Quận 3, TP.HCM',       '001099000023', 2, 1, 0, 0, 10001, '2026-07-17 08:00:00', 10001, '2026-07-17 08:00:00'),
    (10024, 'demo_customer14',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Phạm Tuấn Kiệt',        'customer14@example.com',      '0901000024', '118 Nguyễn Thị Minh Khai, Q1, TP.HCM','001099000024', 2, 1, 0, 0, 10001, '2026-07-18 08:00:00', 10001, '2026-07-18 08:00:00'),
    (10025, 'demo_customer15',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Hoàng Nhật Long',       'customer15@example.com',      '0901000025', '256 Lý Thường Kiệt, Quận 10, TP.HCM', '001099000025', 2, 1, 0, 0, 10001, '2026-07-19 08:00:00', 10001, '2026-07-19 08:00:00'),
    (10026, 'demo_customer16',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Võ Thị Thảo My',        'customer16@example.com',      '0901000026', '64 Lê Duẩn, Hải Châu, Đà Nẵng',       '001099000026', 2, 1, 0, 0, 10001, '2026-07-20 08:00:00', 10001, '2026-07-20 08:00:00'),
    (10027, 'demo_customer17',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Phan Bảo Ngọc',         'customer17@example.com',      '0901000027', '105 Nguyễn Văn Linh, Hải Châu, ĐN',   '001099000027', 2, 1, 0, 0, 10001, '2026-07-21 08:00:00', 10001, '2026-07-21 08:00:00'),
    (10028, 'demo_customer18',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Trương Gia Phúc',       'customer18@example.com',      '0901000028', '32 Trần Phú, Hải Châu, Đà Nẵng',      '001099000028', 2, 1, 0, 0, 10001, '2026-07-22 08:00:00', 10001, '2026-07-22 08:00:00'),
    (10029, 'demo_customer19',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Dương Phương Thảo',     'customer19@example.com',      '0901000029', '77 Phạm Văn Đồng, Bắc Từ Liêm, HN',   '001099000029', 2, 1, 0, 0, 10001, '2026-07-23 08:00:00', 10001, '2026-07-23 08:00:00'),
    (10030, 'demo_customer20',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Lý Hoài Thương',        'customer20@example.com',      '0901000030', '140 Tôn Đức Thắng, Đống Đa, Hà Nội',  '001099000030', 2, 1, 0, 0, 10001, '2026-07-24 08:00:00', 10001, '2026-07-24 08:00:00'),
    (10031, 'demo_customer21',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Nguyễn Thành Đạt',      'customer21@example.com',      '0901000031', '52 Nguyễn Chí Thanh, Đống Đa, HN',    '001099000031', 2, 1, 0, 0, 10001, '2026-07-25 08:00:00', 10001, '2026-07-25 08:00:00'),
    (10032, 'demo_customer22',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Trần Hữu Phước',        'customer22@example.com',      '0901000032', '28 Phan Xích Long, Phú Nhuận, HCM',   '001099000032', 2, 1, 0, 0, 10001, '2026-07-26 08:00:00', 10001, '2026-07-26 08:00:00'),
    (10033, 'demo_customer23',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Lê Quang Vinh',         'customer23@example.com',      '0901000033', '89 Hoàng Quốc Việt, Cầu Giấy, HN',    '001099000033', 2, 1, 0, 0, 10001, '2026-07-27 08:00:00', 10001, '2026-07-27 08:00:00'),
    (10034, 'demo_customer24',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Phạm Khánh Duy',        'customer24@example.com',      '0901000034', '175 Trường Chinh, Thanh Xuân, HN',    '001099000034', 2, 1, 0, 0, 10001, '2026-07-28 08:00:00', 10001, '2026-07-28 08:00:00'),
    (10035, 'demo_customer25',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Đinh Xuân Trường',      'customer25@example.com',      '0901000035', '61 Nguyễn Hữu Cảnh, Bình Thạnh, HCM', '001099000035', 2, 1, 0, 0, 10001, '2026-07-29 08:00:00', 10001, '2026-07-29 08:00:00'),
    (10036, 'demo_customer26',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Cao Tiến Dũng',         'customer26@example.com',      '0901000036', '14 Quang Trung, Hà Đông, Hà Nội',     '001099000036', 2, 1, 0, 0, 10001, '2026-08-01 08:00:00', 10001, '2026-08-01 08:00:00'),
    (10037, 'demo_customer27',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Tạ Minh Đức',           'customer27@example.com',      '0901000037', '95 Lê Trọng Tấn, Thanh Xuân, Hà Nội', '001099000037', 2, 1, 0, 0, 10001, '2026-08-02 08:00:00', 10001, '2026-08-02 08:00:00'),
    (10038, 'demo_customer28',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Mai Nhật Hoàng',        'customer28@example.com',      '0901000038', '203 Cộng Hòa, Tân Bình, TP.HCM',      '001099000038', 2, 1, 0, 0, 10001, '2026-08-03 08:00:00', 10001, '2026-08-03 08:00:00'),
    (10039, 'demo_customer29',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Chu Hải Nam',           'customer29@example.com',      '0901000039', '39 Hàm Nghi, Nam Từ Liêm, Hà Nội',    '001099000039', 2, 1, 0, 0, 10001, '2026-08-04 08:00:00', 10001, '2026-08-04 08:00:00'),
    (10040, 'demo_customer30',  '$2a$10$c67h/iZZTnuooeoeT947x.Ghrrn2bFCQqbeNOlpIdnVgRd0/YeHyq', 'Kiều Khánh Linh',       'customer30@example.com',      '0901000040', '82 Trần Hưng Đạo, Hoàn Kiếm, Hà Nội', '001099000040', 2, 1, 0, 0, 10001, '2026-08-05 08:00:00', 10001, '2026-08-05 08:00:00');

-- ---------------------------------------------------------------------------
-- 02. SUPPLIERS (10 nhà phân phối CNTT chính hãng)
-- ---------------------------------------------------------------------------

INSERT INTO suppliers (id, code, name, contact_person, email, phone_number, address, tax_code, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'NCC-SYNNEX',   'Synnex FPT Distribution',        'Nguyễn Văn Hùng',   'sales@synnexfpt.vn',     '02473006666', 'Số 10 Phạm Văn Bạch, Cầu Giấy, Hà Nội',   '0101248141', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'NCC-DGW',      'Digiworld Corporation (DGW)',    'Trần Thị Kim Oanh', 'b2b@digiworld.com.vn',   '02839290059', '195-197 Nguyễn Thái Bình, Quận 1, TP.HCM','0302861742', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'NCC-THUYLINH', 'Công ty TNHH Thương mại Thủy Linh','Lê Quang Trung',  'kd@thuylinh.vn',         '02435371525', '33 Thái Hà, Đống Đa, Hà Nội',             '0101053821', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'NCC-VIENSON',  'Công ty TNHH Công nghệ Viễn Sơn','Phạm Minh Tuấn',    'contact@vienson.vn',     '02838326085', '162 Bùi Thị Xuân, Quận 1, TP.HCM',        '0301451581', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'NCC-MAIHOANG', 'Công ty TNHH Tin học Mai Hoàng', 'Hoàng Mạnh Cường',  'dealer@maihoang.com.vn', '02435377109', '241 Phố Vọng, Hai Bà Trưng, Hà Nội',      '0101282681', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'NCC-SPC',      'Công ty Cổ phần Máy tính Vĩnh Xuân','Đỗ Hồng Sơn',    'kinhdoanh@spc.com.vn',   '02439711108', '39 Trần Quốc Toản, Hoàn Kiếm, Hà Nội',    '0100789421', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'NCC-ANPHAT',   'An Phát IT Distribution',        'Vũ Hải Nam',        'phanphoi@anphatpc.vn',   '02435637003', '49 Thái Hà, Đống Đa, Hà Nội',             '0101476445', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'NCC-MINHTHONG','Công ty TNHH TM DV Minh Thông',  'Bùi Thanh Hải',     'sales@minhthong.com.vn', '02839252256', '248 Nguyễn Đình Chiểu, Quận 3, TP.HCM',   '0302551789', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'NCC-ELITE',    'Công ty Cổ phần Công nghệ Elite','Ngô Thị Minh Tâm',  'info@elite-jsc.com',     '02835123959', '289/1 Ung Văn Khiêm, Bình Thạnh, TP.HCM', '0301874512', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'NCC-PSD',      'Công ty CP Dịch vụ Phân phối PSD','Đặng Quốc Việt',   'b2b@psd.com.vn',         '02839115578', 'Tầng 2, 1-5 Lê Duẩn, Quận 1, TP.HCM',     '0305482862', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- ---------------------------------------------------------------------------
-- 03. BASE CATALOG: categories & brands (clean, without fake products)
-- ---------------------------------------------------------------------------

-- categories: 10 base records
INSERT INTO categories (id, name, slug, description, status, parent_id, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'Linh kiện',      'linh-kien',      'Danh mục Linh kiện phần cứng máy tính chính hãng', 1, NULL,  0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'CPU',            'cpu',            'Bộ vi xử lý CPU Intel và AMD cho PC',              1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'Mainboard',      'mainboard',      'Bo mạch chủ máy tính chuẩn ATX, mATX, ITX',        1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'RAM',            'ram',            'Bộ nhớ trong RAM DDR4, DDR5 hiệu năng cao',        1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'SSD',            'ssd',            'Ổ cứng thể rắn SSD NVMe M.2 và SATA tốc độ cao',   1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'Card đồ họa',    'card-do-hoa',    'Card màn hình VGA NVIDIA GeForce và AMD Radeon',   1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'Phụ kiện',       'phu-kien',       'Phụ kiện máy tính và Gaming Gear chính hãng',      1, NULL,  0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'Laptop',         'laptop',         'Máy tính xách tay Gaming, Đồ họa và Văn phòng',    1, NULL,  0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'Bộ nâng cấp PC', 'bo-nang-cap-pc', 'Cấu hình PC lắp ráp đồng bộ và combo nâng cấp PC', 1, NULL,  0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'Màn hình',       'man-hinh',       'Màn hình Gaming tần số quét cao và màn hình đồ họa',1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- brands: 10 base records
INSERT INTO brands (id, name, slug, description, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'Intel',    'intel',    'Thương hiệu vi xử lý và công nghệ bán dẫn Intel',          1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'MSI',      'msi',      'Thương hiệu Laptop Gaming, Mainboard và Card đồ họa MSI',   1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'Kingston', 'kingston', 'Thương hiệu bộ nhớ RAM và ổ cứng lưu trữ Kingston',        1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'Samsung',  'samsung',  'Thương hiệu ổ cứng SSD, Màn hình và Laptop Samsung',       1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'ASUS',     'asus',     'Thương hiệu ASUS / ROG Laptop, Linh kiện PC và Màn hình',  1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'Corsair',  'corsair',  'Thương hiệu RAM, Nguồn PSU, Case và Gaming Gear Corsair',  1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'Logitech', 'logitech', 'Thương hiệu chuột, bàn phím và tai nghe Logitech / G',     1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'Lenovo',   'lenovo',   'Thương hiệu Laptop ThinkPad, IdeaPad và Legion Lenovo',    1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'Dell',     'dell',     'Thương hiệu Laptop XPS, Inspiron, Alienware và Màn hình',  1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'HP',       'hp',       'Thương hiệu Laptop Pavilion, Envy, Victus và Omen HP',      1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- ---------------------------------------------------------------------------
-- 04. PAYMENT METHODS
-- ---------------------------------------------------------------------------

INSERT INTO payment_methods (id, code, name, type, bank_name, account_number, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'COD',     'Thanh toán khi nhận hàng (COD)', 0, NULL,              NULL,  1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'ZALOPAY', 'Thanh toán trực tuyến ZaloPay',  1, 'ZaloPay Sandbox', '554', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- ---------------------------------------------------------------------------
-- 05. CATEGORY-LEVEL WARRANTY POLICIES (áp dụng cho toàn bộ sản phẩm thật ở V3)
-- ---------------------------------------------------------------------------

INSERT INTO warranty_policy (id, name, duration_days, description, target_type, target_id, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'Bảo hành Linh kiện PC chính hãng 36 tháng',  1095, 'Áp dụng bảo hành chính hãng 36 tháng cho CPU, Mainboard, RAM, SSD, VGA, PSU, Case, Tản nhiệt.', 0, 10001, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'Bảo hành Phụ kiện & Gaming Gear 12 tháng',    365, 'Áp dụng bảo hành đổi mới lỗi nhà sản xuất trong 12 tháng cho Bàn phím, Chuột, Tai nghe.',      0, 10007, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'Bảo hành Laptop chính hãng 24 tháng',         730, 'Áp dụng bảo hành chính hãng 24 tháng cho toàn bộ sản phẩm Laptop Gaming và Văn phòng.',        0, 10008, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'Bảo hành Bộ PC lắp ráp đồng bộ 24 tháng',     730, 'Bảo hành đồng bộ 24 tháng tại trung tâm kỹ thuật PC Store cho cấu hình PC và Bộ nâng cấp.',    0, 10009, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'Bảo hành Màn hình máy tính 24 tháng',         730, 'Áp dụng bảo hành chính hãng 24 tháng cho màn hình máy tính (bao gồm điểm chết theo tiêu chuẩn).', 0, 10010, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');
