package com.bnmit.cafe.service;

import com.bnmit.cafe.dto.ApiDtos.CreateTicketRequest;
import com.bnmit.cafe.dto.ApiDtos.SupportMessageDto;
import com.bnmit.cafe.dto.ApiDtos.SupportTicketDto;
import com.bnmit.cafe.exception.ResourceNotFoundException;
import com.bnmit.cafe.exception.UnauthorizedAccessException;
import com.bnmit.cafe.model.*;
import com.bnmit.cafe.model.enums.NotificationType;
import com.bnmit.cafe.model.enums.Role;
import com.bnmit.cafe.model.enums.TicketStatus;
import com.bnmit.cafe.repository.CafeOrderRepository;
import com.bnmit.cafe.repository.SupportTicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class SupportService {

    private final SupportTicketRepository ticketRepository;
    private final CafeOrderRepository orderRepository;
    private final CafeClockService clockService;
    private final NotificationService notificationService;

    public SupportService(SupportTicketRepository ticketRepository,
                          CafeOrderRepository orderRepository,
                          CafeClockService clockService,
                          NotificationService notificationService) {
        this.ticketRepository = ticketRepository;
        this.orderRepository = orderRepository;
        this.clockService = clockService;
        this.notificationService = notificationService;
    }

    @Transactional
    public SupportTicketDto createTicket(Student student, CreateTicketRequest req) {
        CafeOrder order = null;
        if (req.getOrderId() != null) {
            order = orderRepository.findDetailedById(req.getOrderId())
                    .orElseThrow(() -> new ResourceNotFoundException("Related order not found."));
            if (!order.getStudent().getStudentId().equals(student.getStudentId())) {
                throw new UnauthorizedAccessException("Cannot link another student's order.");
            }
        }

        LocalDateTime now = clockService.now();
        SupportTicket ticket = new SupportTicket();
        ticket.setTicketCode("TKT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        ticket.setStudent(student);
        ticket.setOrder(order);
        ticket.setCategory(req.getCategory());
        ticket.setSubject(req.getSubject().trim());
        ticket.setDescription(req.getDescription().trim());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);

        ticket.getMessages().add(new SupportMessage(ticket, student.getUser(), req.getDescription().trim()));
        ticket = ticketRepository.save(ticket);

        notificationService.notifyStaffAndAdmins(
                "New Support Ticket • " + ticket.getTicketCode(),
                student.getUser().getFullName() + " reported: " + ticket.getSubject(),
                NotificationType.SUPPORT,
                order == null ? null : order.getOrderId()
        );
        return toDto(ticket);
    }

    @Transactional
    public SupportTicketDto addMessage(Long ticketId, UserAccount sender, Staff staffProfileOrNull, String message) {
        SupportTicket ticket = ticketRepository.findDetailedById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found."));

        if (sender.getRole() == Role.STUDENT && !ticket.getStudent().getUser().getId().equals(sender.getId())) {
            throw new UnauthorizedAccessException("You can only reply to your own tickets.");
        }

        ticket.getMessages().add(new SupportMessage(ticket, sender, message.trim()));
        ticket.setUpdatedAt(clockService.now());

        if (sender.getRole() == Role.STAFF || sender.getRole() == Role.ADMIN) {
            if (staffProfileOrNull != null && ticket.getAssignedStaff() == null) {
                ticket.setAssignedStaff(staffProfileOrNull);
            }
            if (ticket.getStatus() == TicketStatus.OPEN || ticket.getStatus() == TicketStatus.ASSIGNED) {
                ticket.setStatus(TicketStatus.IN_PROGRESS);
            }
            notificationService.notifyUser(
                    ticket.getStudent().getUser(),
                    "Support Reply • " + ticket.getTicketCode(),
                    sender.getFullName() + " replied to \"" + ticket.getSubject() + "\".",
                    NotificationType.SUPPORT,
                    ticket.getOrder() == null ? null : ticket.getOrder().getOrderId()
            );
        } else {
            notificationService.notifyStaffAndAdmins(
                    "Ticket Follow-up • " + ticket.getTicketCode(),
                    sender.getFullName() + " replied to \"" + ticket.getSubject() + "\".",
                    NotificationType.SUPPORT,
                    ticket.getOrder() == null ? null : ticket.getOrder().getOrderId()
            );
        }

        return toDto(ticketRepository.save(ticket));
    }

    @Transactional
    public SupportTicketDto updateStatus(Long ticketId, TicketStatus status, Staff staffProfileOrNull) {
        SupportTicket ticket = ticketRepository.findDetailedById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found."));
        ticket.setStatus(status);
        ticket.setUpdatedAt(clockService.now());
        if (staffProfileOrNull != null && ticket.getAssignedStaff() == null) {
            ticket.setAssignedStaff(staffProfileOrNull);
        }
        if (status == TicketStatus.RESOLVED || status == TicketStatus.CLOSED) {
            ticket.setResolvedAt(clockService.now());
        }
        ticket = ticketRepository.save(ticket);

        notificationService.notifyUser(
                ticket.getStudent().getUser(),
                "Ticket " + status.getLabel() + " • " + ticket.getTicketCode(),
                "Your ticket \"" + ticket.getSubject() + "\" is now marked " + status.getLabel() + ".",
                NotificationType.SUPPORT,
                ticket.getOrder() == null ? null : ticket.getOrder().getOrderId()
        );
        return toDto(ticket);
    }

    @Transactional(readOnly = true)
    public List<SupportTicketDto> getStudentTickets(Student student) {
        return ticketRepository.findDetailedByStudentId(student.getStudentId()).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<SupportTicketDto> getAllTickets() {
        return ticketRepository.findAllDetailed().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public long countOpenTickets() {
        return ticketRepository.findAll().stream()
                .filter(t -> t.getStatus() == TicketStatus.OPEN
                        || t.getStatus() == TicketStatus.ASSIGNED
                        || t.getStatus() == TicketStatus.IN_PROGRESS)
                .count();
    }

    private SupportTicketDto toDto(SupportTicket t) {
        List<SupportMessageDto> msgs = t.getMessages().stream()
                .map(m -> new SupportMessageDto(
                        m.getMessageId(),
                        m.getSenderName(),
                        m.getSenderRole(),
                        m.getMessage(),
                        m.getCreatedAt().format(CafeClockService.DATE_TIME_FMT)
                ))
                .toList();

        return new SupportTicketDto(
                t.getTicketId(),
                t.getTicketCode(),
                t.getStudent().getStudentId(),
                t.getStudent().getUser().getFullName(),
                t.getStudent().getUsn(),
                t.getOrder() == null ? null : t.getOrder().getOrderId(),
                t.getOrder() == null ? null : t.getOrder().getOrderCode(),
                t.getOrder() == null || t.getOrder().getToken() == null ? null : t.getOrder().getToken().getTokenNumber(),
                t.getCategory(),
                t.getCategory().getLabel(),
                t.getSubject(),
                t.getDescription(),
                t.getStatus(),
                t.getStatus().getLabel(),
                t.getAssignedStaff() == null ? "Unassigned" : t.getAssignedStaff().getUser().getFullName(),
                t.getCreatedAt().format(CafeClockService.DATE_TIME_FMT),
                t.getUpdatedAt().format(CafeClockService.DATE_TIME_FMT),
                msgs
        );
    }
}
