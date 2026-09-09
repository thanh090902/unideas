-- Chong gian lan tua video: can moc thoi gian lan bao cao gan nhat de gioi han
-- watched_seconds duoc phep tang bao nhieu giua 2 lan goi (xem CourseVideoServiceImpl.recordProgress).
ALTER TABLE video_progress ADD COLUMN last_reported_at TIMESTAMP;
