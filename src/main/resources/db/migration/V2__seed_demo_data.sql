-- PC Store: demo data. Requires V1__init_schema.sql.
-- Flyway loads this file once, after the initial schema.

-- ============================================================================
-- DEMO DATA: 551 records across 32 tables; account_challenges starts empty
-- ============================================================================

-- Uses fixed IDs >= 10001. Intended for a fresh development database.
-- Each user's password matches its username (BCrypt). All sample refresh tokens are revoked.
-- No TRUNCATE, DELETE or disabling of foreign-key checks.

-- ---------------------------------------------------------------------------
-- 01. IDENTITY & AUTHENTICATION
-- ---------------------------------------------------------------------------

-- users: 6 records (1 per role; password = username)
INSERT INTO users (id, username, password_hash, full_name, email, phone_number, address, citizen_identification_card, role, status, token_version, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'demo_admin', '$2a$10$CmloJGt6xTMUpqZfId9o7esTTbl5T2o4QDsomQB5jevBCJ9sFAck.', 'Quản trị viên Demo', 'demo_admin@example.com', '0901000001', '1 Đường Demo, Hà Nội', '001099000001', 0, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10002, 'demo_manager', '$2a$10$v.SnxTbfv/tcIRI9/Q25Vu2LSed8NfdKfcrDgHEr7AmUQ2j27/Dkq', 'Quản lý Demo', 'demo_manager@example.com', '0901000002', '2 Đường Demo, Hà Nội', '001099000002', 1, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10003, 'demo_warehouse', '$2a$10$Fb.lhFMO27b.27f1rJEeCOhs/ZEvoOn2efO47OQt6vGZVkBu9HcE6', 'Nhân viên kho Demo', 'demo_warehouse@example.com', '0901000003', '3 Đường Demo, Hà Nội', '001099000003', 3, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10004, 'demo_sales', '$2a$10$YRo82Im4S3hwKyzeEGsf4OIcrDiEzXkugRq515iICdiPf3wF4kVKK', 'Nhân viên bán hàng Demo', 'demo_sales@example.com', '0901000004', '4 Đường Demo, Hà Nội', '001099000004', 4, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10005, 'demo_tech', '$2a$10$MsnJVE7a.Zn71zYBwkbiXutk9SpIQ19LCJ2cEgm3woIGQrawFSEje', 'Kỹ thuật viên Demo', 'demo_tech@example.com', '0901000005', '5 Đường Demo, Hà Nội', '001099000005', 5, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00'),
    (10006, 'demo_customer', '$2a$10$l3E77NYFC3JvOmLfqdt/H.62bAMG3tgBO2VQvKYdmfzcsHc2SbrrK', 'Nguyễn Minh An', 'demo_customer@example.com', '0901000006', '6 Đường Demo, Hà Nội', '001099000006', 2, 1, 0, 0, 10001, '2026-07-01 08:00:00', 10001, '2026-07-01 08:00:00');

-- refresh_tokens: 10 records
INSERT INTO refresh_tokens (id, user_id, token_hash, expires_at, revoked, created_date) VALUES
    (10001, 10006, '6886636881eac826ef35d443a11e6adeb1e38a44379d29474778cdb4bef3d529', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10002, 10006, '53388a5472558ed4442a9e1903d020c1f58644e165c19e673c812a19d8c4deb7', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10003, 10006, 'fb03e169b0f8b95108906ff66454bf3e9c945856cb1bc26088a74eb67dabc05b', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10004, 10006, 'c3add401ed83bf92fb4935d9992e6eae729f1659b25558f93470aa6a72f9a1ce', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10005, 10006, '3ae47848232e9f380f49931d62a01c65479046c0b751fa644bacd3ab77e88448', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10006, 10006, '5890e086fc212e21112cb15705879d4a14cfc07959b5f05ca20a454ea5ef73ac', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10007, 10006, 'cec21ce379296c96970ec1e8141b519734c6ec36a24f12152b5abb1d2b579373', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10008, 10006, 'f6e5c10d24f29249df89baac7cc8960a4548e5d073259c8fed37c4bb6144afb1', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10009, 10006, '347c002793683658c2018dd37a16c0574797beaa826b78265005ae928bd7807c', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00'),
    (10010, 10006, '8d5d4337af7073137efd934b9f41c17e92111f47901e1ee60eddbd72ac57224b', '2026-09-08 08:00:00', 1, '2026-09-01 08:00:00');

-- ---------------------------------------------------------------------------
-- 02. SUPPLIERS
-- ---------------------------------------------------------------------------

-- suppliers: 10 records
INSERT INTO suppliers (id, code, name, contact_person, email, phone_number, address, tax_code, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-NCC-001', 'Nhà cung cấp máy tính Demo 01', 'Đại diện Demo 01', 'demo.ncc01@example.com', '0912000001', '10 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-001', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'DEMO-NCC-002', 'Nhà cung cấp máy tính Demo 02', 'Đại diện Demo 02', 'demo.ncc02@example.com', '0912000002', '20 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-002', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'DEMO-NCC-003', 'Nhà cung cấp máy tính Demo 03', 'Đại diện Demo 03', 'demo.ncc03@example.com', '0912000003', '30 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-003', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'DEMO-NCC-004', 'Nhà cung cấp máy tính Demo 04', 'Đại diện Demo 04', 'demo.ncc04@example.com', '0912000004', '40 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-004', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'DEMO-NCC-005', 'Nhà cung cấp máy tính Demo 05', 'Đại diện Demo 05', 'demo.ncc05@example.com', '0912000005', '50 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-005', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'DEMO-NCC-006', 'Nhà cung cấp máy tính Demo 06', 'Đại diện Demo 06', 'demo.ncc06@example.com', '0912000006', '60 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-006', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'DEMO-NCC-007', 'Nhà cung cấp máy tính Demo 07', 'Đại diện Demo 07', 'demo.ncc07@example.com', '0912000007', '70 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-007', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'DEMO-NCC-008', 'Nhà cung cấp máy tính Demo 08', 'Đại diện Demo 08', 'demo.ncc08@example.com', '0912000008', '80 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-008', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'DEMO-NCC-009', 'Nhà cung cấp máy tính Demo 09', 'Đại diện Demo 09', 'demo.ncc09@example.com', '0912000009', '90 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-009', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'DEMO-NCC-010', 'Nhà cung cấp máy tính Demo 10', 'Đại diện Demo 10', 'demo.ncc10@example.com', '0912000010', '100 Đường Kho Vận Demo, Hà Nội', 'DEMO-MST-010', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- ---------------------------------------------------------------------------
-- 03. PRODUCT CATALOG
-- ---------------------------------------------------------------------------

-- categories: 27 records
INSERT INTO categories (id, name, slug, description, status, parent_id, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'Laptop', 'laptop', 'Các dòng máy tính xách tay gaming, văn phòng, đồ họa chính hãng', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'Laptop Gaming', 'laptop-gaming', 'Laptop cấu hình cao chuyên dụng cho chơi game và tác vụ nặng', 1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'Laptop Văn phòng', 'laptop-van-phong', 'Laptop mỏng nhẹ, pin lâu phục vụ công việc văn phòng và học tập', 1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'Laptop Đồ họa', 'laptop-do-hoa', 'Laptop màn hình chuẩn màu, card đồ họa rời cho thiết kế và dựng phim', 1, 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'PC - Máy tính để bàn', 'pc', 'Máy tính để bàn lắp sẵn, PC Gaming, PC Đồ họa và PC Văn phòng', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'PC Gaming', 'pc-gaming', 'Bộ PC tối ưu hiệu năng chơi game cấu hình cao', 1, 10005, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'PC Đồ họa - Workstation', 'pc-do-hoa', 'Máy trạm chuyên dụng cho thiết kế 3D, render và dựng phim', 1, 10005, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'PC Văn phòng - Mini PC', 'pc-van-phong', 'Máy tính đồng bộ, Mini PC gọn nhẹ cho doanh nghiệp và văn phòng', 1, 10005, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'CPU - Bộ vi xử lý', 'cpu', 'Bộ vi xử lý Intel Core và AMD Ryzen cho máy tính để bàn', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'Mainboard - Bo mạch chủ', 'mainboard', 'Bo mạch chủ hỗ trợ các nền tảng socket Intel và AMD', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10011, 'RAM - Bộ nhớ trong', 'ram', 'Bộ nhớ trong DDR4, DDR5 cho PC và Laptop', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10012, 'VGA - Card màn hình', 'vga', 'Card đồ họa NVIDIA GeForce và AMD Radeon', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10013, 'Ổ cứng SSD', 'ssd', 'Ổ cứng thể rắn NVMe M.2 và SATA tốc độ cao', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10014, 'Ổ cứng HDD', 'hdd', 'Ổ cứng cơ dung lượng lớn lưu trữ dữ liệu cho PC', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10015, 'PSU - Nguồn máy tính', 'psu', 'Bộ nguồn máy tính chuẩn công suất thực 80 Plus', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10016, 'Case - Vỏ máy tính', 'case', 'Thùng máy, vỏ case PC hỗ trợ chuẩn ATX, mATX, ITX', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10017, 'Tản nhiệt PC', 'tan-nhiet', 'Giải pháp làm mát khí, tản nhiệt nước AIO và quạt tản nhiệt PC', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10018, 'Tản nhiệt khí', 'tan-nhiet-khi', 'Tản nhiệt khí tháp đơn, tháp đôi cho CPU', 1, 10017, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10019, 'Tản nhiệt nước AIO', 'tan-nhiet-nuoc-aio', 'Tản nhiệt nước All-in-One radiator 240mm, 360mm', 1, 10017, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10020, 'Quạt tản nhiệt', 'quat-tan-nhiet', 'Quạt làm mát thùng máy tính và radiator', 1, 10017, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10021, 'Màn hình máy tính', 'man-hinh', 'Màn hình gaming tần số quét cao, màn hình đồ họa và văn phòng', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10022, 'Gaming Gear', 'gaming-gear', 'Thiết bị ngoại vi gaming và văn phòng: bàn phím, chuột, tai nghe', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10023, 'Bàn phím', 'ban-phim', 'Bàn phím cơ và bàn phím văn phòng có dây, không dây', 1, 10022, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10024, 'Chuột máy tính', 'chuot', 'Chuột gaming và chuột văn phòng', 1, 10022, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10025, 'Tai nghe & Loa', 'tai-nghe', 'Tai nghe gaming, tai nghe chụp tai và loa máy tính', 1, 10022, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10026, 'Bàn & Ghế Gaming', 'ghe-ban-gaming', 'Ghế công thái học, ghế gaming và bàn chữ Z/chữ K', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10027, 'Phụ kiện PC', 'phu-kien-pc', 'Dây cáp kết nối, keo tản nhiệt, card mạng và phụ kiện mở rộng', 1, NULL, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- brands: 176 records
INSERT INTO brands (id, name, slug, description, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'Intel', 'demo-intel', 'Thương hiệu Intel trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'MSI', 'demo-msi', 'Thương hiệu MSI trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'Kingston', 'demo-kingston', 'Thương hiệu Kingston trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'Samsung', 'demo-samsung', 'Thương hiệu Samsung trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'ASUS', 'demo-asus', 'Thương hiệu ASUS trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'Corsair', 'demo-corsair', 'Thương hiệu Corsair trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'Logitech', 'demo-logitech', 'Thương hiệu Logitech trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'Lenovo', 'demo-lenovo', 'Thương hiệu Lenovo trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'Dell', 'demo-dell', 'Thương hiệu Dell trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'HP', 'demo-hp', 'Thương hiệu HP trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10011, 'Acer', 'demo-acer', 'Thương hiệu Acer trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10012, 'ADATA', 'demo-adata', 'Thương hiệu ADATA trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10013, 'Aerocool', 'demo-aerocool', 'Thương hiệu Aerocool trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10014, 'Akasa', 'demo-akasa', 'Thương hiệu Akasa trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10015, 'Akko', 'demo-akko', 'Thương hiệu Akko trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10016, 'Alpenföhn', 'demo-alpenfohn', 'Thương hiệu Alpenföhn trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10017, 'Alphacool', 'demo-alphacool', 'Thương hiệu Alphacool trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10018, 'AMD', 'demo-amd', 'Thương hiệu AMD trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10019, 'anidees', 'demo-anidees', 'Thương hiệu anidees trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10020, 'Antec', 'demo-antec', 'Thương hiệu Antec trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10021, 'AOC', 'demo-aoc', 'Thương hiệu AOC trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10022, 'Apple', 'demo-apple', 'Thương hiệu Apple trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10023, 'Arctic', 'demo-arctic', 'Thương hiệu Arctic trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10024, 'Artisan', 'demo-artisan', 'Thương hiệu Artisan trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10025, 'Arzopa', 'demo-arzopa', 'Thương hiệu Arzopa trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10026, 'ASRock', 'demo-asrock', 'Thương hiệu ASRock trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10027, 'Aula', 'demo-aula', 'Thương hiệu Aula trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10028, 'AUO', 'demo-auo', 'Thương hiệu AUO trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10029, 'Avexir', 'demo-avexir', 'Thương hiệu Avexir trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10030, 'Avita', 'demo-avita', 'Thương hiệu Avita trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10031, 'AXL', 'demo-axl', 'Thương hiệu AXL trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10032, 'Ballistix', 'demo-ballistix', 'Thương hiệu Ballistix trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10033, 'be quiet!', 'demo-be-quiet', 'Thương hiệu be quiet! trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10034, 'BenQ', 'demo-benq', 'Thương hiệu BenQ trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10035, 'Biostar', 'demo-biostar', 'Thương hiệu Biostar trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10036, 'BitFenix', 'demo-bitfenix', 'Thương hiệu BitFenix trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10037, 'BitsPower', 'demo-bitspower', 'Thương hiệu BitsPower trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10038, 'BOE', 'demo-boe', 'Thương hiệu BOE trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10039, 'Chieftec', 'demo-chieftec', 'Thương hiệu Chieftec trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10040, 'Chuwi', 'demo-chuwi', 'Thương hiệu Chuwi trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10041, 'Club 3D', 'demo-club-3d', 'Thương hiệu Club 3D trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10042, 'Cooler Master', 'demo-cooler-master', 'Thương hiệu Cooler Master trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10043, 'Cougar', 'demo-cougar', 'Thương hiệu Cougar trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10044, 'Crucial', 'demo-crucial', 'Thương hiệu Crucial trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10045, 'Cryorig', 'demo-cryorig', 'Thương hiệu Cryorig trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10046, 'Dahua', 'demo-dahua', 'Thương hiệu Dahua trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10047, 'DAN Cases', 'demo-dan-cases', 'Thương hiệu DAN Cases trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10048, 'DareU', 'demo-dareu', 'Thương hiệu DareU trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10049, 'DeepCool', 'demo-deepcool', 'Thương hiệu DeepCool trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10050, 'Ducky', 'demo-ducky', 'Thương hiệu Ducky trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10051, 'Dynatron', 'demo-dynatron', 'Thương hiệu Dynatron trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10052, 'E-Dra', 'demo-e-dra', 'Thương hiệu E-Dra trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10053, 'EIZO', 'demo-eizo', 'Thương hiệu EIZO trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10054, 'EK Water Blocks', 'demo-ek-water-blocks', 'Thương hiệu EK Water Blocks trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10055, 'Endgame Gear', 'demo-endgame-gear', 'Thương hiệu Endgame Gear trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10056, 'Enermax', 'demo-enermax', 'Thương hiệu Enermax trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10057, 'EVERCOOL THERMAL CORP. LTD', 'demo-evercool-thermal-corp-ltd', 'Thương hiệu EVERCOOL THERMAL CORP. LTD trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10058, 'EVGA', 'demo-evga', 'Thương hiệu EVGA trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10059, 'Filco', 'demo-filco', 'Thương hiệu Filco trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10060, 'Finalmouse', 'demo-finalmouse', 'Thương hiệu Finalmouse trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10061, 'Fractal Design', 'demo-fractal-design', 'Thương hiệu Fractal Design trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10062, 'Fuhlen', 'demo-fuhlen', 'Thương hiệu Fuhlen trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10063, 'Fujitsu', 'demo-fujitsu', 'Thương hiệu Fujitsu trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10064, 'G.Skill', 'demo-g-skill', 'Thương hiệu G.Skill trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10065, 'Gainward', 'demo-gainward', 'Thương hiệu Gainward trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10066, 'Galax', 'demo-galax', 'Thương hiệu Galax trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10067, 'Gigabyte', 'demo-gigabyte', 'Thương hiệu Gigabyte trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10068, 'HGC', 'demo-hgc', 'Thương hiệu HGC trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10069, 'HGST', 'demo-hgst', 'Thương hiệu HGST trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10070, 'Hikvision', 'demo-hikvision', 'Thương hiệu Hikvision trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10071, 'HIS', 'demo-his', 'Thương hiệu HIS trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10072, 'HKC', 'demo-hkc', 'Thương hiệu HKC trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10073, 'Honor', 'demo-honor', 'Thương hiệu Honor trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10074, 'Huntkey', 'demo-huntkey', 'Thương hiệu Huntkey trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10075, 'Hynix', 'demo-hynix', 'Thương hiệu Hynix trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10076, 'HyperX', 'demo-hyperx', 'Thương hiệu HyperX trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10077, 'HYTE', 'demo-hyte', 'Thương hiệu HYTE trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10078, 'iBall', 'demo-iball', 'Thương hiệu iBall trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10079, 'IceGiant', 'demo-icegiant', 'Thương hiệu IceGiant trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10080, 'iiyama', 'demo-iiyama', 'Thương hiệu iiyama trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10081, 'Impactics', 'demo-impactics', 'Thương hiệu Impactics trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10082, 'Infinix', 'demo-infinix', 'Thương hiệu Infinix trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10083, 'INNO3D', 'demo-inno3d', 'Thương hiệu INNO3D trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10084, 'Innolux', 'demo-innolux', 'Thương hiệu Innolux trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10085, 'Intenso', 'demo-intenso', 'Thương hiệu Intenso trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10086, 'InWin', 'demo-inwin', 'Thương hiệu InWin trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10087, 'JDI', 'demo-jdi', 'Thương hiệu JDI trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10088, 'Jio', 'demo-jio', 'Thương hiệu Jio trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10089, 'Jonsbo', 'demo-jonsbo', 'Thương hiệu Jonsbo trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10090, 'Jonsplus', 'demo-jonsplus', 'Thương hiệu Jonsplus trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10091, 'Keychron', 'demo-keychron', 'Thương hiệu Keychron trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10092, 'KFA2', 'demo-kfa2', 'Thương hiệu KFA2 trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10093, 'King Kits', 'demo-king-kits', 'Thương hiệu King Kits trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10094, 'Kioxia', 'demo-kioxia', 'Thương hiệu Kioxia trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10095, 'Kolink', 'demo-kolink', 'Thương hiệu Kolink trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10096, 'Koorui', 'demo-koorui', 'Thương hiệu Koorui trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10097, 'Lamptron', 'demo-lamptron', 'Thương hiệu Lamptron trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10098, 'Lamzu', 'demo-lamzu', 'Thương hiệu Lamzu trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10099, 'Leopold', 'demo-leopold', 'Thương hiệu Leopold trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10100, 'Lepow', 'demo-lepow', 'Thương hiệu Lepow trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10101, 'Lethal Gaming Gear', 'demo-lethal-gaming-gear', 'Thương hiệu Lethal Gaming Gear trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10102, 'LG', 'demo-lg', 'Thương hiệu LG trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10103, 'LG Display', 'demo-lg-display', 'Thương hiệu LG Display trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10104, 'Lian Li', 'demo-lian-li', 'Thương hiệu Lian Li trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10105, 'Mach Xtreme Technology', 'demo-mach-xtreme-technology', 'Thương hiệu Mach Xtreme Technology trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10106, 'MASSCOOL', 'demo-masscool', 'Thương hiệu MASSCOOL trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10107, 'Micron', 'demo-micron', 'Thương hiệu Micron trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10108, 'Microsoft', 'demo-microsoft', 'Thương hiệu Microsoft trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10109, 'Monoprice', 'demo-monoprice', 'Thương hiệu Monoprice trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10110, 'Montech', 'demo-montech', 'Thương hiệu Montech trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10111, 'Mushkin', 'demo-mushkin', 'Thương hiệu Mushkin trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10112, 'NEC', 'demo-nec', 'Thương hiệu NEC trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10113, 'Noctua', 'demo-noctua', 'Thương hiệu Noctua trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10114, 'NZXT', 'demo-nzxt', 'Thương hiệu NZXT trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10115, 'OCZ', 'demo-ocz', 'Thương hiệu OCZ trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10116, 'OWC', 'demo-owc', 'Thương hiệu OWC trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10117, 'Palit', 'demo-palit', 'Thương hiệu Palit trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10118, 'Patriot', 'demo-patriot', 'Thương hiệu Patriot trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10119, 'Phanteks', 'demo-phanteks', 'Thương hiệu Phanteks trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10120, 'Philips', 'demo-philips', 'Thương hiệu Philips trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10121, 'Phononic', 'demo-phononic', 'Thương hiệu Phononic trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10122, 'PNY', 'demo-pny', 'Thương hiệu PNY trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10123, 'PowerColor', 'demo-powercolor', 'Thương hiệu PowerColor trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10124, 'Primebook', 'demo-primebook', 'Thương hiệu Primebook trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10125, 'Prolimatech', 'demo-prolimatech', 'Thương hiệu Prolimatech trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10126, 'Pulsar', 'demo-pulsar', 'Thương hiệu Pulsar trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10127, 'Raijintek', 'demo-raijintek', 'Thương hiệu Raijintek trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10128, 'Rapoo', 'demo-rapoo', 'Thương hiệu Rapoo trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10129, 'Razer', 'demo-razer', 'Thương hiệu Razer trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10130, 'Realme', 'demo-realme', 'Thương hiệu Realme trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10131, 'Rexus', 'demo-rexus', 'Thương hiệu Rexus trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10132, 'Sabrent', 'demo-sabrent', 'Thương hiệu Sabrent trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10133, 'Samsung Display', 'demo-samsung-display', 'Thương hiệu Samsung Display trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10134, 'SanDisk', 'demo-sandisk', 'Thương hiệu SanDisk trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10135, 'Sapphire', 'demo-sapphire', 'Thương hiệu Sapphire trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10136, 'Scythe', 'demo-scythe', 'Thương hiệu Scythe trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10137, 'Seagate', 'demo-seagate', 'Thương hiệu Seagate trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10138, 'Seasonic', 'demo-seasonic', 'Thương hiệu Seasonic trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10139, 'Sharp', 'demo-sharp', 'Thương hiệu Sharp trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10140, 'Silentmaxx', 'demo-silentmaxx', 'Thương hiệu Silentmaxx trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10141, 'SilverStone', 'demo-silverstone', 'Thương hiệu SilverStone trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10142, 'Singularity Computers', 'demo-singularity-computers', 'Thương hiệu Singularity Computers trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10143, 'Solidigm', 'demo-solidigm', 'Thương hiệu Solidigm trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10144, 'Sony', 'demo-sony', 'Thương hiệu Sony trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10145, 'Sparkle', 'demo-sparkle', 'Thương hiệu Sparkle trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10146, 'Starview', 'demo-starview', 'Thương hiệu Starview trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10147, 'SteelSeries', 'demo-steelseries', 'Thương hiệu SteelSeries trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10148, 'Streacom', 'demo-streacom', 'Thương hiệu Streacom trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10149, 'Super Flower', 'demo-super-flower', 'Thương hiệu Super Flower trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10150, 'Supermicro', 'demo-supermicro', 'Thương hiệu Supermicro trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10151, 'TCL CSOT', 'demo-tcl-csot', 'Thương hiệu TCL CSOT trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10152, 'Team Group', 'demo-team-group', 'Thương hiệu Team Group trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10153, 'Tecno', 'demo-tecno', 'Thương hiệu Tecno trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10154, 'Thermalright', 'demo-thermalright', 'Thương hiệu Thermalright trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10155, 'Thermaltake', 'demo-thermaltake', 'Thương hiệu Thermaltake trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10156, 'Titan Army', 'demo-titan-army', 'Thương hiệu Titan Army trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10157, 'TITAN Technology Limited', 'demo-titan-technology-limited', 'Thương hiệu TITAN Technology Limited trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10158, 'Toshiba', 'demo-toshiba', 'Thương hiệu Toshiba trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10159, 'Transcend', 'demo-transcend', 'Thương hiệu Transcend trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10160, 'Ultimus', 'demo-ultimus', 'Thương hiệu Ultimus trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10161, 'Uperfect', 'demo-uperfect', 'Thương hiệu Uperfect trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10162, 'VGN', 'demo-vgn', 'Thương hiệu VGN trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10163, 'ViewSonic', 'demo-viewsonic', 'Thương hiệu ViewSonic trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10164, 'VSP', 'demo-vsp', 'Thương hiệu VSP trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10165, 'VXE', 'demo-vxe', 'Thương hiệu VXE trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10166, 'Walker', 'demo-walker', 'Thương hiệu Walker trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10167, 'Western Digital', 'demo-western-digital', 'Thương hiệu Western Digital trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10168, 'Wings', 'demo-wings', 'Thương hiệu Wings trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10169, 'Wooting', 'demo-wooting', 'Thương hiệu Wooting trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10170, 'XFX', 'demo-xfx', 'Thương hiệu XFX trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10171, 'Xigmatek', 'demo-xigmatek', 'Thương hiệu Xigmatek trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10172, 'Xilence', 'demo-xilence', 'Thương hiệu Xilence trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10173, 'Zalman', 'demo-zalman', 'Thương hiệu Zalman trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10174, 'Zebronics', 'demo-zebronics', 'Thương hiệu Zebronics trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10175, 'ZOTAC', 'demo-zotac', 'Thương hiệu ZOTAC trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10176, 'ZOWIE', 'demo-zowie', 'Thương hiệu ZOWIE trong dữ liệu demo', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- products: 20 records
INSERT INTO products (id, name, code, description, specification, product_type, status, slug, image_url, brand_id, is_deleted, created_by, created_date, last_modified_by, last_modified_date, price) VALUES
    (10001, 'CPU Intel Core i5 Demo', 'DEMO-SP-001', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'CPU; socket LGA1700', 0, 2, 'demo-cpu-intel-i5', 'https://example.com/demo/products/cpu-intel-i5.jpg', 10001, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 4800000),
    (10002, 'Mainboard MSI B760 Demo', 'DEMO-SP-002', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Mainboard; socket LGA1700; DDR4', 0, 2, 'demo-mainboard-msi-b760', 'https://example.com/demo/products/mainboard-msi-b760.jpg', 10002, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 3000000),
    (10003, 'RAM Kingston 16GB DDR4 Demo', 'DEMO-SP-003', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'RAM 16GB; DDR4; 3200MHz', 0, 2, 'demo-ram-kingston-16gb', 'https://example.com/demo/products/ram-kingston-16gb.jpg', 10003, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 720000),
    (10004, 'SSD Samsung 1TB Demo', 'DEMO-SP-004', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'SSD NVMe; dung lượng 1TB', 0, 2, 'demo-ssd-samsung-1tb', 'https://example.com/demo/products/ssd-samsung-1tb.jpg', 10004, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 1680000),
    (10005, 'GPU ASUS RTX 4060 Demo', 'DEMO-SP-005', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'GPU; bộ nhớ 8GB', 0, 2, 'demo-gpu-asus-rtx4060', 'https://example.com/demo/products/gpu-asus-rtx4060.jpg', 10005, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 9600000),
    (10006, 'Nguồn Corsair 650W Demo', 'DEMO-SP-006', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Nguồn 650W; chuẩn ATX', 0, 2, 'demo-psu-corsair-650w', 'https://example.com/demo/products/psu-corsair-650w.jpg', 10006, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 1440000),
    (10007, 'Case Corsair ATX Demo', 'DEMO-SP-007', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Vỏ case ATX', 0, 2, 'demo-case-corsair-atx', 'https://example.com/demo/products/case-corsair-atx.jpg', 10006, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 1200000),
    (10008, 'Tản nhiệt Corsair Demo', 'DEMO-SP-008', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Tản nhiệt tương thích LGA1700', 0, 2, 'demo-cooler-corsair', 'https://example.com/demo/products/cooler-corsair.jpg', 10006, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 840000),
    (10009, 'Màn hình Dell 24 inch Demo', 'DEMO-SP-009', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Màn hình IPS; 24 inch', 0, 2, 'demo-monitor-dell-24', 'https://example.com/demo/products/monitor-dell-24.jpg', 10009, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 3000000),
    (10010, 'Bàn phím Logitech Demo', 'DEMO-SP-010', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Bàn phím USB', 0, 2, 'demo-keyboard-logitech', 'https://example.com/demo/products/keyboard-logitech.jpg', 10007, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 480000),
    (10011, 'Laptop ASUS Demo 01', 'DEMO-SP-011', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Laptop; RAM 16GB; SSD 512GB', 0, 2, 'demo-laptop-01', 'https://example.com/demo/products/laptop-01.jpg', 10005, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 15600000),
    (10012, 'Laptop MSI Demo 02', 'DEMO-SP-012', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Laptop; RAM 16GB; SSD 512GB', 0, 2, 'demo-laptop-02', 'https://example.com/demo/products/laptop-02.jpg', 10002, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 16800000),
    (10013, 'Laptop Lenovo Demo 03', 'DEMO-SP-013', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Laptop; RAM 16GB; SSD 512GB', 0, 2, 'demo-laptop-03', 'https://example.com/demo/products/laptop-03.jpg', 10008, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 18000000),
    (10014, 'Laptop Dell Demo 04', 'DEMO-SP-014', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Laptop; RAM 16GB; SSD 512GB', 0, 2, 'demo-laptop-04', 'https://example.com/demo/products/laptop-04.jpg', 10009, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 19200000),
    (10015, 'Laptop HP Demo 05', 'DEMO-SP-015', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Laptop; RAM 16GB; SSD 512GB', 0, 2, 'demo-laptop-05', 'https://example.com/demo/products/laptop-05.jpg', 10010, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 20400000),
    (10016, 'Bộ nâng cấp PC CPU và Main Demo 01', 'DEMO-SP-016', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Bộ nâng cấp gồm CPU và mainboard; không phải máy hoàn chỉnh', 1, 2, 'demo-pc-upgrade-01', 'https://example.com/demo/products/pc-upgrade-01.jpg', 10002, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 7800000),
    (10017, 'Bộ nâng cấp PC CPU và Main Demo 02', 'DEMO-SP-017', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Bộ nâng cấp gồm CPU và mainboard; không phải máy hoàn chỉnh', 1, 2, 'demo-pc-upgrade-02', 'https://example.com/demo/products/pc-upgrade-02.jpg', 10002, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 7800000),
    (10018, 'Bộ nâng cấp PC CPU và Main Demo 03', 'DEMO-SP-018', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Bộ nâng cấp gồm CPU và mainboard; không phải máy hoàn chỉnh', 1, 2, 'demo-pc-upgrade-03', 'https://example.com/demo/products/pc-upgrade-03.jpg', 10002, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 7800000),
    (10019, 'Bộ nâng cấp PC CPU và Main Demo 04', 'DEMO-SP-019', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Bộ nâng cấp gồm CPU và mainboard; không phải máy hoàn chỉnh', 1, 2, 'demo-pc-upgrade-04', 'https://example.com/demo/products/pc-upgrade-04.jpg', 10002, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 7800000),
    (10020, 'Bộ nâng cấp PC CPU và Main Demo 05', 'DEMO-SP-020', 'Sản phẩm minh họa, giá và cấu hình dùng để kiểm thử.', 'Bộ nâng cấp gồm CPU và mainboard; không phải máy hoàn chỉnh', 1, 2, 'demo-pc-upgrade-05', 'https://example.com/demo/products/pc-upgrade-05.jpg', 10002, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00', 7800000);

-- category_products: 20 records
INSERT INTO category_products (id, product_id, category_id, is_primary) VALUES
    (10001, 10001, 10009, 1),
    (10002, 10002, 10010, 1),
    (10003, 10003, 10011, 1),
    (10004, 10004, 10013, 1),
    (10005, 10005, 10012, 1),
    (10006, 10006, 10015, 1),
    (10007, 10007, 10016, 1),
    (10008, 10008, 10017, 1),
    (10009, 10009, 10021, 1),
    (10010, 10010, 10023, 1),
    (10011, 10011, 10001, 1),
    (10012, 10012, 10001, 1),
    (10013, 10013, 10001, 1),
    (10014, 10014, 10001, 1),
    (10015, 10015, 10001, 1),
    (10016, 10016, 10005, 1),
    (10017, 10017, 10005, 1),
    (10018, 10018, 10005, 1),
    (10019, 10019, 10005, 1),
    (10020, 10020, 10005, 1);

-- building_pc: 10 records
INSERT INTO building_pc (id, pc_id, product_id, quantity) VALUES
    (10001, 10016, 10001, 1),
    (10002, 10016, 10002, 1),
    (10003, 10017, 10001, 1),
    (10004, 10017, 10002, 1),
    (10005, 10018, 10001, 1),
    (10006, 10018, 10002, 1),
    (10007, 10019, 10001, 1),
    (10008, 10019, 10002, 1),
    (10009, 10020, 10001, 1),
    (10010, 10020, 10002, 1);


-- ---------------------------------------------------------------------------
-- 04. PURCHASING & INVENTORY
-- ---------------------------------------------------------------------------

-- purchase_orders: 10 records
INSERT INTO purchase_orders (id, code, name, supplier_id, order_date, expected_date, status, description, total_amount, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-PO-001', 'Đơn nhập linh kiện Demo 01', 10001, '2026-08-01 08:00:00', '2026-08-05 08:00:00', 3, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 6500000, 0, 10002, '2026-08-01 08:00:00', 10002, '2026-08-01 08:00:00'),
    (10002, 'DEMO-PO-002', 'Đơn nhập linh kiện Demo 02', 10002, '2026-08-02 08:00:00', '2026-08-06 08:00:00', 3, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 2000000, 0, 10002, '2026-08-02 08:00:00', 10002, '2026-08-02 08:00:00'),
    (10003, 'DEMO-PO-003', 'Đơn nhập linh kiện Demo 03', 10003, '2026-08-03 08:00:00', '2026-08-07 08:00:00', 3, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 2000000, 0, 10002, '2026-08-03 08:00:00', 10002, '2026-08-03 08:00:00'),
    (10004, 'DEMO-PO-004', 'Đơn nhập linh kiện Demo 04', 10004, '2026-08-04 08:00:00', '2026-08-08 08:00:00', 3, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 9200000, 0, 10002, '2026-08-04 08:00:00', 10002, '2026-08-04 08:00:00'),
    (10005, 'DEMO-PO-005', 'Đơn nhập linh kiện Demo 05', 10005, '2026-08-05 08:00:00', '2026-08-09 08:00:00', 3, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 9200000, 0, 10002, '2026-08-05 08:00:00', 10002, '2026-08-05 08:00:00'),
    (10006, 'DEMO-PO-006', 'Đơn nhập linh kiện Demo 06', 10006, '2026-08-06 08:00:00', '2026-08-10 08:00:00', 3, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 6500000, 0, 10002, '2026-08-06 08:00:00', 10002, '2026-08-06 08:00:00'),
    (10007, 'DEMO-PO-007', 'Đơn nhập linh kiện Demo 07', 10007, '2026-09-01 08:00:00', '2026-09-05 08:00:00', 2, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 6000000, 0, 10002, '2026-09-01 08:00:00', 10002, '2026-09-01 08:00:00'),
    (10008, 'DEMO-PO-008', 'Đơn nhập linh kiện Demo 08', 10008, '2026-09-02 08:00:00', '2026-09-06 08:00:00', 2, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 27600000, 0, 10002, '2026-09-02 08:00:00', 10002, '2026-09-02 08:00:00'),
    (10009, 'DEMO-PO-009', 'Đơn nhập linh kiện Demo 09', 10009, '2026-10-19 08:00:00', '2026-10-23 08:00:00', 0, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 3400000, 0, 10002, '2026-10-19 08:00:00', 10002, '2026-10-19 08:00:00'),
    (10010, 'DEMO-PO-010', 'Đơn nhập linh kiện Demo 10', 10010, '2026-10-20 08:00:00', '2026-10-24 08:00:00', 1, 'Đơn mẫu: đã nhận / nhận một phần / nháp / chờ duyệt theo trạng thái.', 5800000, 0, 10002, '2026-10-20 08:00:00', 10002, '2026-10-20 08:00:00');

-- purchase_order_items: 20 records
INSERT INTO purchase_order_items (id, purchase_order_id, product_id, quantity_order, unit_cost, quantity_received, subtotal, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10001, 1, 4000000, 1, 4000000, 10002, '2026-08-01 08:00:00', 10002, '2026-08-01 08:00:00'),
    (10002, 10001, 10002, 1, 2500000, 1, 2500000, 10002, '2026-08-01 08:00:00', 10002, '2026-08-01 08:00:00'),
    (10003, 10002, 10003, 1, 600000, 1, 600000, 10002, '2026-08-02 08:00:00', 10002, '2026-08-02 08:00:00'),
    (10004, 10002, 10004, 1, 1400000, 1, 1400000, 10002, '2026-08-02 08:00:00', 10002, '2026-08-02 08:00:00'),
    (10005, 10003, 10003, 1, 600000, 1, 600000, 10002, '2026-08-03 08:00:00', 10002, '2026-08-03 08:00:00'),
    (10006, 10003, 10004, 1, 1400000, 1, 1400000, 10002, '2026-08-03 08:00:00', 10002, '2026-08-03 08:00:00'),
    (10007, 10004, 10005, 1, 8000000, 1, 8000000, 10002, '2026-08-04 08:00:00', 10002, '2026-08-04 08:00:00'),
    (10008, 10004, 10006, 1, 1200000, 1, 1200000, 10002, '2026-08-04 08:00:00', 10002, '2026-08-04 08:00:00'),
    (10009, 10005, 10005, 1, 8000000, 1, 8000000, 10002, '2026-08-05 08:00:00', 10002, '2026-08-05 08:00:00'),
    (10010, 10005, 10006, 1, 1200000, 1, 1200000, 10002, '2026-08-05 08:00:00', 10002, '2026-08-05 08:00:00'),
    (10011, 10006, 10001, 1, 4000000, 1, 4000000, 10002, '2026-08-06 08:00:00', 10002, '2026-08-06 08:00:00'),
    (10012, 10006, 10002, 1, 2500000, 1, 2500000, 10002, '2026-08-06 08:00:00', 10002, '2026-08-06 08:00:00'),
    (10013, 10007, 10003, 3, 600000, 2, 1800000, 10002, '2026-09-01 08:00:00', 10002, '2026-09-01 08:00:00'),
    (10014, 10007, 10004, 3, 1400000, 2, 4200000, 10002, '2026-09-01 08:00:00', 10002, '2026-09-01 08:00:00'),
    (10015, 10008, 10005, 3, 8000000, 2, 24000000, 10002, '2026-09-02 08:00:00', 10002, '2026-09-02 08:00:00'),
    (10016, 10008, 10006, 3, 1200000, 2, 3600000, 10002, '2026-09-02 08:00:00', 10002, '2026-09-02 08:00:00'),
    (10017, 10009, 10007, 2, 1000000, 0, 2000000, 10002, '2026-10-19 08:00:00', 10002, '2026-10-19 08:00:00'),
    (10018, 10009, 10008, 2, 700000, 0, 1400000, 10002, '2026-10-19 08:00:00', 10002, '2026-10-19 08:00:00'),
    (10019, 10010, 10009, 2, 2500000, 0, 5000000, 10002, '2026-10-20 08:00:00', 10002, '2026-10-20 08:00:00'),
    (10020, 10010, 10010, 2, 400000, 0, 800000, 10002, '2026-10-20 08:00:00', 10002, '2026-10-20 08:00:00');

-- goods_receipts: 10 records
INSERT INTO goods_receipts (id, code, name, purchase_order_id, received_at, received_by, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-GR-001', 'Phiếu nhận hàng Demo 01', 10001, '2026-08-05 08:00:00', 10003, 1, 10003, '2026-08-05 08:00:00', 10003, '2026-08-05 08:00:00'),
    (10002, 'DEMO-GR-002', 'Phiếu nhận hàng Demo 02', 10002, '2026-08-06 08:00:00', 10003, 1, 10003, '2026-08-06 08:00:00', 10003, '2026-08-06 08:00:00'),
    (10003, 'DEMO-GR-003', 'Phiếu nhận hàng Demo 03', 10003, '2026-08-07 08:00:00', 10003, 1, 10003, '2026-08-07 08:00:00', 10003, '2026-08-07 08:00:00'),
    (10004, 'DEMO-GR-004', 'Phiếu nhận hàng Demo 04', 10004, '2026-08-08 08:00:00', 10003, 1, 10003, '2026-08-08 08:00:00', 10003, '2026-08-08 08:00:00'),
    (10005, 'DEMO-GR-005', 'Phiếu nhận hàng Demo 05', 10005, '2026-08-09 08:00:00', 10003, 1, 10003, '2026-08-09 08:00:00', 10003, '2026-08-09 08:00:00'),
    (10006, 'DEMO-GR-006', 'Phiếu nhận hàng Demo 06', 10006, '2026-08-10 08:00:00', 10003, 1, 10003, '2026-08-10 08:00:00', 10003, '2026-08-10 08:00:00'),
    (10007, 'DEMO-GR-007', 'Phiếu nhận hàng Demo 07', 10007, '2026-09-05 08:00:00', 10003, 1, 10003, '2026-09-05 08:00:00', 10003, '2026-09-05 08:00:00'),
    (10008, 'DEMO-GR-008', 'Phiếu nhận hàng Demo 08', 10007, '2026-09-06 08:00:00', 10003, 1, 10003, '2026-09-06 08:00:00', 10003, '2026-09-06 08:00:00'),
    (10009, 'DEMO-GR-009', 'Phiếu nhận hàng Demo 09', 10008, '2026-09-07 08:00:00', 10003, 1, 10003, '2026-09-07 08:00:00', 10003, '2026-09-07 08:00:00'),
    (10010, 'DEMO-GR-010', 'Phiếu nhận hàng Demo 10', 10008, '2026-09-08 08:00:00', 10003, 1, 10003, '2026-09-08 08:00:00', 10003, '2026-09-08 08:00:00');

-- receipt_items: 20 records
INSERT INTO receipt_items (id, goods_receipt_id, purchase_order_item_id, actual_unit_cost, quantity_received, quantity_accepted, quantity_defective, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10001, 4000000, 1, 1, 0, 10003, '2026-08-05 08:00:00', 10003, '2026-08-05 08:00:00'),
    (10002, 10001, 10002, 2500000, 1, 1, 0, 10003, '2026-08-05 08:00:00', 10003, '2026-08-05 08:00:00'),
    (10003, 10002, 10003, 600000, 1, 1, 0, 10003, '2026-08-06 08:00:00', 10003, '2026-08-06 08:00:00'),
    (10004, 10002, 10004, 1400000, 1, 1, 0, 10003, '2026-08-06 08:00:00', 10003, '2026-08-06 08:00:00'),
    (10005, 10003, 10005, 600000, 1, 1, 0, 10003, '2026-08-07 08:00:00', 10003, '2026-08-07 08:00:00'),
    (10006, 10003, 10006, 1400000, 1, 1, 0, 10003, '2026-08-07 08:00:00', 10003, '2026-08-07 08:00:00'),
    (10007, 10004, 10007, 8000000, 1, 1, 0, 10003, '2026-08-08 08:00:00', 10003, '2026-08-08 08:00:00'),
    (10008, 10004, 10008, 1200000, 1, 1, 0, 10003, '2026-08-08 08:00:00', 10003, '2026-08-08 08:00:00'),
    (10009, 10005, 10009, 8000000, 1, 1, 0, 10003, '2026-08-09 08:00:00', 10003, '2026-08-09 08:00:00'),
    (10010, 10005, 10010, 1200000, 1, 1, 0, 10003, '2026-08-09 08:00:00', 10003, '2026-08-09 08:00:00'),
    (10011, 10006, 10011, 4000000, 1, 1, 0, 10003, '2026-08-10 08:00:00', 10003, '2026-08-10 08:00:00'),
    (10012, 10006, 10012, 2500000, 1, 1, 0, 10003, '2026-08-10 08:00:00', 10003, '2026-08-10 08:00:00'),
    (10013, 10007, 10013, 600000, 1, 1, 0, 10003, '2026-09-05 08:00:00', 10003, '2026-09-05 08:00:00'),
    (10014, 10007, 10014, 1400000, 1, 1, 0, 10003, '2026-09-05 08:00:00', 10003, '2026-09-05 08:00:00'),
    (10015, 10008, 10013, 600000, 1, 1, 0, 10003, '2026-09-06 08:00:00', 10003, '2026-09-06 08:00:00'),
    (10016, 10008, 10014, 1400000, 1, 1, 0, 10003, '2026-09-06 08:00:00', 10003, '2026-09-06 08:00:00'),
    (10017, 10009, 10015, 8000000, 1, 1, 0, 10003, '2026-09-07 08:00:00', 10003, '2026-09-07 08:00:00'),
    (10018, 10009, 10016, 1200000, 1, 1, 0, 10003, '2026-09-07 08:00:00', 10003, '2026-09-07 08:00:00'),
    (10019, 10010, 10015, 8000000, 1, 1, 0, 10003, '2026-09-08 08:00:00', 10003, '2026-09-08 08:00:00'),
    (10020, 10010, 10016, 1200000, 1, 1, 0, 10003, '2026-09-08 08:00:00', 10003, '2026-09-08 08:00:00');

-- product_serials: 20 records
INSERT INTO product_serials (id, product_id, receipt_item_id, serial_number, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10001, 'DEMO-SN-00001', 5, 10003, '2026-08-05 08:00:00', 10003, '2026-08-05 08:00:00'),
    (10002, 10002, 10002, 'DEMO-SN-00002', 5, 10003, '2026-08-05 08:00:00', 10003, '2026-08-05 08:00:00'),
    (10003, 10003, 10003, 'DEMO-SN-00003', 5, 10003, '2026-08-06 08:00:00', 10003, '2026-08-06 08:00:00'),
    (10004, 10004, 10004, 'DEMO-SN-00004', 5, 10003, '2026-08-06 08:00:00', 10003, '2026-08-06 08:00:00'),
    (10005, 10003, 10005, 'DEMO-SN-00005', 5, 10003, '2026-08-07 08:00:00', 10003, '2026-08-07 08:00:00'),
    (10006, 10004, 10006, 'DEMO-SN-00006', 5, 10003, '2026-08-07 08:00:00', 10003, '2026-08-07 08:00:00'),
    (10007, 10005, 10007, 'DEMO-SN-00007', 5, 10003, '2026-08-08 08:00:00', 10003, '2026-08-08 08:00:00'),
    (10008, 10006, 10008, 'DEMO-SN-00008', 5, 10003, '2026-08-08 08:00:00', 10003, '2026-08-08 08:00:00'),
    (10009, 10005, 10009, 'DEMO-SN-00009', 5, 10003, '2026-08-09 08:00:00', 10003, '2026-08-09 08:00:00'),
    (10010, 10006, 10010, 'DEMO-SN-00010', 5, 10003, '2026-08-09 08:00:00', 10003, '2026-08-09 08:00:00'),
    (10011, 10001, 10011, 'DEMO-SN-00011', 8, 10003, '2026-08-10 08:00:00', 10003, '2026-08-10 08:00:00'),
    (10012, 10002, 10012, 'DEMO-SN-00012', 8, 10003, '2026-08-10 08:00:00', 10003, '2026-08-10 08:00:00'),
    (10013, 10003, 10013, 'DEMO-SN-00013', 8, 10003, '2026-09-05 08:00:00', 10003, '2026-09-05 08:00:00'),
    (10014, 10004, 10014, 'DEMO-SN-00014', 8, 10003, '2026-09-05 08:00:00', 10003, '2026-09-05 08:00:00'),
    (10015, 10003, 10015, 'DEMO-SN-00015', 8, 10003, '2026-09-06 08:00:00', 10003, '2026-09-06 08:00:00'),
    (10016, 10004, 10016, 'DEMO-SN-00016', 8, 10003, '2026-09-06 08:00:00', 10003, '2026-09-06 08:00:00'),
    (10017, 10005, 10017, 'DEMO-SN-00017', 8, 10003, '2026-09-07 08:00:00', 10003, '2026-09-07 08:00:00'),
    (10018, 10006, 10018, 'DEMO-SN-00018', 8, 10003, '2026-09-07 08:00:00', 10003, '2026-09-07 08:00:00'),
    (10019, 10005, 10019, 'DEMO-SN-00019', 8, 10003, '2026-09-08 08:00:00', 10003, '2026-09-08 08:00:00'),
    (10020, 10006, 10020, 'DEMO-SN-00020', 8, 10003, '2026-09-08 08:00:00', 10003, '2026-09-08 08:00:00');

-- purchase_returns: 10 records
INSERT INTO purchase_returns (id, code, name, supplier_id, reason, description, return_date, total_amount, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-PR-001', 'Hoàn serial bảo hành Demo 01', 10001, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-04 08:00:00', 4000000, 2, 10002, '2026-10-04 08:00:00', 10002, '2026-10-04 08:00:00'),
    (10002, 'DEMO-PR-002', 'Hoàn serial bảo hành Demo 02', 10001, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-05 08:00:00', 2500000, 2, 10002, '2026-10-05 08:00:00', 10002, '2026-10-05 08:00:00'),
    (10003, 'DEMO-PR-003', 'Hoàn serial bảo hành Demo 03', 10002, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-06 08:00:00', 600000, 2, 10002, '2026-10-06 08:00:00', 10002, '2026-10-06 08:00:00'),
    (10004, 'DEMO-PR-004', 'Hoàn serial bảo hành Demo 04', 10002, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-07 08:00:00', 1400000, 2, 10002, '2026-10-07 08:00:00', 10002, '2026-10-07 08:00:00'),
    (10005, 'DEMO-PR-005', 'Hoàn serial bảo hành Demo 05', 10003, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-08 08:00:00', 600000, 2, 10002, '2026-10-08 08:00:00', 10002, '2026-10-08 08:00:00'),
    (10006, 'DEMO-PR-006', 'Hoàn serial bảo hành Demo 06', 10003, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-09 08:00:00', 1400000, 2, 10002, '2026-10-09 08:00:00', 10002, '2026-10-09 08:00:00'),
    (10007, 'DEMO-PR-007', 'Hoàn serial bảo hành Demo 07', 10004, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-10 08:00:00', 8000000, 2, 10002, '2026-10-10 08:00:00', 10002, '2026-10-10 08:00:00'),
    (10008, 'DEMO-PR-008', 'Hoàn serial bảo hành Demo 08', 10004, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-11 08:00:00', 1200000, 2, 10002, '2026-10-11 08:00:00', 10002, '2026-10-11 08:00:00'),
    (10009, 'DEMO-PR-009', 'Hoàn serial bảo hành Demo 09', 10005, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-12 08:00:00', 8000000, 2, 10002, '2026-10-12 08:00:00', 10002, '2026-10-12 08:00:00'),
    (10010, 'DEMO-PR-010', 'Hoàn serial bảo hành Demo 10', 10005, 'Lỗi phát sinh sau bán, đã thay thế bảo hành cho khách.', 'Serial cũ đã được nhà cung cấp tiếp nhận.', '2026-10-13 08:00:00', 1200000, 2, 10002, '2026-10-13 08:00:00', 10002, '2026-10-13 08:00:00');

-- purchase_return_items: 10 records
INSERT INTO purchase_return_items (id, purchase_return_id, product_serial_id, unit_cost, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10001, 4000000, 10002, '2026-10-04 08:00:00', 10002, '2026-10-04 08:00:00'),
    (10002, 10002, 10002, 2500000, 10002, '2026-10-05 08:00:00', 10002, '2026-10-05 08:00:00'),
    (10003, 10003, 10003, 600000, 10002, '2026-10-06 08:00:00', 10002, '2026-10-06 08:00:00'),
    (10004, 10004, 10004, 1400000, 10002, '2026-10-07 08:00:00', 10002, '2026-10-07 08:00:00'),
    (10005, 10005, 10005, 600000, 10002, '2026-10-08 08:00:00', 10002, '2026-10-08 08:00:00'),
    (10006, 10006, 10006, 1400000, 10002, '2026-10-09 08:00:00', 10002, '2026-10-09 08:00:00'),
    (10007, 10007, 10007, 8000000, 10002, '2026-10-10 08:00:00', 10002, '2026-10-10 08:00:00'),
    (10008, 10008, 10008, 1200000, 10002, '2026-10-11 08:00:00', 10002, '2026-10-11 08:00:00'),
    (10009, 10009, 10009, 8000000, 10002, '2026-10-12 08:00:00', 10002, '2026-10-12 08:00:00'),
    (10010, 10010, 10010, 1200000, 10002, '2026-10-13 08:00:00', 10002, '2026-10-13 08:00:00');

-- ---------------------------------------------------------------------------
-- 05. SALES
-- ---------------------------------------------------------------------------

-- carts: 1 record
INSERT INTO carts (id, customer_id, quantity) VALUES
    (10001, 10006, 10);

-- cart_items: 10 records
INSERT INTO cart_items (id, cart_id, product_id, quantity, unit_price, created_date, last_modified_date) VALUES
    (10001, 10001, 10011, 1, 15600000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10002, 10001, 10012, 1, 16800000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10003, 10001, 10013, 1, 18000000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10004, 10001, 10014, 1, 19200000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10005, 10001, 10015, 1, 20400000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10006, 10001, 10016, 1, 7800000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10007, 10001, 10017, 1, 7800000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10008, 10001, 10018, 1, 7800000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10009, 10001, 10019, 1, 7800000, '2026-10-20 08:00:00', '2026-10-20 08:00:00'),
    (10010, 10001, 10020, 1, 7800000, '2026-10-20 08:00:00', '2026-10-20 08:00:00');

-- orders: 10 records
INSERT INTO orders (id, code, user_id, type, total_amount, discount_amount, final_amount, status, address, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-DH-001', 10006, 1, 4800000, 10000, 4790000, 4, '1 Đường Demo, Hà Nội', 10004, '2026-09-10 08:00:00', 10004, '2026-09-10 08:00:00'),
    (10002, 'DEMO-DH-002', 10006, 1, 3000000, 10000, 2990000, 4, '2 Đường Demo, Hà Nội', 10004, '2026-09-11 08:00:00', 10004, '2026-09-11 08:00:00'),
    (10003, 'DEMO-DH-003', 10006, 1, 720000, 10000, 710000, 4, '3 Đường Demo, Hà Nội', 10004, '2026-09-12 08:00:00', 10004, '2026-09-12 08:00:00'),
    (10004, 'DEMO-DH-004', 10006, 1, 1680000, 10000, 1670000, 4, '4 Đường Demo, Hà Nội', 10004, '2026-09-13 08:00:00', 10004, '2026-09-13 08:00:00'),
    (10005, 'DEMO-DH-005', 10006, 1, 720000, 10000, 710000, 4, '5 Đường Demo, Hà Nội', 10004, '2026-09-14 08:00:00', 10004, '2026-09-14 08:00:00'),
    (10006, 'DEMO-DH-006', 10006, 1, 1680000, 10000, 1670000, 4, '6 Đường Demo, Hà Nội', 10004, '2026-09-15 08:00:00', 10004, '2026-09-15 08:00:00'),
    (10007, 'DEMO-DH-007', 10006, 1, 9600000, 10000, 9590000, 4, '7 Đường Demo, Hà Nội', 10004, '2026-09-16 08:00:00', 10004, '2026-09-16 08:00:00'),
    (10008, 'DEMO-DH-008', 10006, 1, 1440000, 10000, 1430000, 4, '8 Đường Demo, Hà Nội', 10004, '2026-09-17 08:00:00', 10004, '2026-09-17 08:00:00'),
    (10009, 'DEMO-DH-009', 10006, 1, 9600000, 10000, 9590000, 4, '9 Đường Demo, Hà Nội', 10004, '2026-09-18 08:00:00', 10004, '2026-09-18 08:00:00'),
    (10010, 'DEMO-DH-010', 10006, 1, 1440000, 10000, 1430000, 4, '10 Đường Demo, Hà Nội', 10004, '2026-09-19 08:00:00', 10004, '2026-09-19 08:00:00');

-- order_items: 10 records
INSERT INTO order_items (id, order_id, product_id, quantity, unit_price, discount_amount, subtotal, created_date, last_modified_date) VALUES
    (10001, 10001, 10001, 1, 4800000, 10000, 4790000, '2026-09-10 08:00:00', '2026-09-10 08:00:00'),
    (10002, 10002, 10002, 1, 3000000, 10000, 2990000, '2026-09-11 08:00:00', '2026-09-11 08:00:00'),
    (10003, 10003, 10003, 1, 720000, 10000, 710000, '2026-09-12 08:00:00', '2026-09-12 08:00:00'),
    (10004, 10004, 10004, 1, 1680000, 10000, 1670000, '2026-09-13 08:00:00', '2026-09-13 08:00:00'),
    (10005, 10005, 10003, 1, 720000, 10000, 710000, '2026-09-14 08:00:00', '2026-09-14 08:00:00'),
    (10006, 10006, 10004, 1, 1680000, 10000, 1670000, '2026-09-15 08:00:00', '2026-09-15 08:00:00'),
    (10007, 10007, 10005, 1, 9600000, 10000, 9590000, '2026-09-16 08:00:00', '2026-09-16 08:00:00'),
    (10008, 10008, 10006, 1, 1440000, 10000, 1430000, '2026-09-17 08:00:00', '2026-09-17 08:00:00'),
    (10009, 10009, 10005, 1, 9600000, 10000, 9590000, '2026-09-18 08:00:00', '2026-09-18 08:00:00'),
    (10010, 10010, 10006, 1, 1440000, 10000, 1430000, '2026-09-19 08:00:00', '2026-09-19 08:00:00');

-- order_item_serial: 10 records
INSERT INTO order_item_serial (id, order_item_id, product_serial_id, created_date) VALUES
    (10001, 10001, 10001, '2026-09-11 08:00:00'),
    (10002, 10002, 10002, '2026-09-12 08:00:00'),
    (10003, 10003, 10003, '2026-09-13 08:00:00'),
    (10004, 10004, 10004, '2026-09-14 08:00:00'),
    (10005, 10005, 10005, '2026-09-15 08:00:00'),
    (10006, 10006, 10006, '2026-09-16 08:00:00'),
    (10007, 10007, 10007, '2026-09-17 08:00:00'),
    (10008, 10008, 10008, '2026-09-18 08:00:00'),
    (10009, 10009, 10009, '2026-09-19 08:00:00'),
    (10010, 10010, 10010, '2026-09-20 08:00:00');

-- ---------------------------------------------------------------------------
-- 06. BILLING & PAYMENTS
-- ---------------------------------------------------------------------------

-- payment_methods: 10 records
INSERT INTO payment_methods (id, code, name, type, bank_name, account_number, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-CASH', 'Tiền mặt Demo', 0, NULL, NULL, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'DEMO-BANK-02', 'Chuyển khoản Ngân hàng Demo 02', 1, 'Ngân hàng Demo 02', '000000000002', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'DEMO-BANK-03', 'Chuyển khoản Ngân hàng Demo 03', 1, 'Ngân hàng Demo 03', '000000000003', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'DEMO-BANK-04', 'Chuyển khoản Ngân hàng Demo 04', 1, 'Ngân hàng Demo 04', '000000000004', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'DEMO-BANK-05', 'Chuyển khoản Ngân hàng Demo 05', 1, 'Ngân hàng Demo 05', '000000000005', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'DEMO-BANK-06', 'Chuyển khoản Ngân hàng Demo 06', 1, 'Ngân hàng Demo 06', '000000000006', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'DEMO-BANK-07', 'Chuyển khoản Ngân hàng Demo 07', 1, 'Ngân hàng Demo 07', '000000000007', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'DEMO-BANK-08', 'Chuyển khoản Ngân hàng Demo 08', 1, 'Ngân hàng Demo 08', '000000000008', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'DEMO-BANK-09', 'Chuyển khoản Ngân hàng Demo 09', 1, 'Ngân hàng Demo 09', '000000000009', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'DEMO-BANK-10', 'Chuyển khoản Ngân hàng Demo 10', 1, 'Ngân hàng Demo 10', '000000000010', 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- invoices: 10 records
INSERT INTO invoices (id, code, order_id, invoice_date, total_amount, discount_amount, tax_amount, amount, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-HD-001', 10001, '2026-09-10 09:00:00', 4800000, 10000, 0, 4790000, 2, 10004, '2026-09-10 08:00:00', 10004, '2026-09-10 08:00:00'),
    (10002, 'DEMO-HD-002', 10002, '2026-09-11 09:00:00', 3000000, 10000, 0, 2990000, 2, 10004, '2026-09-11 08:00:00', 10004, '2026-09-11 08:00:00'),
    (10003, 'DEMO-HD-003', 10003, '2026-09-12 09:00:00', 720000, 10000, 0, 710000, 2, 10004, '2026-09-12 08:00:00', 10004, '2026-09-12 08:00:00'),
    (10004, 'DEMO-HD-004', 10004, '2026-09-13 09:00:00', 1680000, 10000, 0, 1670000, 2, 10004, '2026-09-13 08:00:00', 10004, '2026-09-13 08:00:00'),
    (10005, 'DEMO-HD-005', 10005, '2026-09-14 09:00:00', 720000, 10000, 0, 710000, 2, 10004, '2026-09-14 08:00:00', 10004, '2026-09-14 08:00:00'),
    (10006, 'DEMO-HD-006', 10006, '2026-09-15 09:00:00', 1680000, 10000, 0, 1670000, 2, 10004, '2026-09-15 08:00:00', 10004, '2026-09-15 08:00:00'),
    (10007, 'DEMO-HD-007', 10007, '2026-09-16 09:00:00', 9600000, 10000, 0, 9590000, 2, 10004, '2026-09-16 08:00:00', 10004, '2026-09-16 08:00:00'),
    (10008, 'DEMO-HD-008', 10008, '2026-09-17 09:00:00', 1440000, 10000, 0, 1430000, 2, 10004, '2026-09-17 08:00:00', 10004, '2026-09-17 08:00:00'),
    (10009, 'DEMO-HD-009', 10009, '2026-09-18 09:00:00', 9600000, 10000, 0, 9590000, 2, 10004, '2026-09-18 08:00:00', 10004, '2026-09-18 08:00:00'),
    (10010, 'DEMO-HD-010', 10010, '2026-09-19 09:00:00', 1440000, 10000, 0, 1430000, 2, 10004, '2026-09-19 08:00:00', 10004, '2026-09-19 08:00:00');

-- payment: 10 records
INSERT INTO payment (id, order_id, payment_method_id, amount, transaction_code, status, paid_at, created_date, last_modified_date) VALUES
    (10001, 10001, 10001, 4790000, 'DEMO-TXN-001', 1, '2026-09-10 09:00:00', '2026-09-10 08:00:00', '2026-09-10 09:00:00'),
    (10002, 10002, 10002, 2990000, 'DEMO-TXN-002', 1, '2026-09-11 09:00:00', '2026-09-11 08:00:00', '2026-09-11 09:00:00'),
    (10003, 10003, 10003, 710000, 'DEMO-TXN-003', 1, '2026-09-12 09:00:00', '2026-09-12 08:00:00', '2026-09-12 09:00:00'),
    (10004, 10004, 10004, 1670000, 'DEMO-TXN-004', 1, '2026-09-13 09:00:00', '2026-09-13 08:00:00', '2026-09-13 09:00:00'),
    (10005, 10005, 10005, 710000, 'DEMO-TXN-005', 1, '2026-09-14 09:00:00', '2026-09-14 08:00:00', '2026-09-14 09:00:00'),
    (10006, 10006, 10006, 1670000, 'DEMO-TXN-006', 1, '2026-09-15 09:00:00', '2026-09-15 08:00:00', '2026-09-15 09:00:00'),
    (10007, 10007, 10007, 9590000, 'DEMO-TXN-007', 1, '2026-09-16 09:00:00', '2026-09-16 08:00:00', '2026-09-16 09:00:00'),
    (10008, 10008, 10008, 1430000, 'DEMO-TXN-008', 1, '2026-09-17 09:00:00', '2026-09-17 08:00:00', '2026-09-17 09:00:00'),
    (10009, 10009, 10009, 9590000, 'DEMO-TXN-009', 1, '2026-09-18 09:00:00', '2026-09-18 08:00:00', '2026-09-18 09:00:00'),
    (10010, 10010, 10010, 1430000, 'DEMO-TXN-010', 1, '2026-09-19 09:00:00', '2026-09-19 08:00:00', '2026-09-19 09:00:00');

-- ---------------------------------------------------------------------------
-- 07. WARRANTY & TECHNICAL SERVICE
-- ---------------------------------------------------------------------------

-- warranty_policy: 11 records
INSERT INTO warranty_policy (id, name, duration_days, description, target_type, target_id, status, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'Bảo hành Demo sản phẩm 01', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10001, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10002, 'Bảo hành Demo sản phẩm 02', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10002, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10003, 'Bảo hành Demo sản phẩm 03', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10003, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10004, 'Bảo hành Demo sản phẩm 04', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10004, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10005, 'Bảo hành Demo sản phẩm 05', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10005, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10006, 'Bảo hành Demo sản phẩm 06', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10006, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10007, 'Bảo hành Demo sản phẩm 07', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10007, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10008, 'Bảo hành Demo sản phẩm 08', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10008, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10009, 'Bảo hành Demo sản phẩm 09', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10009, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10010, 'Bảo hành Demo sản phẩm 10', 365, 'Bảo hành thay thế trong dữ liệu minh họa.', 1, 10010, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00'),
    (10011, 'Bảo hành Demo thương hiệu Intel', 365, 'Chính sách bảo hành áp dụng cho thương hiệu Intel.', 2, 10001, 1, 0, 10002, '2026-07-01 08:00:00', 10002, '2026-07-01 08:00:00');

-- warranty: 10 records
INSERT INTO warranty (id, order_item_serial_id, warranty_policy_id, start_date, end_date, status, note, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10001, '2026-09-13 08:00:00', '2027-09-13 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-13 08:00:00', 10004, '2026-09-13 08:00:00'),
    (10002, 10002, 10002, '2026-09-14 08:00:00', '2027-09-14 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-14 08:00:00', 10004, '2026-09-14 08:00:00'),
    (10003, 10003, 10003, '2026-09-15 08:00:00', '2027-09-15 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-15 08:00:00', 10004, '2026-09-15 08:00:00'),
    (10004, 10004, 10004, '2026-09-16 08:00:00', '2027-09-16 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-16 08:00:00', 10004, '2026-09-16 08:00:00'),
    (10005, 10005, 10003, '2026-09-17 08:00:00', '2027-09-17 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-17 08:00:00', 10004, '2026-09-17 08:00:00'),
    (10006, 10006, 10004, '2026-09-18 08:00:00', '2027-09-18 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-18 08:00:00', 10004, '2026-09-18 08:00:00'),
    (10007, 10007, 10005, '2026-09-19 08:00:00', '2027-09-19 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-19 08:00:00', 10004, '2026-09-19 08:00:00'),
    (10008, 10008, 10006, '2026-09-20 08:00:00', '2027-09-20 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-20 08:00:00', 10004, '2026-09-20 08:00:00'),
    (10009, 10009, 10005, '2026-09-21 08:00:00', '2027-09-21 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-21 08:00:00', 10004, '2026-09-21 08:00:00'),
    (10010, 10010, 10006, '2026-09-22 08:00:00', '2027-09-22 08:00:00', 1, 'Serial cũ đã đổi bảo hành, lưu lịch sử mua hàng.', 10004, '2026-09-22 08:00:00', 10004, '2026-09-22 08:00:00');

-- warranty_request: 10 records
INSERT INTO warranty_request (id, request_code, warranty_id, customer_id, technician_id, issue_description, inspection_notes, solution, status, completed_at, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DEMO-BH-001', 10001, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00011, serial cũ hoàn nhà cung cấp.', 3, '2026-10-03 08:00:00', 10005, '2026-10-01 08:00:00', 10005, '2026-10-01 08:00:00'),
    (10002, 'DEMO-BH-002', 10002, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00012, serial cũ hoàn nhà cung cấp.', 3, '2026-10-04 08:00:00', 10005, '2026-10-02 08:00:00', 10005, '2026-10-02 08:00:00'),
    (10003, 'DEMO-BH-003', 10003, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00013, serial cũ hoàn nhà cung cấp.', 3, '2026-10-05 08:00:00', 10005, '2026-10-03 08:00:00', 10005, '2026-10-03 08:00:00'),
    (10004, 'DEMO-BH-004', 10004, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00014, serial cũ hoàn nhà cung cấp.', 3, '2026-10-06 08:00:00', 10005, '2026-10-04 08:00:00', 10005, '2026-10-04 08:00:00'),
    (10005, 'DEMO-BH-005', 10005, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00015, serial cũ hoàn nhà cung cấp.', 3, '2026-10-07 08:00:00', 10005, '2026-10-05 08:00:00', 10005, '2026-10-05 08:00:00'),
    (10006, 'DEMO-BH-006', 10006, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00016, serial cũ hoàn nhà cung cấp.', 3, '2026-10-08 08:00:00', 10005, '2026-10-06 08:00:00', 10005, '2026-10-06 08:00:00'),
    (10007, 'DEMO-BH-007', 10007, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00017, serial cũ hoàn nhà cung cấp.', 3, '2026-10-09 08:00:00', 10005, '2026-10-07 08:00:00', 10005, '2026-10-07 08:00:00'),
    (10008, 'DEMO-BH-008', 10008, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00018, serial cũ hoàn nhà cung cấp.', 3, '2026-10-10 08:00:00', 10005, '2026-10-08 08:00:00', 10005, '2026-10-08 08:00:00'),
    (10009, 'DEMO-BH-009', 10009, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00019, serial cũ hoàn nhà cung cấp.', 3, '2026-10-11 08:00:00', 10005, '2026-10-09 08:00:00', 10005, '2026-10-09 08:00:00'),
    (10010, 'DEMO-BH-010', 10010, 10006, 10005, 'Thiết bị hoạt động không ổn định sau thời gian sử dụng.', 'Đã kiểm tra và xác nhận lỗi phần cứng.', 'Thay bằng serial DEMO-SN-00020, serial cũ hoàn nhà cung cấp.', 3, '2026-10-12 08:00:00', 10005, '2026-10-10 08:00:00', 10005, '2026-10-10 08:00:00');

-- warranty_parts: 10 records
INSERT INTO warranty_parts (id, warranty_request_id, product_id, quantity, unit_cost, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10001, 1, 4000000, 2, 10005, '2026-10-03 08:00:00', 10005, '2026-10-03 08:00:00'),
    (10002, 10002, 10002, 1, 2500000, 2, 10005, '2026-10-04 08:00:00', 10005, '2026-10-04 08:00:00'),
    (10003, 10003, 10003, 1, 600000, 2, 10005, '2026-10-05 08:00:00', 10005, '2026-10-05 08:00:00'),
    (10004, 10004, 10004, 1, 1400000, 2, 10005, '2026-10-06 08:00:00', 10005, '2026-10-06 08:00:00'),
    (10005, 10005, 10003, 1, 600000, 2, 10005, '2026-10-07 08:00:00', 10005, '2026-10-07 08:00:00'),
    (10006, 10006, 10004, 1, 1400000, 2, 10005, '2026-10-08 08:00:00', 10005, '2026-10-08 08:00:00'),
    (10007, 10007, 10005, 1, 8000000, 2, 10005, '2026-10-09 08:00:00', 10005, '2026-10-09 08:00:00'),
    (10008, 10008, 10006, 1, 1200000, 2, 10005, '2026-10-10 08:00:00', 10005, '2026-10-10 08:00:00'),
    (10009, 10009, 10005, 1, 8000000, 2, 10005, '2026-10-11 08:00:00', 10005, '2026-10-11 08:00:00'),
    (10010, 10010, 10006, 1, 1200000, 2, 10005, '2026-10-12 08:00:00', 10005, '2026-10-12 08:00:00');

-- warranty_part_serial: 10 records
INSERT INTO warranty_part_serial (id, warranty_part_id, product_serial_id) VALUES
    (10001, 10001, 10011),
    (10002, 10002, 10012),
    (10003, 10003, 10013),
    (10004, 10004, 10014),
    (10005, 10005, 10015),
    (10006, 10006, 10016),
    (10007, 10007, 10017),
    (10008, 10008, 10018),
    (10009, 10009, 10019),
    (10010, 10010, 10020);

-- ---------------------------------------------------------------------------
-- 08. DELIVERY, REVIEWS, COMMENTS & FAVORITES
-- ---------------------------------------------------------------------------

-- delivery: 20 records
INSERT INTO delivery (id, resource_type, resource_id, tracking_code, carrier_name, shipping_fee, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 0, 10001, 'DEMO-SHIP-001', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-11 08:00:00', 10003, '2026-09-13 08:00:00'),
    (10011, 1, 10001, 'DEMO-RETURN-001', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-04 08:00:00', 10003, '2026-10-05 08:00:00'),
    (10002, 0, 10002, 'DEMO-SHIP-002', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-12 08:00:00', 10003, '2026-09-14 08:00:00'),
    (10012, 1, 10002, 'DEMO-RETURN-002', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-05 08:00:00', 10003, '2026-10-06 08:00:00'),
    (10003, 0, 10003, 'DEMO-SHIP-003', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-13 08:00:00', 10003, '2026-09-15 08:00:00'),
    (10013, 1, 10003, 'DEMO-RETURN-003', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-06 08:00:00', 10003, '2026-10-07 08:00:00'),
    (10004, 0, 10004, 'DEMO-SHIP-004', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-14 08:00:00', 10003, '2026-09-16 08:00:00'),
    (10014, 1, 10004, 'DEMO-RETURN-004', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-07 08:00:00', 10003, '2026-10-08 08:00:00'),
    (10005, 0, 10005, 'DEMO-SHIP-005', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-15 08:00:00', 10003, '2026-09-17 08:00:00'),
    (10015, 1, 10005, 'DEMO-RETURN-005', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-08 08:00:00', 10003, '2026-10-09 08:00:00'),
    (10006, 0, 10006, 'DEMO-SHIP-006', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-16 08:00:00', 10003, '2026-09-18 08:00:00'),
    (10016, 1, 10006, 'DEMO-RETURN-006', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-09 08:00:00', 10003, '2026-10-10 08:00:00'),
    (10007, 0, 10007, 'DEMO-SHIP-007', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-17 08:00:00', 10003, '2026-09-19 08:00:00'),
    (10017, 1, 10007, 'DEMO-RETURN-007', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-10 08:00:00', 10003, '2026-10-11 08:00:00'),
    (10008, 0, 10008, 'DEMO-SHIP-008', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-18 08:00:00', 10003, '2026-09-20 08:00:00'),
    (10018, 1, 10008, 'DEMO-RETURN-008', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-11 08:00:00', 10003, '2026-10-12 08:00:00'),
    (10009, 0, 10009, 'DEMO-SHIP-009', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-19 08:00:00', 10003, '2026-09-21 08:00:00'),
    (10019, 1, 10009, 'DEMO-RETURN-009', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-12 08:00:00', 10003, '2026-10-13 08:00:00'),
    (10010, 0, 10010, 'DEMO-SHIP-010', 'Vận chuyển Demo', 0, 2, 10003, '2026-09-20 08:00:00', 10003, '2026-09-22 08:00:00'),
    (10020, 1, 10010, 'DEMO-RETURN-010', 'Vận chuyển Demo', 0, 2, 10003, '2026-10-13 08:00:00', 10003, '2026-10-14 08:00:00');

-- product_reviews: 10 records
INSERT INTO product_reviews (id, product_id, customer_id, rating, content, created_date, last_modified_date) VALUES
    (10001, 10001, 10006, 4, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-04 08:00:00', '2026-10-04 08:00:00'),
    (10002, 10002, 10006, 5, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-05 08:00:00', '2026-10-05 08:00:00'),
    (10003, 10003, 10006, 3, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-06 08:00:00', '2026-10-06 08:00:00'),
    (10004, 10004, 10006, 4, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-07 08:00:00', '2026-10-07 08:00:00'),
    (10005, 10005, 10006, 5, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-08 08:00:00', '2026-10-08 08:00:00'),
    (10006, 10006, 10006, 3, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-09 08:00:00', '2026-10-09 08:00:00'),
    (10007, 10007, 10006, 4, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-10 08:00:00', '2026-10-10 08:00:00'),
    (10008, 10008, 10006, 5, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-11 08:00:00', '2026-10-11 08:00:00'),
    (10009, 10009, 10006, 3, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-12 08:00:00', '2026-10-12 08:00:00'),
    (10010, 10010, 10006, 4, 'Cửa hàng đã hỗ trợ đổi bảo hành. Nội dung này là dữ liệu kiểm thử.', '2026-10-13 08:00:00', '2026-10-13 08:00:00');

-- product_comments: 10 records (5 root comments, 5 replies)
INSERT INTO product_comments (id, product_id, created_by, last_modified_by, is_deleted, parent_id, content, created_date, last_modified_date) VALUES
    (10001, 10001, 10006, 10006, 0, NULL, 'Sản phẩm Demo này còn hàng và được bảo hành bao lâu?', '2026-10-14 08:00:00', '2026-10-14 08:00:00'),
    (10002, 10002, 10006, 10006, 0, NULL, 'Sản phẩm Demo này còn hàng và được bảo hành bao lâu?', '2026-10-15 08:00:00', '2026-10-15 08:00:00'),
    (10003, 10003, 10006, 10006, 0, NULL, 'Sản phẩm Demo này còn hàng và được bảo hành bao lâu?', '2026-10-16 08:00:00', '2026-10-16 08:00:00'),
    (10004, 10004, 10006, 10006, 0, NULL, 'Sản phẩm Demo này còn hàng và được bảo hành bao lâu?', '2026-10-17 08:00:00', '2026-10-17 08:00:00'),
    (10005, 10005, 10006, 10006, 0, NULL, 'Sản phẩm Demo này còn hàng và được bảo hành bao lâu?', '2026-10-18 08:00:00', '2026-10-18 08:00:00'),
    (10006, 10001, 10004, 10004, 0, 10001, 'Sản phẩm hiện vẫn hỗ trợ bảo hành chính hãng 12 tháng tại cửa hàng.', '2026-10-14 09:00:00', '2026-10-14 09:00:00'),
    (10007, 10002, 10004, 10004, 0, 10002, 'Sản phẩm hiện vẫn hỗ trợ bảo hành chính hãng 12 tháng tại cửa hàng.', '2026-10-15 09:00:00', '2026-10-15 09:00:00'),
    (10008, 10003, 10004, 10004, 0, 10003, 'Sản phẩm hiện vẫn hỗ trợ bảo hành chính hãng 12 tháng tại cửa hàng.', '2026-10-16 09:00:00', '2026-10-16 09:00:00'),
    (10009, 10004, 10004, 10004, 0, 10004, 'Sản phẩm hiện vẫn hỗ trợ bảo hành chính hãng 12 tháng tại cửa hàng.', '2026-10-17 09:00:00', '2026-10-17 09:00:00'),
    (10010, 10005, 10004, 10004, 0, 10005, 'Sản phẩm hiện vẫn hỗ trợ bảo hành chính hãng 12 tháng tại cửa hàng.', '2026-10-18 09:00:00', '2026-10-18 09:00:00');

-- product_favorites: 10 records
INSERT INTO product_favorites (id, customer_id, product_id, created_at) VALUES
    (10001, 10006, 10011, '2026-10-20 08:00:00'),
    (10002, 10006, 10012, '2026-10-20 08:00:00'),
    (10003, 10006, 10013, '2026-10-20 08:00:00'),
    (10004, 10006, 10014, '2026-10-20 08:00:00'),
    (10005, 10006, 10015, '2026-10-20 08:00:00'),
    (10006, 10006, 10016, '2026-10-20 08:00:00'),
    (10007, 10006, 10017, '2026-10-20 08:00:00'),
    (10008, 10006, 10018, '2026-10-20 08:00:00'),
    (10009, 10006, 10019, '2026-10-20 08:00:00'),
    (10010, 10006, 10020, '2026-10-20 08:00:00');
