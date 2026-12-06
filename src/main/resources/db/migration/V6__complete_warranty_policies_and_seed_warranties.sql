-- ============================================================================
-- V6: Bổ sung chính sách bảo hành còn thiếu, backfill bảo hành cho toàn bộ sản phẩm đã bán
--     và bổ sung dữ liệu mẫu cho trạng thái HẾT BẢO HÀNH (EXPIRED) & KHÔNG CÓ BẢO HÀNH (NO_WARRANTY)
-- ============================================================================

-- 1. Bổ sung chính sách bảo hành cho các danh mục phần cứng còn thiếu trong V2__seed_catalog.sql
--    (Giữ nguyên danh mục 10035 - Phần mềm bản quyền không có bảo hành phần cứng)
INSERT INTO warranty_policy (
    id, name, duration_days, description, target_type, target_id,
    status, is_deleted, created_by, created_date, last_modified_by, last_modified_date
)
SELECT
    10006,
    'Bảo hành Bàn & Ghế Gaming 12 tháng',
    365,
    'Áp dụng bảo hành chính hãng 12 tháng cho các sản phẩm Bàn & Ghế Gaming công thái học (khung thép, piston, bánh xe).',
    0,
    10026,
    1,
    0,
    10002,
    '2026-07-01 08:00:00',
    10002,
    '2026-07-01 08:00:00'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM warranty_policy wp WHERE wp.id = 10006);

INSERT INTO warranty_policy (
    id, name, duration_days, description, target_type, target_id,
    status, is_deleted, created_by, created_date, last_modified_by, last_modified_date
)
SELECT
    10007,
    'Bảo hành Phụ kiện PC chính hãng 6 tháng',
    180,
    'Áp dụng bảo hành 6 tháng đổi mới lỗi kỹ thuật cho phụ kiện PC, dây cáp kết nối, phụ kiện mở rộng.',
    0,
    10027,
    1,
    0,
    10002,
    '2026-07-01 08:00:00',
    10002,
    '2026-07-01 08:00:00'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM warranty_policy wp WHERE wp.id = 10007);

INSERT INTO warranty_policy (
    id, name, duration_days, description, target_type, target_id,
    status, is_deleted, created_by, created_date, last_modified_by, last_modified_date
)
SELECT
    10008,
    'Bảo hành Thiết bị mạng chính hãng 24 tháng',
    730,
    'Áp dụng bảo hành chính hãng 24 tháng cho Router Wi-Fi, Switch, Card mạng và thiết bị kết nối mạng.',
    0,
    10033,
    1,
    0,
    10002,
    '2026-07-01 08:00:00',
    10002,
    '2026-07-01 08:00:00'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM warranty_policy wp WHERE wp.id = 10008);

INSERT INTO warranty_policy (
    id, name, duration_days, description, target_type, target_id,
    status, is_deleted, created_by, created_date, last_modified_by, last_modified_date
)
SELECT
    10009,
    'Bảo hành Thiết bị văn phòng chính hãng 12 tháng',
    365,
    'Áp dụng bảo hành chính hãng 12 tháng cho Máy in, Máy chiếu, Camera và Máy tính bảng.',
    0,
    10034,
    1,
    0,
    10002,
    '2026-07-01 08:00:00',
    10002,
    '2026-07-01 08:00:00'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM warranty_policy wp WHERE wp.id = 10009);

-- 2. Dữ liệu mẫu kiểm thử trực tiếp trạng thái EXPIRED (hết hạn bảo hành) và NO_WARRANTY (không có bảo hành kích hoạt)
--    Serial mẫu:
--      - SN-KB-0320-EXP01  : Bàn phím cơ Machenike KG98 (BH 12 tháng từ 2025-06-15 -> hết hạn 2026-06-15 => EXPIRED)
--      - SN-MOU-0340-EXP02 : Chuột không dây ATK U2 Ultra (BH 12 tháng từ 2025-06-15 -> hết hạn 2026-06-15 => EXPIRED)
--      - SN-WIN11-2606-001 : Windows Pro 11 64Bit DVD (Phần mềm bản quyền danh mục 10035, đã bán nhưng không có bảo hành => NO_WARRANTY)

INSERT INTO product_serials (
    id, product_id, receipt_item_id, serial_number, status, is_terminated,
    created_by, created_date, last_modified_by, last_modified_date
) VALUES
    (35001, 1959, NULL, 'SN-KB-0320-EXP01', 8, 0, 10003, '2025-06-01 09:00:00', 10005, '2025-06-15 10:00:00'),
    (35002, 2117, NULL, 'SN-MOU-0340-EXP02', 8, 0, 10003, '2025-06-01 09:00:00', 10005, '2025-06-15 10:00:00'),
    (35003, 2606, NULL, 'SN-WIN11-2606-001', 8, 0, 10003, '2026-11-01 09:00:00', 10005, '2026-11-20 15:00:00');

INSERT INTO orders (
    id, code, user_id, type, total_amount, discount_amount, final_amount,
    status, address, created_by, created_date, last_modified_by, last_modified_date
) VALUES
    (35001, 'DH-2025-0001', 10011, 0, 2340000, 0, 2340000, 4, '12 Xuân Thủy, Cầu Giấy, Hà Nội', 10005, '2025-06-15 09:30:00', 10005, '2025-06-15 10:00:00'),
    (35002, 'DH-2026-0901', 10011, 0, 3990000, 0, 3990000, 4, '12 Xuân Thủy, Cầu Giấy, Hà Nội', 10005, '2026-11-20 14:30:00', 10005, '2026-11-20 15:00:00');

INSERT INTO order_items (
    id, order_id, product_id, quantity, unit_price, discount_amount, subtotal,
    created_date, last_modified_date
) VALUES
    (35001, 35001, 1959, 1, 1350000, 0, 1350000, '2025-06-15 09:30:00', '2025-06-15 10:00:00'),
    (35002, 35001, 2117, 1, 990000, 0, 990000, '2025-06-15 09:30:00', '2025-06-15 10:00:00'),
    (35003, 35002, 2606, 1, 3990000, 0, 3990000, '2026-11-20 14:30:00', '2026-11-20 15:00:00');

INSERT INTO order_item_serial (id, order_item_id, product_serial_id, created_date) VALUES
    (35001, 35001, 35001, '2025-06-15 10:00:00'),
    (35002, 35002, 35002, '2025-06-15 10:00:00'),
    (35003, 35003, 35003, '2026-11-20 15:00:00');

INSERT INTO invoices (
    id, code, order_id, warranty_request_id, invoice_date,
    total_amount, discount_amount, tax_amount, amount, status,
    created_by, created_date, last_modified_by, last_modified_date
) VALUES
    (35001, 'HD-20250615-35001', 35001, NULL, '2025-06-15 10:00:00', 2340000, 0, 0, 2340000, 2, 10005, '2025-06-15 10:00:00', 10005, '2025-06-15 10:00:00'),
    (35002, 'HD-20261120-35002', 35002, NULL, '2026-11-20 15:00:00', 3990000, 0, 0, 3990000, 2, 10005, '2026-11-20 15:00:00', 10005, '2026-11-20 15:00:00');

INSERT INTO payment (
    id, order_id, payment_method_id, amount, transaction_code, status, paid_at,
    created_date, last_modified_date
) VALUES
    (35001, 35001, 10001, 2340000, 'COD-DH-2025-0001', 1, '2025-06-15 10:00:00', '2025-06-15 10:00:00', '2025-06-15 10:00:00'),
    (35002, 35002, 10001, 3990000, 'COD-DH-2026-0901', 1, '2026-11-20 15:00:00', '2026-11-20 15:00:00', '2026-11-20 15:00:00');

-- 3. Kích hoạt bảo hành tự động cho toàn bộ sản phẩm đã bán trong các đơn hàng COMPLETED (status = 4) còn thiếu
--    Bao gồm cả các serial thuộc đơn hàng V3 (30001..30111) và đơn lịch sử 35001 (hết hạn năm 2026),
--    khớp chính sách theo sản phẩm / thương hiệu / phân cấp danh mục 3 tầng (cha - con - cháu),
--    đồng thời tự động bỏ qua các sản phẩm không thuộc diện áp dụng bảo hành (như danh mục 10035 - Phần mềm bản quyền).
INSERT INTO warranty (
    order_item_serial_id,
    warranty_policy_id,
    start_date,
    end_date,
    status,
    note,
    created_by,
    created_date,
    last_modified_by,
    last_modified_date
)
SELECT DISTINCT
    ois.id AS order_item_serial_id,
    wp.id AS warranty_policy_id,
    COALESCE(o.last_modified_date, o.created_date) AS start_date,
    DATE_ADD(COALESCE(o.last_modified_date, o.created_date), INTERVAL wp.duration_days DAY) AS end_date,
    1 AS status,
    'Bảo hành điện tử kích hoạt tự động theo đơn hàng hoàn tất.' AS note,
    COALESCE(o.last_modified_by, o.created_by, 10005) AS created_by,
    COALESCE(o.last_modified_date, o.created_date) AS created_date,
    COALESCE(o.last_modified_by, o.created_by, 10005) AS last_modified_by,
    COALESCE(o.last_modified_date, o.created_date) AS last_modified_date
FROM order_item_serial ois
JOIN order_items oi ON oi.id = ois.order_item_id
JOIN orders o ON o.id = oi.order_id
JOIN products p ON p.id = oi.product_id
JOIN warranty_policy wp ON wp.is_deleted = 0
    AND wp.status = 1
    AND (
        wp.target_type IS NULL
        OR (
            wp.target_type = 0
            AND EXISTS (
                SELECT 1
                FROM category_products cp
                JOIN categories c ON c.id = cp.category_id AND c.is_deleted = 0
                LEFT JOIN categories pc ON pc.id = c.parent_id AND pc.is_deleted = 0
                WHERE cp.product_id = p.id
                  AND (c.id = wp.target_id OR c.parent_id = wp.target_id OR pc.parent_id = wp.target_id)
            )
        )
        OR (wp.target_type = 1 AND wp.target_id = p.id)
        OR (wp.target_type = 2 AND wp.target_id = p.brand_id)
    )
WHERE o.status = 4
  AND NOT EXISTS (
      SELECT 1
      FROM warranty w
      WHERE w.order_item_serial_id = ois.id
        AND w.warranty_policy_id = wp.id
  );
