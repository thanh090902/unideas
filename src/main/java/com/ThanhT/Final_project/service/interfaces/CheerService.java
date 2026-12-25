package com.ThanhT.Final_project.service.interfaces;

import java.util.UUID;

public interface CheerService {

    // The instructor (course owner) or an ADMIN cheers on all students enrolled in this course -
    // sends an in-app notification immediately + queues an email via MQ (see CheerServiceImpl).
    void cheer(UUID courseUuid);
}
