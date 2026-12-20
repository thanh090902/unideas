package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.UrgencyQueueItemResponse;

import java.util.List;
import java.util.UUID;

public interface UrgencyService {

    List<UrgencyQueueItemResponse> listQueue(boolean onlyPending);

    UrgencyQueueItemResponse acknowledge(UUID escalationUuid);
}
