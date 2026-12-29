package com.iwms.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.iwms.repository.NotificationRepository;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.beans.factory.annotation.Value;
import java.util.Optional;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class NotificationService {
    private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);
    
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final NotificationRepository notificationRepository;
    private final Optional<JavaMailSender> mailSender;
    private final String notificationEmail;

    public NotificationService(NotificationRepository notificationRepository,
                               Optional<JavaMailSender> mailSender,
                               @Value("${app.notifications.email:}") String notificationEmail) {
        this.notificationRepository = notificationRepository;
        this.mailSender = mailSender;
        this.notificationEmail = notificationEmail;
    }

    public SseEmitter addEmitter() {
        // Set timeout to 30 minutes
        SseEmitter emitter = new SseEmitter(1800000L);
        emitters.add(emitter);

        emitter.onCompletion(() -> {
            logger.info("SSE connection completed. Removing emitter.");
            emitters.remove(emitter);
        });

        emitter.onTimeout(() -> {
            logger.info("SSE connection timed out. Removing emitter.");
            emitters.remove(emitter);
        });

        emitter.onError((e) -> {
            logger.info("SSE connection encountered error. Removing emitter.");
            emitters.remove(emitter);
        });

        // Send initial connection message
        try {
            emitter.send(SseEmitter.event()
                    .name("INIT")
                    .data("Connected to real-time notification stream."));
        } catch (IOException e) {
            emitters.remove(emitter);
        }

        return emitter;
    }

    public void broadcast(String eventName, String data) {
        logger.info("Broadcasting notification event: {} with data: {}", eventName, data);
        List<SseEmitter> deadEmitters = new CopyOnWriteArrayList<>();

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name(eventName)
                        .data(data));
            } catch (Exception e) {
                deadEmitters.add(emitter);
            }
        }

        if (!deadEmitters.isEmpty()) {
            emitters.removeAll(deadEmitters);
            logger.info("Cleaned up {} dead SSE emitters.", deadEmitters.size());
        }
    }

    public com.iwms.entity.NotificationRecord createLowStockAlert(com.iwms.entity.Inventory inventory) {
        var existing = notificationRepository.findByProductIdAndWarehouseIdAndResolvedFalse(
                inventory.getProduct().getId(), inventory.getWarehouse().getId());
        if (existing.isPresent()) return existing.get();
        com.iwms.entity.NotificationRecord record = com.iwms.entity.NotificationRecord.builder()
                .type("LOW_STOCK")
                .message("Low stock for " + inventory.getProduct().getName() + " at " +
                        inventory.getWarehouse().getName() + ": " + inventory.getQuantity() + " units remaining")
                .productId(inventory.getProduct().getId())
                .warehouseId(inventory.getWarehouse().getId())
                .read(false)
                .resolved(false)
                .build();
        com.iwms.entity.NotificationRecord saved = notificationRepository.save(record);
        sendEmailIfConfigured(saved.getMessage());
        return saved;
    }

    private void sendEmailIfConfigured(String message) {
        if (notificationEmail == null || notificationEmail.isBlank() || mailSender.isEmpty()) return;
        try {
            SimpleMailMessage email = new SimpleMailMessage();
            email.setTo(notificationEmail);
            email.setSubject("IWMS Low Stock Alert");
            email.setText(message);
            mailSender.get().send(email);
        } catch (Exception exception) {
            logger.warn("Could not send low-stock email: {}", exception.getMessage());
        }
    }

    public void resolveLowStockAlert(com.iwms.entity.Inventory inventory) {
        notificationRepository.findByProductIdAndWarehouseIdAndResolvedFalse(
                        inventory.getProduct().getId(), inventory.getWarehouse().getId())
                .ifPresent(record -> {
                    record.setResolved(true);
                    notificationRepository.save(record);
                });
    }

    public java.util.List<com.iwms.entity.NotificationRecord> getAll() {
        return notificationRepository.findAllByOrderByCreatedAtDesc();
    }

    public com.iwms.entity.NotificationRecord markRead(Long id) {
        com.iwms.entity.NotificationRecord record = notificationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found"));
        record.setRead(true);
        return notificationRepository.save(record);
    }
}
