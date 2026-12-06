-- ============================================================================
-- V5: Hỗ trợ xuất hóa đơn (invoices) cho cả Đơn hàng (order_id) và Phiếu bảo hành (warranty_request_id)
-- ============================================================================

ALTER TABLE invoices DROP FOREIGN KEY fk_invoices_order;

ALTER TABLE invoices
    MODIFY COLUMN order_id BIGINT NULL,
    ADD COLUMN warranty_request_id BIGINT NULL AFTER order_id,
    ADD CONSTRAINT fk_invoices_order FOREIGN KEY (order_id) REFERENCES orders (id),
    ADD CONSTRAINT fk_invoices_warranty_request FOREIGN KEY (warranty_request_id) REFERENCES warranty_request (id),
    ADD CONSTRAINT chk_invoices_source CHECK (
        (order_id IS NOT NULL AND warranty_request_id IS NULL)
        OR (order_id IS NULL AND warranty_request_id IS NOT NULL)
    );

CREATE INDEX idx_invoices_warranty_request ON invoices (warranty_request_id);

-- Backfill hóa đơn (kể cả phiếu 0đ) cho các phiếu bảo hành đã COMPLETED nhưng chưa có hóa đơn
INSERT INTO invoices (
    code,
    order_id,
    warranty_request_id,
    invoice_date,
    total_amount,
    discount_amount,
    tax_amount,
    amount,
    status,
    created_by,
    created_date,
    last_modified_by,
    last_modified_date
)
SELECT
    CONCAT('HD-', DATE_FORMAT(COALESCE(wr.completed_at, wr.last_modified_date, wr.created_date), '%Y%m%d'), '-WR', LPAD(wr.id, 6, '0')),
    NULL,
    wr.id,
    COALESCE(wr.completed_at, wr.last_modified_date, wr.created_date),
    COALESCE(wp_agg.gross_amount, wr.total_cost, 0),
    GREATEST(0, COALESCE(wp_agg.gross_amount, wr.total_cost, 0) - COALESCE(wr.total_cost, 0)),
    0,
    COALESCE(wr.total_cost, 0),
    2,
    wr.last_modified_by,
    COALESCE(wr.completed_at, wr.last_modified_date, wr.created_date),
    wr.last_modified_by,
    COALESCE(wr.completed_at, wr.last_modified_date, wr.created_date)
FROM warranty_request wr
LEFT JOIN (
    SELECT
        wp.warranty_request_id,
        SUM(
            CASE
                WHEN wp.type = 1 THEN wp.unit_cost * wp.quantity
                ELSE GREATEST(wp.original_price, wp.unit_cost) * wp.quantity
            END
        ) AS gross_amount
    FROM warranty_parts wp
    WHERE wp.status NOT IN (3, 4)
    GROUP BY wp.warranty_request_id
) wp_agg ON wp_agg.warranty_request_id = wr.id
WHERE wr.status = 3
  AND NOT EXISTS (
      SELECT 1 FROM invoices i WHERE i.warranty_request_id = wr.id AND i.status <> 1
  );
