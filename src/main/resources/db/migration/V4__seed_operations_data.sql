-- PC Store: operational & transactional seed data for remaining tables.
-- Requires V1__init_schema.sql, V2__seed_demo_data.sql, and V3__seed_products.sql.
-- Uses fixed IDs starting at 10001 (and 2001..2002 for pre-built PCs) to avoid colliding with V3.
-- Ephemeral auth tables (refresh_tokens, account_challenges) are intentionally left empty.

SET NAMES utf8mb4;

-- ============================================================================
-- 01. PRE-BUILT PC PRODUCTS & BUILDING_PC (2 PCs + 16 component mappings)
-- ============================================================================

INSERT INTO products (id, name, code, price, description, specification, product_type, status, slug, image_url, brand_id, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (2001, 'PC Gaming Core i5-14600K | RTX 5060 8GB | RAM 32GB DDR5 | SSD 512GB', 'PC-GM-5060', 37990000,
     '<p>Bộ PC Gaming lắp sẵn tối ưu cho game eSports và AAA độ phân giải Full HD / 2K, trang bị Intel Core i5-14600K, RTX 5060 8GB GDDR7 và RAM 32GB DDR5.</p>',
     '[{"key":"CPU","name":"Intel Core i5-14600K (14 nhân 20 luồng)"},{"key":"VGA","name":"Gigabyte RTX 5060 WINDFORCE OC 8GB"},{"key":"RAM","name":"32GB DDR5 5600MHz"},{"key":"SSD","name":"512GB NVMe PCIe Gen4"},{"key":"PSU","name":"Gigabyte P750BS 750W 80 Plus Bronze"}]',
     1, 1, 'pc-gaming-i5-14600k-rtx-5060-32gb',
     'https://nguyencongpc.vn/media/product/27879-cooler-master-elite-502-lite-black-1.jpg',
     10067, 0, 10002, '2026-10-01 09:00:00', 10002, '2026-10-01 09:00:00'),
    (2002, 'PC Đồ họa & Gaming RTX 5070 12GB | Core i5-14600K | RAM 32GB RGB | SSD 1TB', 'PC-WS-5070', 56990000,
     '<p>Bộ PC cao cấp phục vụ chơi game 2K Ultra, dựng video 4K và đồ họa 3D với VGA Palit RTX 5070 12GB GDDR7, SSD Kingston KC3000 1TB và nguồn 750W 80 Plus Gold.</p>',
     '[{"key":"CPU","name":"Intel Core i5-14600K (14 nhân 20 luồng)"},{"key":"VGA","name":"Palit GeForce RTX 5070 Infinity 3 12GB"},{"key":"RAM","name":"G.Skill Ripjaws M5 RGB 32GB DDR5 6000MHz"},{"key":"SSD","name":"Kingston KC3000 1TB NVMe Gen4"},{"key":"PSU","name":"Gigabyte GP-UD750GM PG5 750W 80 Plus Gold"}]',
     1, 1, 'pc-do-hoa-gaming-rtx-5070-32gb-1tb',
     'https://nguyencongpc.vn/media/product/27960-thermaltake-view-290-tg-argb-0-1.jpg',
     10005, 0, 10002, '2026-10-01 09:30:00', 10002, '2026-10-01 09:30:00');

INSERT INTO category_products (id, product_id, category_id, is_primary) VALUES
    (5001, 2001, 10005, 0),
    (5002, 2001, 10006, 1),
    (5003, 2002, 10005, 0),
    (5004, 2002, 10007, 1);

INSERT INTO building_pc (id, pc_id, product_id, quantity) VALUES
    -- PC 2001: PC Gaming RTX 5060
    (10001, 2001, 278,  1), -- CPU Intel Core i5 14600K
    (10002, 2001, 430,  1), -- Mainboard ASUS TUF Gaming X570-Plus (WI-FI)
    (10003, 2001, 643,  1), -- RAM ADATA XPG Lancer Blade 32GB DDR5
    (10004, 2001, 803,  1), -- VGA Gigabyte RTX 5060 WINDFORCE OC 8GB
    (10005, 2001, 979,  1), -- SSD Lexar NQ780 512GB NVMe Gen4
    (10006, 2001, 1192, 1), -- PSU Gigabyte P750BS 750W Bronze
    (10007, 2001, 1411, 1), -- Case Cooler Master Elite 502 Lite Black
    (10008, 2001, 1604, 1), -- AIO ASUS TUF Gaming LC 240 ARGB
    -- PC 2002: PC Đồ họa & Gaming RTX 5070
    (10009, 2002, 278,  1), -- CPU Intel Core i5 14600K
    (10010, 2002, 430,  1), -- Mainboard ASUS TUF Gaming X570-Plus (WI-FI)
    (10011, 2002, 646,  1), -- RAM G.Skill Ripjaws M5 RGB 32GB DDR5
    (10012, 2002, 800,  1), -- VGA Palit GeForce RTX 5070 Infinity 3 12GB
    (10013, 2002, 986,  1), -- SSD Kingston KC3000 1024GB NVMe Gen4
    (10014, 2002, 1199, 1), -- PSU Gigabyte GP-UD750GM PG5 750W Gold
    (10015, 2002, 1415, 1), -- Case Thermaltake View 290 TG ARGB
    (10016, 2002, 1604, 1); -- AIO ASUS TUF Gaming LC 240 ARGB

-- ============================================================================
-- 02. PURCHASING & INVENTORY
-- ============================================================================

INSERT INTO purchase_orders (id, code, name, supplier_id, order_date, expected_date, status, description, total_amount, is_deleted, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'PO-2026-0001', 'Nhập lô Laptop Gaming & Màn hình tháng 10/2026', 10001, '2026-10-05 09:00:00', '2026-10-10 17:00:00', 3, 'Đơn nhập hàng chính hãng Synnex FPT đợt 1 tháng 10.', 303500000, 0, 10002, '2026-10-05 09:00:00', 10002, '2026-10-10 15:00:00'),
    (10002, 'PO-2026-0002', 'Nhập linh kiện PC hiệu năng cao tháng 10/2026',  10002, '2026-10-08 10:30:00', '2026-10-14 17:00:00', 3, 'Nhập CPU, VGA RTX 5070, SSD KC3000 và RAM DDR5 từ DGW.', 202200000, 0, 10002, '2026-10-08 10:30:00', 10002, '2026-10-13 16:00:00'),
    (10003, 'PO-2026-0003', 'Nhập bổ sung VGA RTX 5060 & Màn hình Dell',      10003, '2026-11-28 08:45:00', '2026-12-05 17:00:00', 2, 'Đã duyệt, đang chờ nhà cung cấp Thủy Linh giao hàng.', 77000000, 0, 10002, '2026-11-28 08:45:00', 10002, '2026-11-29 10:00:00'),
    (10004, 'PO-2026-0004', 'Đề xuất nhập Laptop Asus Zenbook 14 OLED',       10005, '2026-12-01 14:00:00', '2026-12-10 17:00:00', 1, 'Chờ quản lý phê duyệt đơn nhập bổ sung cuối năm.', 82500000, 0, 10003, '2026-12-01 14:00:00', 10003, '2026-12-01 14:00:00');

INSERT INTO purchase_order_items (id, purchase_order_id, product_id, quantity_order, unit_cost, quantity_received, subtotal, created_by, created_date, last_modified_by, last_modified_date) VALUES
    -- PO-2026-0001
    (10001, 10001, 1,    5, 33500000, 5, 167500000, 10002, '2026-10-05 09:00:00', 10003, '2026-10-10 14:30:00'),
    (10002, 10001, 2,    5, 23000000, 5, 115000000, 10002, '2026-10-05 09:00:00', 10003, '2026-10-10 14:30:00'),
    (10003, 10001, 1862, 6, 3500000,  6, 21000000,  10002, '2026-10-05 09:00:00', 10003, '2026-10-10 14:30:00'),
    -- PO-2026-0002
    (10004, 10002, 278,  6, 4400000,  6, 26400000,  10002, '2026-10-08 10:30:00', 10004, '2026-10-13 15:30:00'),
    (10005, 10002, 800,  4, 21500000, 4, 86000000,  10002, '2026-10-08 10:30:00', 10004, '2026-10-13 15:30:00'),
    (10006, 10002, 986,  8, 5100000,  8, 40800000,  10002, '2026-10-08 10:30:00', 10004, '2026-10-13 15:30:00'),
    (10007, 10002, 646,  5, 9800000,  5, 49000000,  10002, '2026-10-08 10:30:00', 10004, '2026-10-13 15:30:00'),
    -- PO-2026-0003
    (10008, 10003, 803,  5, 10800000, 0, 54000000,  10002, '2026-11-28 08:45:00', 10002, '2026-11-28 08:45:00'),
    (10009, 10003, 1868, 5, 4600000,  0, 23000000,  10002, '2026-11-28 08:45:00', 10002, '2026-11-28 08:45:00'),
    -- PO-2026-0004
    (10010, 10004, 245,  3, 27500000, 0, 82500000,  10003, '2026-12-01 14:00:00', 10003, '2026-12-01 14:00:00');

INSERT INTO goods_receipts (id, code, name, purchase_order_id, received_at, received_by, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'GR-2026-0001', 'Phiếu nhập kho lô Laptop & Màn hình PO-2026-0001', 10001, '2026-10-10 14:30:00', 10003, 1, 10003, '2026-10-10 14:30:00', 10002, '2026-10-10 15:00:00'),
    (10002, 'GR-2026-0002', 'Phiếu nhập kho lô linh kiện PC PO-2026-0002',      10002, '2026-10-13 15:30:00', 10004, 1, 10004, '2026-10-13 15:30:00', 10002, '2026-10-13 16:00:00');

INSERT INTO receipt_items (id, goods_receipt_id, purchase_order_item_id, actual_unit_cost, quantity_received, quantity_accepted, quantity_defective, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10001, 33500000, 5, 5, 0, 10003, '2026-10-10 14:30:00', 10003, '2026-10-10 14:30:00'),
    (10002, 10001, 10002, 23000000, 5, 4, 1, 10003, '2026-10-10 14:30:00', 10003, '2026-10-10 14:30:00'),
    (10003, 10001, 10003, 3500000,  6, 6, 0, 10003, '2026-10-10 14:30:00', 10003, '2026-10-10 14:30:00'),
    (10004, 10002, 10004, 4400000,  6, 6, 0, 10004, '2026-10-13 15:30:00', 10004, '2026-10-13 15:30:00'),
    (10005, 10002, 10005, 21500000, 4, 3, 1, 10004, '2026-10-13 15:30:00', 10004, '2026-10-13 15:30:00'),
    (10006, 10002, 10006, 5100000,  8, 8, 0, 10004, '2026-10-13 15:30:00', 10004, '2026-10-13 15:30:00'),
    (10007, 10002, 10007, 9800000,  5, 5, 0, 10004, '2026-10-13 15:30:00', 10004, '2026-10-13 15:30:00');

INSERT INTO product_serials (id, product_id, receipt_item_id, serial_number, status, created_by, created_date, last_modified_by, last_modified_date, is_terminated) VALUES
    -- Product 1: Laptop Gigabyte Gaming A16
    (10001, 1,    10001, 'SN-GBA16-20260001',   8, 10003, '2026-10-10 14:35:00', 10005, '2026-10-16 11:00:00', 0), -- sold (Order 10001)
    (10002, 1,    10001, 'SN-GBA16-20260002',   7, 10003, '2026-10-10 14:35:00', 10005, '2026-11-26 10:00:00', 0), -- delivering (Order 10003)
    (10003, 1,    10001, 'SN-GBA16-20260003',   2, 10003, '2026-10-10 14:35:00', 10003, '2026-10-10 14:35:00', 0), -- in_stock
    (10004, 1,    10001, 'SN-GBA16-20260004',   2, 10003, '2026-10-10 14:35:00', 10003, '2026-10-10 14:35:00', 0), -- in_stock
    -- Product 2: Laptop ASUS TUF Gaming A15
    (10005, 2,    10002, 'SN-TUFA15-20260001',  8, 10003, '2026-10-10 14:36:00', 10005, '2026-10-22 14:00:00', 0), -- sold (Order 10002)
    (10006, 2,    10002, 'SN-TUFA15-20260002',  5, 10003, '2026-10-10 14:36:00', 10003, '2026-10-18 16:00:00', 1), -- returned to supplier (PR 10001)
    (10007, 2,    10002, 'SN-TUFA15-20260003',  2, 10003, '2026-10-10 14:36:00', 10003, '2026-10-10 14:36:00', 0), -- in_stock
    (10008, 2,    10002, 'SN-TUFA15-20260004',  2, 10003, '2026-10-10 14:36:00', 10003, '2026-10-10 14:36:00', 0), -- in_stock
    -- Product 1862: Màn hình Gigabyte G27Q20T
    (10009, 1862, 10003, 'SN-G27Q20T-20260001', 8, 10003, '2026-10-10 14:37:00', 10005, '2026-10-16 11:00:00', 0), -- sold (Order 10001)
    (10010, 1862, 10003, 'SN-G27Q20T-20260002', 8, 10003, '2026-10-10 14:37:00', 10006, '2026-11-05 15:00:00', 0), -- sold (Order 10004)
    (10011, 1862, 10003, 'SN-G27Q20T-20260003', 2, 10003, '2026-10-10 14:37:00', 10003, '2026-10-10 14:37:00', 0), -- in_stock
    (10012, 1862, 10003, 'SN-G27Q20T-20260004', 2, 10003, '2026-10-10 14:37:00', 10003, '2026-10-10 14:37:00', 0), -- in_stock
    -- Product 278: CPU Intel Core i5 14600K
    (10013, 278,  10004, 'SN-I514600K-20260001',8, 10004, '2026-10-13 15:35:00', 10006, '2026-11-05 15:00:00', 0), -- sold (Order 10004)
    (10014, 278,  10004, 'SN-I514600K-20260002',2, 10004, '2026-10-13 15:35:00', 10004, '2026-10-13 15:35:00', 0), -- in_stock
    (10015, 278,  10004, 'SN-I514600K-20260003',2, 10004, '2026-10-13 15:35:00', 10004, '2026-10-13 15:35:00', 0), -- in_stock
    -- Product 800: VGA Palit RTX 5070 12GB
    (10016, 800,  10005, 'SN-RTX5070-20260001', 8, 10004, '2026-10-13 15:36:00', 10006, '2026-11-05 15:00:00', 0), -- sold (Order 10004)
    (10017, 800,  10005, 'SN-RTX5070-20260002', 4, 10004, '2026-10-13 15:36:00', 10004, '2026-11-28 09:00:00', 0), -- returning to supplier (PR 10002)
    (10018, 800,  10005, 'SN-RTX5070-20260003', 2, 10004, '2026-10-13 15:36:00', 10004, '2026-10-13 15:36:00', 0), -- in_stock
    -- Product 986: SSD Kingston KC3000 1TB
    (10019, 986,  10006, 'SN-KC3000-20260001',  8, 10004, '2026-10-13 15:37:00', 10005, '2026-10-22 14:00:00', 0), -- sold (Order 10002)
    (10020, 986,  10006, 'SN-KC3000-20260002',  9, 10004, '2026-10-13 15:37:00', 10007, '2026-11-18 16:00:00', 0), -- using_by_technical (Warranty replacement)
    (10021, 986,  10006, 'SN-KC3000-20260003',  6, 10004, '2026-10-13 15:37:00', 10003, '2026-12-01 09:30:00', 0), -- packing (Order 10005)
    (10022, 986,  10006, 'SN-KC3000-20260004',  2, 10004, '2026-10-13 15:37:00', 10004, '2026-10-13 15:37:00', 0), -- in_stock
    -- Product 646: RAM G.Skill Ripjaws M5 RGB 32GB DDR5
    (10023, 646,  10007, 'SN-GSK32G-20260001',  9, 10004, '2026-10-13 15:38:00', 10008, '2026-11-29 11:00:00', 0), -- using_by_technical (Warranty upgrade)
    (10024, 646,  10007, 'SN-GSK32G-20260002',  2, 10004, '2026-10-13 15:38:00', 10004, '2026-10-13 15:38:00', 0), -- in_stock
    (10025, 646,  10007, 'SN-GSK32G-20260003',  2, 10004, '2026-10-13 15:38:00', 10004, '2026-10-13 15:38:00', 0); -- in_stock

INSERT INTO purchase_returns (id, code, name, supplier_id, reason, description, return_date, total_amount, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'PR-2026-0001', 'Trả hàng lỗi Laptop ASUS TUF A15 về Synnex FPT', 10001, 'Lỗi màn hình sọc ngang ngay khi kiểm kho',       'Phát hiện lỗi điểm ảnh và sọc màn hình lúc bóc seal kiểm tra nhập kho.', '2026-10-12 09:00:00', 23000000, 2, 10003, '2026-10-11 10:00:00', 10002, '2026-10-18 16:00:00'),
    (10002, 'PR-2026-0002', 'Trả hàng lỗi VGA Palit RTX 5070 về Digiworld',   10002, 'Quạt tản nhiệt kêu to bất thường khi test tải', 'Đã gửi chuyển phát nhanh trả về trung tâm bảo hành nhà phân phối DGW.',  '2026-11-28 09:00:00', 21500000, 1, 10004, '2026-11-27 15:00:00', 10004, '2026-11-28 09:00:00');

INSERT INTO purchase_return_items (id, purchase_return_id, product_serial_id, unit_cost, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10006, 23000000, 10003, '2026-10-11 10:00:00', 10003, '2026-10-11 10:00:00'),
    (10002, 10002, 10017, 21500000, 10004, '2026-11-27 15:00:00', 10004, '2026-11-27 15:00:00');

-- ============================================================================
-- 03. SALES: CARTS, ORDERS, ORDER ITEMS & ALLOCATED SERIALS
-- ============================================================================

INSERT INTO carts (id, customer_id, quantity) VALUES
    (10001, 10011, 2),
    (10002, 10012, 1),
    (10003, 10015, 3);

INSERT INTO cart_items (id, cart_id, product_id, quantity, unit_price, created_date, last_modified_date) VALUES
    (10001, 10001, 803,  1, 12500000, '2026-11-29 20:10:00', '2026-11-29 20:10:00'),
    (10002, 10001, 979,  1, 2590000,  '2026-11-29 20:15:00', '2026-11-29 20:15:00'),
    (10003, 10002, 245,  1, 31390000, '2026-11-30 14:20:00', '2026-11-30 14:20:00'),
    (10004, 10003, 278,  1, 5190000,  '2026-12-01 09:05:00', '2026-12-01 09:05:00'),
    (10005, 10003, 1411, 1, 1050000,  '2026-12-01 09:08:00', '2026-12-01 09:08:00'),
    (10006, 10003, 1864, 1, 3350000,  '2026-12-01 09:12:00', '2026-12-01 09:12:00');

INSERT INTO orders (id, code, user_id, type, total_amount, discount_amount, final_amount, status, address, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'DH-2026-0001', 10011, 1, 42140000, 500000,  41640000, 4, '12 Xuân Thủy, Cầu Giấy, Hà Nội',     10011, '2026-10-15 10:00:00', 10005, '2026-10-16 11:00:00'),
    (10002, 'DH-2026-0002', 10012, 1, 32680000, 0,       32680000, 4, '24 Nguyễn Trãi, Thanh Xuân, Hà Nội', 10012, '2026-10-20 14:30:00', 10005, '2026-10-22 14:00:00'),
    (10003, 'DH-2026-0003', 10013, 1, 37890000, 1000000, 36890000, 3, '88 Láng Hạ, Đống Đa, Hà Nội',        10013, '2026-11-25 19:20:00', 10005, '2026-11-26 10:00:00'),
    (10004, 'DH-2026-0004', 10014, 0, 34340000, 340000,  34000000, 4, 'Mua trực tiếp tại 128 Thái Hà, HN',  10006, '2026-11-05 14:15:00', 10006, '2026-11-05 15:00:00'),
    (10005, 'DH-2026-0005', 10015, 1, 6090000,  0,       6090000,  1, '102 Phố Huế, Hai Bà Trưng, Hà Nội',  10015, '2026-11-30 16:40:00', 10005, '2026-12-01 09:30:00'),
    (10006, 'DH-2026-0006', 10016, 1, 27690000, 0,       27690000, 0, '35 Cầu Giấy, Cầu Giấy, Hà Nội',      10016, '2026-12-02 10:15:00', 10016, '2026-12-02 10:15:00');

INSERT INTO order_items (id, order_id, product_id, quantity, unit_price, discount_amount, subtotal, created_date, last_modified_date) VALUES
    -- DH-2026-0001
    (10001, 10001, 1,    1, 37890000, 500000,  37390000, '2026-10-15 10:00:00', '2026-10-15 10:00:00'),
    (10002, 10001, 1862, 1, 4250000,  0,       4250000,  '2026-10-15 10:00:00', '2026-10-15 10:00:00'),
    -- DH-2026-0002
    (10003, 10002, 2,    1, 26590000, 0,       26590000, '2026-10-20 14:30:00', '2026-10-20 14:30:00'),
    (10004, 10002, 986,  1, 6090000,  0,       6090000,  '2026-10-20 14:30:00', '2026-10-20 14:30:00'),
    -- DH-2026-0003
    (10005, 10003, 1,    1, 37890000, 1000000, 36890000, '2026-11-25 19:20:00', '2026-11-25 19:20:00'),
    -- DH-2026-0004
    (10006, 10004, 800,  1, 24900000, 340000,  24560000, '2026-11-05 14:15:00', '2026-11-05 14:15:00'),
    (10007, 10004, 278,  1, 5190000,  0,       5190000,  '2026-11-05 14:15:00', '2026-11-05 14:15:00'),
    (10008, 10004, 1862, 1, 4250000,  0,       4250000,  '2026-11-05 14:15:00', '2026-11-05 14:15:00'),
    -- DH-2026-0005
    (10009, 10005, 986,  1, 6090000,  0,       6090000,  '2026-11-30 16:40:00', '2026-11-30 16:40:00'),
    -- DH-2026-0006
    (10010, 10006, 3,    1, 27690000, 0,       27690000, '2026-12-02 10:15:00', '2026-12-02 10:15:00');

INSERT INTO order_item_serial (id, order_item_id, product_serial_id, created_date) VALUES
    (10001, 10001, 10001, '2026-10-15 11:00:00'),
    (10002, 10002, 10009, '2026-10-15 11:00:00'),
    (10003, 10003, 10005, '2026-10-20 15:30:00'),
    (10004, 10004, 10019, '2026-10-20 15:30:00'),
    (10005, 10005, 10002, '2026-11-26 09:00:00'),
    (10006, 10006, 10016, '2026-11-05 14:30:00'),
    (10007, 10007, 10013, '2026-11-05 14:30:00'),
    (10008, 10008, 10010, '2026-11-05 14:30:00'),
    (10009, 10009, 10021, '2026-12-01 09:30:00');

-- ============================================================================
-- 04. BILLING & PAYMENTS: INVOICES, PAYMENT
-- ============================================================================

INSERT INTO invoices (id, code, order_id, invoice_date, total_amount, discount_amount, tax_amount, amount, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'INV-2026-0001', 10001, '2026-10-15 10:05:00', 42140000, 500000,  0, 41640000, 2, 10005, '2026-10-15 10:05:00', 10005, '2026-10-15 10:06:00'),
    (10002, 'INV-2026-0002', 10002, '2026-10-20 14:40:00', 32680000, 0,       0, 32680000, 2, 10005, '2026-10-20 14:40:00', 10005, '2026-10-22 14:00:00'),
    (10003, 'INV-2026-0003', 10003, '2026-11-25 19:25:00', 37890000, 1000000, 0, 36890000, 2, 10005, '2026-11-25 19:25:00', 10005, '2026-11-25 19:26:00'),
    (10004, 'INV-2026-0004', 10004, '2026-11-05 14:45:00', 34340000, 340000,  0, 34000000, 2, 10006, '2026-11-05 14:45:00', 10006, '2026-11-05 14:50:00'),
    (10005, 'INV-2026-0005', 10005, '2026-12-01 09:35:00', 6090000,  0,       0, 6090000,  0, 10005, '2026-12-01 09:35:00', 10005, '2026-12-01 09:35:00');

INSERT INTO payment (id, order_id, payment_method_id, amount, transaction_code, status, paid_at, created_date, last_modified_date) VALUES
    (10001, 10001, 10002, 41640000, 'ZP2610150001',   1, '2026-10-15 10:06:00', '2026-10-15 10:05:00', '2026-10-15 10:06:00'),
    (10002, 10002, 10001, 32680000, 'COD2610220002',  1, '2026-10-22 14:00:00', '2026-10-20 14:30:00', '2026-10-22 14:00:00'),
    (10003, 10003, 10002, 36890000, 'ZP2611250003',   1, '2026-11-25 19:26:00', '2026-11-25 19:25:00', '2026-11-25 19:26:00'),
    (10004, 10004, 10001, 34000000, 'CASH2611050004', 1, '2026-11-05 14:50:00', '2026-11-05 14:45:00', '2026-11-05 14:50:00'),
    (10005, 10005, 10001, 6090000,  'COD2611300005',  0, NULL,                  '2026-11-30 16:40:00', '2026-11-30 16:40:00'),
    (10006, 10006, 10002, 27690000, 'ZP2612020006',   0, NULL,                  '2026-12-02 10:15:00', '2026-12-02 10:15:00');

-- ============================================================================
-- 05. WARRANTY & TECHNICAL SERVICE
-- ============================================================================

INSERT INTO warranty (id, order_item_serial_id, warranty_policy_id, start_date, end_date, status, note, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 10003, '2026-10-16 11:00:00', '2028-10-15 23:59:59', 1, 'Kích hoạt bảo hành tự động khi hoàn tất đơn DH-2026-0001.', 10005, '2026-10-16 11:00:00', 10005, '2026-10-16 11:00:00'),
    (10002, 10002, 10005, '2026-10-16 11:00:00', '2028-10-15 23:59:59', 1, 'Kích hoạt bảo hành màn hình đơn DH-2026-0001.',             10005, '2026-10-16 11:00:00', 10005, '2026-10-16 11:00:00'),
    (10003, 10003, 10003, '2026-10-22 14:00:00', '2028-10-21 23:59:59', 1, 'Kích hoạt bảo hành Laptop ASUS TUF đơn DH-2026-0002.',     10005, '2026-10-22 14:00:00', 10005, '2026-10-22 14:00:00'),
    (10004, 10004, 10001, '2026-10-22 14:00:00', '2029-10-21 23:59:59', 1, 'Kích hoạt bảo hành SSD Kingston KC3000 đơn DH-2026-0002.', 10005, '2026-10-22 14:00:00', 10005, '2026-10-22 14:00:00'),
    (10005, 10006, 10001, '2026-11-05 15:00:00', '2029-11-04 23:59:59', 1, 'Kích hoạt bảo hành VGA Palit RTX 5070 đơn DH-2026-0004.',  10006, '2026-11-05 15:00:00', 10006, '2026-11-05 15:00:00');

INSERT INTO warranty_request (id, request_code, warranty_id, customer_id, technician_id, issue_description, inspection_notes, solution, status, completed_at, total_cost, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 'WR-2026-0001', 10004, 10012, 10007,
     'Ổ cứng SSD nhận chập chờn khi khởi động Windows, thỉnh thoảng treo BIOS.',
     'Kiểm tra thực tế xác nhận lỗi controller NVMe do nhà sản xuất, tem bảo hành nguyên vẹn.',
     'Đổi mới 1-1 ổ cứng SSD Kingston KC3000 1TB chính hãng miễn phí.',
     3, '2026-11-18 16:30:00', 0, 10012, '2026-11-16 09:15:00', 10007, '2026-11-18 16:30:00'),
    (10002, 'WR-2026-0002', 10003, 10012, 10008,
     'Kiểm tra nhiệt độ máy khi chơi game và khách yêu cầu nâng cấp thêm bộ nhớ RAM.',
     'Đã vệ sinh bụi quạt và tra keo tản nhiệt mới; máy hoạt động ổn định, giữ linh kiện nâng cấp theo yêu cầu.',
     'Bảo dưỡng vệ sinh miễn phí theo chính sách + lắp đặt nâng cấp kit RAM 32GB.',
     1, NULL, 11500000, 10012, '2026-11-29 10:00:00', 10008, '2026-11-29 11:30:00'),
    (10003, 'WR-2026-0003', 10005, 10014, NULL,
     'Cổng DisplayPort số 2 trên card RTX 5070 thỉnh thoảng mất tín hiệu màn hình.',
     NULL, NULL,
     0, NULL, 0, 10014, '2026-12-01 15:45:00', 10014, '2026-12-01 15:45:00');

INSERT INTO warranty_parts (id, warranty_request_id, type, product_id, quantity, unit_cost, original_price, warranty_coverage_percent, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 10001, 0, 986, 1, 0,        6090000,  100, 2, 10007, '2026-11-17 14:00:00', 10007, '2026-11-18 16:00:00'),
    (10002, 10002, 2, 646, 1, 11500000, 11500000, 0,   1, 10008, '2026-11-29 11:00:00', 10008, '2026-11-29 11:00:00');

INSERT INTO warranty_part_serial (id, warranty_part_id, product_serial_id) VALUES
    (10001, 10001, 10020),
    (10002, 10002, 10023);

-- ============================================================================
-- 06. DELIVERY, REVIEWS, COMMENTS & FAVORITES
-- ============================================================================

INSERT INTO delivery (id, resource_type, resource_id, tracking_code, carrier_name, shipping_fee, status, created_by, created_date, last_modified_by, last_modified_date) VALUES
    (10001, 0, 10001, 'GHN-2610150001',   'Giao Hàng Nhanh',      35000, 2, 10005, '2026-10-15 13:00:00', 10005, '2026-10-16 11:00:00'),
    (10002, 0, 10002, 'GHTK-2610200002',  'Giao Hàng Tiết Kiệm',  30000, 2, 10005, '2026-10-20 16:30:00', 10005, '2026-10-22 14:00:00'),
    (10003, 0, 10003, 'VTP-2611260003',   'Viettel Post',         45000, 1, 10005, '2026-11-26 10:00:00', 10005, '2026-11-27 08:30:00'),
    (10004, 1, 10002, 'VTP-PR-2611280004','Viettel Post',         50000, 1, 10004, '2026-11-28 09:00:00', 10004, '2026-11-28 14:00:00');

INSERT INTO product_reviews (id, product_id, customer_id, rating, content, created_date, last_modified_date) VALUES
    (10001, 1,    10011, 5, 'Máy chạy cực mượt, RTX 5060 chiến game 2K ổn định, màn hình 16:10 165Hz rất đẹp.',             '2026-10-20 21:00:00', '2026-10-20 21:00:00'),
    (10002, 1862, 10011, 5, 'Màn 27 inch QHD 210Hz quá ngon trong tầm giá, màu sắc chuẩn, không bị hở sáng.',               '2026-10-20 21:10:00', '2026-10-20 21:10:00'),
    (10003, 2,    10012, 4, 'ASUS TUF build chắc chắn, tản nhiệt ổn, điểm trừ nhỏ là hơi nặng khi mang đi học cả ngày.',    '2026-10-28 19:30:00', '2026-10-28 19:30:00'),
    (10004, 986,  10012, 5, 'Tốc độ đọc ghi đúng chuẩn Gen4 7000MB/s, cài Windows và load game rất nhanh. Bảo hành tốt.',   '2026-11-20 10:00:00', '2026-11-20 10:00:00'),
    (10005, 800,  10014, 5, 'Palit RTX 5070 3 fan chạy mát và êm, thân card gọn dễ lắp vào case mid-tower.',                 '2026-11-12 18:45:00', '2026-11-12 18:45:00'),
    (10006, 278,  10014, 5, 'Core i5-14600K hiệu năng đa nhân cực mạnh cho cả dựng video lẫn chơi game.',                    '2026-11-12 18:50:00', '2026-11-12 18:50:00');

INSERT INTO product_comments (id, product_id, created_by, parent_id, content, last_modified_by, is_deleted, created_date, last_modified_date) VALUES
    (10001, 1,    10013, NULL,  'Shop cho hỏi mẫu Gigabyte Gaming A16 này còn khe trống để lắp thêm SSD M.2 không ạ?',                                                  10013, 0, '2026-11-24 15:00:00', '2026-11-24 15:00:00'),
    (10002, 1,    10005, 10001, 'Chào bạn, máy có sẵn 2 khe M.2 (1 khe đã lắp 512GB, còn trống 1 khe hỗ trợ nâng cấp tối đa 4TB), shop hỗ trợ lắp miễn phí ạ!',        10005, 0, '2026-11-24 15:18:00', '2026-11-24 15:18:00'),
    (10003, 800,  10015, NULL,  'Card RTX 5070 Infinity 3 này dùng nguồn 650W 80 Plus Bronze có đủ không shop?',                                                        10015, 0, '2026-11-26 20:10:00', '2026-11-26 20:10:00'),
    (10004, 800,  10007, 10003, 'Chào bạn, hãng khuyến nghị tối thiểu 650W nhưng để ổn định lâu dài bạn nên chọn nguồn 750W chuẩn ATX 3.0/3.1 có sẵn cáp 12V-2x6 nhé.', 10007, 0, '2026-11-26 20:35:00', '2026-11-26 20:35:00'),
    (10005, 1862, 10016, NULL,  'Màn hình Gigabyte G27Q20T có kèm sẵn dây DisplayPort 1.4 trong hộp không ạ?',                                                          10016, 0, '2026-11-30 11:05:00', '2026-11-30 11:05:00'),
    (10006, 1862, 10006, 10005, 'Dạ có kèm sẵn dây DisplayPort 1.4 và dây nguồn trong hộp để bạn kéo đủ 210Hz ở độ phân giải 2K ạ!',                                    10006, 0, '2026-11-30 11:20:00', '2026-11-30 11:20:00');

INSERT INTO product_favorites (id, customer_id, product_id, created_at) VALUES
    (10001, 10011, 800,  '2026-11-10 09:00:00'),
    (10002, 10011, 2001, '2026-11-15 21:30:00'),
    (10003, 10012, 1,    '2026-11-18 19:00:00'),
    (10004, 10013, 1862, '2026-11-25 19:15:00'),
    (10005, 10015, 2002, '2026-11-28 14:20:00'),
    (10006, 10016, 245,  '2026-12-01 22:00:00');

-- ============================================================================
-- 07. SYSTEM LOGS & AUDIT TRAIL
-- ============================================================================

INSERT INTO system_logs (id, user_id, username, user_role, module, action, status, resource_type, resource_id, resource_code, description, detail_json, ip_address, user_agent, http_method, request_uri, created_date) VALUES
    (10001, 10001, 'admin',      0, 0,  0, 1, 'USER',             10001, 'admin',        'Đăng nhập hệ thống quản trị thành công',                         '{"rememberMe":true}',                                   '127.0.0.1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)', 'POST',  '/api/v1/auth/login',                    '2026-10-05 08:50:00'),
    (10002, 10002, 'manager',    1, 4,  2, 1, 'PURCHASE_ORDER',   10001, 'PO-2026-0001', 'Tạo đơn nhập hàng PO-2026-0001 từ Synnex FPT',                   '{"supplierId":10001,"totalAmount":303500000}',           '127.0.0.1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)', 'POST',  '/api/v1/purchase-orders',               '2026-10-05 09:00:00'),
    (10003, 10003, 'warehouse',  3, 5,  2, 1, 'GOODS_RECEIPT',    10001, 'GR-2026-0001', 'Tạo và xác nhận phiếu nhập kho GR-2026-0001',                    '{"purchaseOrderId":10001,"accepted":15,"defective":1}', '127.0.0.1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)', 'POST',  '/api/v1/goods-receipts',                '2026-10-10 14:30:00'),
    (10004, 10011, 'customer01', 2, 8,  2, 1, 'ORDER',            10001, 'DH-2026-0001', 'Khách hàng đặt đơn hàng trực tuyến DH-2026-0001',                '{"finalAmount":41640000,"itemCount":2}',                 '14.232.110.45', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)', 'POST',  '/api/v1/orders',                        '2026-10-15 10:00:00'),
    (10005, NULL,  NULL,         NULL, 9, 8, 1, 'PAYMENT',        10001, 'ZP2610150001', 'Webhook ZaloPay xác nhận thanh toán thành công cho DH-2026-0001','{"orderId":10001,"amount":41640000}',                    '118.69.120.15', 'ZaloPay-Webhook/1.0',                       'POST',  '/api/v1/payments/zalopay/callback',     '2026-10-15 10:06:00'),
    (10006, 10005, 'sales',      4, 10, 4, 1, 'DELIVERY',         10001, 'GHN-2610150001','Cập nhật trạng thái vận đơn GHN-2610150001 sang Đã giao',        '{"oldStatus":1,"newStatus":2}',                          '127.0.0.1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)', 'PATCH', '/api/v1/deliveries/10001/status',       '2026-10-16 11:00:00'),
    (10007, 10007, 'tech',       5, 11, 4, 1, 'WARRANTY_REQUEST', 10001, 'WR-2026-0001', 'Hoàn tất yêu cầu bảo hành đổi mới SSD WR-2026-0001',             '{"oldStatus":1,"newStatus":3,"totalCost":0}',            '127.0.0.1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)', 'PATCH', '/api/v1/warranty-requests/10001/status','2026-11-18 16:30:00'),
    (10008, 10006, 'sales02',    4, 8,  2, 1, 'ORDER',            10004, 'DH-2026-0004', 'Tạo đơn bán hàng tại quầy DH-2026-0004',                         '{"type":0,"finalAmount":34000000}',                      '127.0.0.1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)', 'POST',  '/api/v1/orders/in-store',               '2026-11-05 14:15:00');
