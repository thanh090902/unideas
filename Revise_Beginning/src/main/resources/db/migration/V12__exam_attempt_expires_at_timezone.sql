-- Fix bug that: gio het han bai thi bi tinh sai khi backend (chay tren Render, mui gio UTC) va
-- trinh duyet (Viet Nam, UTC+7) khac mui gio nhau. Cot cu la TIMESTAMP (khong luu mui gio) - frontend
-- parse chuoi do bang new Date() se hieu nham la gio dia phuong cua may client thay vi UTC, khien
-- bai thi bi coi la het han ngay tu luc vua bat dau (nop bai tu dong sau vai giay).
--
-- Du lieu cu duoc ghi boi backend chay tren Render (UTC) nen gia tri so trong cot da dung la gio UTC,
-- chi thieu nhan mui gio - AT TIME ZONE 'UTC' o day chi gan lai dung nhan, khong doi gia tri thuc te.
ALTER TABLE exam_attempts
    ALTER COLUMN expires_at TYPE TIMESTAMPTZ USING expires_at AT TIME ZONE 'UTC';
