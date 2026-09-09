-- Cho phep upload anh bia khoa hoc tu may tinh qua S3 presigned URL (giong pattern video) thay vi
-- go tay 1 URL anh. Giu nguyen cot thumbnail_url cu (gia tri URL tho, neu co tu truoc) de tuong
-- thich nguoc - khi thumbnail_key co gia tri, backend uu tien presign GET tu key nay thay vi dung
-- thumbnail_url tho (xem CourseServiceImpl.resolveThumbnailUrl).
ALTER TABLE courses ADD COLUMN thumbnail_key VARCHAR(500);
