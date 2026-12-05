-- ==============================================================================
-- Mô tả mã CGVPLATINUM theo đúng điều kiện hệ thống kiểm tra.
-- Seed V2 ghi "khi đặt vé IMAX hoặc Gold Class", nhưng hệ thống không có phòng Gold Class
-- và mã không bị giới hạn theo định dạng phòng chiếu: PromotionGrpcServiceImpl chỉ kiểm tra
-- hạng thành viên (Bạch Kim) và giá trị đơn tối thiểu (250,000 VND).
-- ==============================================================================
UPDATE promotions
SET description = 'Giảm 100,000 VND cho đơn hàng từ 250,000 VND, dành riêng cho thành viên hạng Bạch Kim',
    updated_at = NOW()
WHERE code = 'CGVPLATINUM'
  AND description = 'Giảm 100,000 VND khi đặt vé IMAX hoặc Gold Class cho khách hàng Platinum';
