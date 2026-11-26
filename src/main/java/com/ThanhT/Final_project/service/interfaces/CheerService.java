package com.ThanhT.Final_project.service.interfaces;

import java.util.UUID;

public interface CheerService {

    // Giang vien (chu khoa hoc) hoac ADMIN co vu toan bo hoc vien da enroll trong khoa hoc nay -
    // bao in-app ngay + xep hang gui mail qua MQ (xem CheerServiceImpl).
    void cheer(UUID courseUuid);
}
