package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.NotificationDto;
import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.exception.UnauthorizedAccessException;
import com.bnmit.cafe.model.Notification;
import com.bnmit.cafe.model.UserAccount;
import com.bnmit.cafe.model.enums.NotificationType;
import com.bnmit.cafe.model.enums.Role;
import com.bnmit.cafe.repository.NotificationRepository;
import com.bnmit.cafe.repository.UserAccountRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserAccountRepository userAccountRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(NotificationRepository notificationRepository,
                               UserAccountRepository userAccountRepository,
                               SimpMessagingTemplate messagingTemplate) {
        this.notificationRepository = notificationRepository;
        this.userAccountRepository = userAccountRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public NotificationDto notifyUser(UserAccount user, String title, String message,
                                      NotificationType type, Long relatedOrderId) {
        Notification notification = notificationRepository.save(
                new Notification(user, title, message, type, relatedOrderId)
        );
        NotificationDto dto = toDto(notification);
        try {
            messagingTemplate.convertAndSend("/topic/notifications/" + user.getId(), dto);
        } catch (Exception ignored) {
            // Live socket push is best-effort; DB persistence guarantees delivery
        }
        return dto;
    }

    @Transactional
    public void notifyStaffAndAdmins(String title, String message, NotificationType type, Long relatedOrderId) {
        List<UserAccount> staff = userAccountRepository.findByRoleOrderByFullNameAsc(Role.STAFF);
        List<UserAccount> admins = userAccountRepository.findByRoleOrderByFullNameAsc(Role.ADMIN);
        for (UserAccount u : staff) {
            notifyUser(u, title, message, type, relatedOrderId);
        }
        for (UserAccount u : admins) {
            notifyUser(u, title, message, type, relatedOrderId);
        }
    }

    public void broadcastStaffOrderUpdate(Object payload) {
        try {
            messagingTemplate.convertAndSend("/topic/staff/orders", payload);
            messagingTemplate.convertAndSend("/topic/admin/stats", Map.of("event", "ORDERS_CHANGED"));
        } catch (Exception ignored) {
        }
    }

    public void broadcastStudentOrderUpdate(Long studentId, Object payload) {
        try {
            messagingTemplate.convertAndSend("/topic/orders/" + studentId, payload);
        } catch (Exception ignored) {
        }
    }

    public void broadcastMenuAvailabilityChange(Object payload) {
        try {
            messagingTemplate.convertAndSend("/topic/menu/availability", payload);
        } catch (Exception ignored) {
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> getForUser(Long userId) {
        return notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationDto markRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.getUser().getId().equals(userId)) {
            throw new UnauthorizedAccessException("Cannot modify another user's notification.");
        }
        notification.setRead(true);
        return toDto(notificationRepository.save(notification));
    }

    @Transactional
    public int markAllRead(Long userId) {
        List<Notification> unread = notificationRepository.findByUserIdAndReadFalse(userId);
        for (Notification n : unread) {
            n.setRead(true);
        }
        notificationRepository.saveAll(unread);
        return unread.size();
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(
                n.getNotificationId(),
                n.getTitle(),
                n.getMessage(),
                n.getType(),
                n.getRelatedOrderId(),
                n.isRead(),
                n.getCreatedAt().format(CafeClockService.DATE_TIME_FMT)
        );
    }
}
