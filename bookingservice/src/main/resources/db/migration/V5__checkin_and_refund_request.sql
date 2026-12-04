-- Lưu thời điểm/người soát vé (để báo khi quét lại vé đã dùng)
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS checked_in_at TIMESTAMPTZ;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS checked_in_by VARCHAR(100);

-- Yêu cầu hủy vé của khách cho vé đã thanh toán
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS refund_request_status VARCHAR(20);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS refund_requested_at TIMESTAMPTZ;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS refund_request_reason VARCHAR(500);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS refund_request_note VARCHAR(500);
ALTER TABLE bookings DROP CONSTRAINT IF EXISTS bookings_refund_request_status_check;
ALTER TABLE bookings ADD CONSTRAINT bookings_refund_request_status_check
    CHECK (refund_request_status IS NULL OR refund_request_status IN ('PENDING', 'APPROVED', 'REJECTED'));
CREATE INDEX IF NOT EXISTS idx_cgv_booking_refund_request_status ON bookings (refund_request_status);
