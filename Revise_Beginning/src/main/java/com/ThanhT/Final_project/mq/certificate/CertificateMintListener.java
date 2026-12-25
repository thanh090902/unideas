package com.ThanhT.Final_project.mq.certificate;

import com.ThanhT.Final_project.service.interfaces.CertificateService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CertificateMintListener {

    private final CertificateService certificateService;

    @RabbitListener(queues = CertificateMQConfig.QUEUE_MINT)
    public void onMintRequested(CertificateMintRequestedEvent event) {
        certificateService.handleMintRequested(event.getUserId(), event.getCourseId());
    }
}
