package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.EnrollmentResponse;

import java.util.List;
import java.util.UUID;

public interface EnrollmentService {

    EnrollmentResponse enrollFree(UUID courseUuid);

    List<EnrollmentResponse> myEnrollments();
}
