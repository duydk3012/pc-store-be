-- ============================================================================
-- V7: Bổ sung luồng Đổi mới 1:1 Bảo hành (SOLD -> DEFECTIVE)
-- ============================================================================

ALTER TABLE warranty_request
    ADD COLUMN fault_type VARCHAR(30) NULL
        COMMENT 'Loại lỗi giám định: MANUFACTURER, USER, OTHER' AFTER inspection_notes,
    ADD COLUMN resolution_type VARCHAR(30) NOT NULL DEFAULT 'REPAIR'
        COMMENT 'Phương án xử lý: REPAIR, PART_REPLACEMENT, EXCHANGE_1_1' AFTER fault_type,
    ADD COLUMN defective_serial_id BIGINT NULL
        COMMENT 'ID serial gốc bị thu hồi chuyển DEFECTIVE khi đổi 1:1' AFTER total_cost,
    ADD COLUMN replacement_serial_id BIGINT NULL
        COMMENT 'ID serial mới từ kho cấp cho khách khi đổi 1:1' AFTER defective_serial_id,
    ADD COLUMN exchanged_at DATETIME(6) NULL
        COMMENT 'Thời điểm hoàn tất đổi mới 1:1' AFTER replacement_serial_id;

ALTER TABLE warranty_request
    ADD CONSTRAINT fk_wr_defective_serial
        FOREIGN KEY (defective_serial_id) REFERENCES product_serials (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_wr_replacement_serial
        FOREIGN KEY (replacement_serial_id) REFERENCES product_serials (id) ON DELETE SET NULL;

CREATE INDEX idx_wr_fault_type ON warranty_request (fault_type);
CREATE INDEX idx_wr_resolution_type ON warranty_request (resolution_type);
CREATE INDEX idx_wr_defective_serial ON warranty_request (defective_serial_id);
CREATE INDEX idx_wr_replacement_serial ON warranty_request (replacement_serial_id);

-- Backfill mặc định fault_type = MANUFACTURER cho các phiếu bảo hành demo đã/đang xử lý từ seed trước
UPDATE warranty_request
SET fault_type = 'MANUFACTURER'
WHERE status IN (1, 3)
  AND fault_type IS NULL;
