-- Cho phep giang vien tat "bat buoc xem het + khong tua" theo tung khoa hoc (mac dinh BAT, giu dung
-- muc do nghiem ngat hien tai cho cac khoa cu). Khi tat: khong khoa video theo quiz, khong gioi han
-- toc do xem o CourseVideoServiceImpl, quiz khong yeu cau xem xong moi duoc nop bai.
ALTER TABLE courses ADD COLUMN strict_progress_enabled BOOLEAN NOT NULL DEFAULT TRUE;
