-- ==============================================================================
-- Mô tả hạng thành viên theo đúng quyền lợi hệ thống đang có.
-- Seed V2 hứa "tích điểm thưởng", "bắp nước sinh nhật", "phòng chờ VIP", "vé miễn phí"
-- nhưng hệ thống không có điểm thưởng hay các quyền lợi đó. Hạng chỉ dựa trên chi tiêu
-- trong năm và quyết định được dùng mã ưu đãi nào (mã theo hạng áp dụng cho hạng đó trở lên).
-- Mô tả hiển thị ở cột "Quyền lợi", cạnh cột chi tiêu tối thiểu, nên không lặp lại mức chi tiêu.
-- ==============================================================================
UPDATE membership_tiers
SET description = 'Hạng mặc định khi đăng ký tài khoản. Dùng được các mã ưu đãi dành cho mọi khách hàng và cho thành viên.',
    updated_at = NOW()
WHERE code = 'MEMBER';

UPDATE membership_tiers
SET description = 'Dùng thêm được các mã ưu đãi dành cho hạng Bạc trở lên.',
    updated_at = NOW()
WHERE code = 'SILVER';

UPDATE membership_tiers
SET description = 'Dùng thêm được các mã ưu đãi dành cho hạng Vàng trở lên.',
    updated_at = NOW()
WHERE code = 'GOLD';

UPDATE membership_tiers
SET description = 'Dùng được mọi mã ưu đãi theo hạng, kể cả mã dành riêng cho hạng Bạch Kim.',
    updated_at = NOW()
WHERE code = 'PLATINUM';
