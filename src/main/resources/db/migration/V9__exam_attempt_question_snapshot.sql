-- Doi thiet ke exam_attempt_questions: chup han noi dung cau hoi (da xao tron dap an, da tinh san
-- vi tri dap an dung trong thu tu xao tron do) ngay luc bat dau lam bai, thay vi chi giu FK toi
-- ngan hang cau hoi (exam_question_bank) con SONG. Ly do doi: FK song khien (1) giang vien sua/xoa
-- cau hoi sau khi da co nguoi lam se vo rang buoc khoa ngoai, hoac te hon la (2) lam sai lech diem
-- cua bai DA NOP truoc do theo noi dung MOI thay vi noi dung luc lam bai. Chup han giai quyet ca 2,
-- dong thoi cho phep giang vien sua/thay de bat cu luc nao ma khong anh huong lich su cham diem.
ALTER TABLE exam_attempt_questions DROP COLUMN question_id;
ALTER TABLE exam_attempt_questions DROP COLUMN shuffled_option_order;

ALTER TABLE exam_attempt_questions ADD COLUMN question_text TEXT NOT NULL DEFAULT '';
ALTER TABLE exam_attempt_questions ADD COLUMN options JSONB NOT NULL DEFAULT '[]'::jsonb;
-- Vi tri (trong "options" DA XAO TRON o tren) la dap an dung cho luot lam nay - so sanh truc tiep
-- voi selected_option_index, khong can quy doi qua thu tu goc nua.
ALTER TABLE exam_attempt_questions ADD COLUMN correct_option_index INT NOT NULL DEFAULT 0;

ALTER TABLE exam_attempt_questions ALTER COLUMN question_text DROP DEFAULT;
ALTER TABLE exam_attempt_questions ALTER COLUMN options DROP DEFAULT;
ALTER TABLE exam_attempt_questions ALTER COLUMN correct_option_index DROP DEFAULT;
