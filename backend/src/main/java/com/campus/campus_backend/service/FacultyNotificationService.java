package com.campus.campus_backend.service;

import com.campus.campus_backend.dto.notification.FacultyNotificationRequestDTO;
import com.campus.campus_backend.dto.notification.FacultyNotificationResponseDTO;
import com.campus.campus_backend.entity.Faculty;
import com.campus.campus_backend.entity.FacultyNotification;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.entity.SubmitProposal;
import com.campus.campus_backend.repository.FacultyNotificationRepository;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FacultyNotificationService {

    private static final String SCOPE_STUDENT = "STUDENT";
    private static final String SCOPE_ALL_ASSIGNED = "ALL_ASSIGNED";

    private final FacultyNotificationRepository repository;
    private final StudentRepository studentRepository;
    private final SubmitProposalRepository submitProposalRepository;
    private final FacultyAuthorizationService facultyAuthorizationService;

    public FacultyNotificationService(
            FacultyNotificationRepository repository,
            StudentRepository studentRepository,
            SubmitProposalRepository submitProposalRepository,
            FacultyAuthorizationService facultyAuthorizationService
    ) {
        this.repository = repository;
        this.studentRepository = studentRepository;
        this.submitProposalRepository = submitProposalRepository;
        this.facultyAuthorizationService = facultyAuthorizationService;
    }

    /**
     * Faculty sends notification to a specific assigned student or to all students assigned to that faculty.
     */
    public FacultyNotificationResponseDTO createNotification(
            FacultyNotificationRequestDTO request,
            Long facultyIdParam,
            String facultyNameParam
    ) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notification request is required.");
        }
        if (request.getTitle() == null || request.getTitle().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notification title is required.");
        }
        if (request.getMessage() == null || request.getMessage().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notification message is required.");
        }

        Long fId = facultyIdParam != null ? facultyIdParam : request.getFacultyId();
        String fName = (facultyNameParam != null && !facultyNameParam.trim().isEmpty())
                ? facultyNameParam.trim()
                : (request.getFacultyName() != null ? request.getFacultyName().trim() : null);

        if (fId == null && (fName == null || fName.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Faculty authentication is required to send notifications.");
        }

        Faculty faculty = facultyAuthorizationService.resolveFaculty(fId, fName);
        String senderName = faculty != null ? faculty.getFacultyName() : (fName != null ? fName : "Faculty Guide");
        Long actualFacultyId = faculty != null ? faculty.getFacultyId() : fId;
        String resolvedType = request.getType() != null && !request.getType().trim().isEmpty()
                ? request.getType().trim().toUpperCase()
                : "GENERAL";
        LocalDateTime now = LocalDateTime.now();

        boolean isAllAssignedTarget = request.getStudentId() == null
                || SCOPE_ALL_ASSIGNED.equalsIgnoreCase(request.getTargetScope());

        if (isAllAssignedTarget) {
            Set<Integer> assignedStudentIds = facultyAuthorizationService.getAssignedStudentIds(actualFacultyId, senderName);
            if (assignedStudentIds == null || assignedStudentIds.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "No students are currently assigned to you. Notifications can only be sent to your assigned students."
                );
            }

            String batchId = UUID.randomUUID().toString();
            List<Integer> sortedIds = assignedStudentIds.stream()
                    .filter(id -> id != null)
                    .sorted()
                    .collect(Collectors.toList());

            List<FacultyNotification> batchNotifications = new ArrayList<>(sortedIds.size());
            for (Integer assignedId : sortedIds) {
                FacultyNotification notification = new FacultyNotification();
                notification.setTitle(request.getTitle().trim());
                notification.setMessage(request.getMessage().trim());
                notification.setStudentId(assignedId);
                notification.setFacultyId(actualFacultyId);
                notification.setSenderName(senderName);
                notification.setType(resolvedType);
                notification.setIsRead(false);
                notification.setCreatedAt(now);
                notification.setBatchId(batchId);
                notification.setTargetScope(SCOPE_ALL_ASSIGNED);
                batchNotifications.add(notification);
            }

            List<FacultyNotification> savedBatch = repository.saveAll(batchNotifications);
            FacultyNotification representative = savedBatch.isEmpty() ? batchNotifications.get(0) : savedBatch.get(0);
            return convertBroadcastSummaryToResponse(representative, savedBatch.size());
        }

        // Single target student: strictly require the student to be assigned to this faculty
        Integer studentId = request.getStudentId();
        facultyAuthorizationService.validateFacultyAccessToStudent(studentId, actualFacultyId, senderName);

        FacultyNotification notification = new FacultyNotification();
        notification.setTitle(request.getTitle().trim());
        notification.setMessage(request.getMessage().trim());
        notification.setStudentId(studentId);
        notification.setFacultyId(actualFacultyId);
        notification.setSenderName(senderName);
        notification.setType(resolvedType);
        notification.setIsRead(false);
        notification.setCreatedAt(now);
        notification.setTargetScope(SCOPE_STUDENT);

        FacultyNotification saved = repository.save(notification);
        return convertToResponse(saved);
    }

    /**
     * Get dynamic notifications for a student (direct + group lead non-broadcast + scoped legacy broadcast).
     */
    public List<FacultyNotificationResponseDTO> getNotificationsForStudent(Integer studentId) {
        List<FacultyNotification> notifications = getScopedNotificationsForStudent(studentId);
        return notifications.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get count of unread notifications for a student.
     */
    public long getUnreadCount(Integer studentId) {
        if (studentId == null) return 0;
        return getScopedNotificationsForStudent(studentId).stream()
                .filter(n -> !Boolean.TRUE.equals(n.getIsRead()))
                .count();
    }

    private List<FacultyNotification> getScopedNotificationsForStudent(Integer studentId) {
        if (studentId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student ID is required.");
        }

        List<FacultyNotification> notifications = new ArrayList<>();
        Set<Long> existingIds = new HashSet<>();
        Set<String> seenBatches = new HashSet<>();

        List<FacultyNotification> directNotifs = repository.findByStudentIdOrderByCreatedAtDesc(studentId);
        if (directNotifs != null) {
            for (FacultyNotification n : directNotifs) {
                if (n.getId() != null && !existingIds.add(n.getId())) {
                    continue;
                }
                if (n.getBatchId() != null) {
                    seenBatches.add(n.getBatchId());
                }
                notifications.add(n);
            }
        }

        // Support legacy studentId == null broadcasts ONLY if the student is assigned to the sender faculty
        List<FacultyNotification> legacyBroadcasts = repository.findByStudentIdIsNullOrderByCreatedAtDesc();
        if (legacyBroadcasts != null) {
            for (FacultyNotification n : legacyBroadcasts) {
                boolean hasSender = n.getFacultyId() != null
                        || (n.getSenderName() != null && !n.getSenderName().trim().isEmpty());
                if (hasSender && facultyAuthorizationService.isStudentAssignedToFaculty(
                        studentId, n.getFacultyId(), n.getSenderName())) {
                    if (n.getId() == null || existingIds.add(n.getId())) {
                        notifications.add(n);
                    }
                }
            }
        }

        // Check if student is member 2 or member 3 in a group proposal, so they also receive direct lead notifications
        Student student = studentRepository.findById(studentId).orElse(null);
        if (student != null && student.getEnrollmentNo() != null && !student.getEnrollmentNo().trim().isEmpty()) {
            String enroll = student.getEnrollmentNo().trim();
            SubmitProposal proposal = submitProposalRepository.findFirstByMember2EnrollmentOrderByProposalIdDesc(enroll)
                    .orElseGet(() -> submitProposalRepository.findFirstByMember3EnrollmentOrderByProposalIdDesc(enroll).orElse(null));

            if (proposal != null && proposal.getStudent() != null && !proposal.getStudent().getId().equals(studentId)) {
                List<FacultyNotification> leadNotifs = repository.findByStudentIdOrderByCreatedAtDesc(proposal.getStudent().getId());
                if (leadNotifs != null) {
                    for (FacultyNotification n : leadNotifs) {
                        // Skip fan-out ALL_ASSIGNED notifications since member 2/3 already receive their own copy
                        if (n.getBatchId() != null || SCOPE_ALL_ASSIGNED.equalsIgnoreCase(n.getTargetScope())) {
                            continue;
                        }
                        if (n.getId() == null || existingIds.add(n.getId())) {
                            notifications.add(n);
                        }
                    }
                }
            }
        }

        notifications.sort((a, b) -> {
            if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
            if (a.getCreatedAt() == null) return 1;
            if (b.getCreatedAt() == null) return -1;
            return b.getCreatedAt().compareTo(a.getCreatedAt());
        });

        return notifications;
    }

    /**
     * Mark a notification as read.
     */
    public FacultyNotificationResponseDTO markAsRead(Long notificationId, Integer studentId) {
        FacultyNotification notification = repository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));

        notification.setIsRead(true);
        FacultyNotification saved = repository.save(notification);
        return convertToResponse(saved);
    }

    /**
     * Get sent notifications for a faculty member, collapsing fan-out batches into a single entry.
     */
    public List<FacultyNotificationResponseDTO> getSentNotificationsForFaculty(Long facultyId, String facultyName) {
        Faculty faculty = facultyAuthorizationService.resolveFaculty(facultyId, facultyName);
        Long actualFacultyId = faculty != null ? faculty.getFacultyId() : facultyId;
        String resolvedName = faculty != null
                ? faculty.getFacultyName()
                : (facultyName != null && !facultyName.trim().isEmpty() ? facultyName.trim() : null);

        List<FacultyNotification> rawNotifications;
        if (actualFacultyId != null) {
            rawNotifications = repository.findByFacultyIdOrderByCreatedAtDesc(actualFacultyId);
        } else if (resolvedName != null) {
            rawNotifications = repository.findAll().stream()
                    .filter(n -> n.getSenderName() != null && n.getSenderName().equalsIgnoreCase(resolvedName))
                    .sorted(Comparator.comparing(FacultyNotification::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .collect(Collectors.toList());
        } else {
            return Collections.emptyList();
        }

        return groupFacultySentNotifications(rawNotifications);
    }

    private List<FacultyNotificationResponseDTO> groupFacultySentNotifications(List<FacultyNotification> rawNotifications) {
        if (rawNotifications == null || rawNotifications.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, Integer> batchCounts = new HashMap<>();
        for (FacultyNotification n : rawNotifications) {
            if (n.getBatchId() != null) {
                batchCounts.put(n.getBatchId(), batchCounts.getOrDefault(n.getBatchId(), 0) + 1);
            }
        }

        List<FacultyNotificationResponseDTO> result = new ArrayList<>();
        Set<String> emittedBatches = new HashSet<>();

        for (FacultyNotification n : rawNotifications) {
            if (n.getBatchId() != null) {
                if (emittedBatches.add(n.getBatchId())) {
                    int count = batchCounts.getOrDefault(n.getBatchId(), 1);
                    result.add(convertBroadcastSummaryToResponse(n, count));
                }
            } else if (n.getStudentId() == null) {
                result.add(convertBroadcastSummaryToResponse(n, null));
            } else {
                result.add(convertToResponse(n));
            }
        }

        return result;
    }

    /**
     * Fallback for legacy calls.
     */
    public List<FacultyNotificationResponseDTO> getAllNotifications() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(FacultyNotification::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    private FacultyNotificationResponseDTO convertBroadcastSummaryToResponse(
            FacultyNotification notification,
            Integer recipientCount
    ) {
        FacultyNotificationResponseDTO dto = buildBaseDto(notification);
        dto.setStudentId(null);
        dto.setTargetScope(SCOPE_ALL_ASSIGNED);
        dto.setRecipientCount(recipientCount);
        dto.setStudentName(recipientCount != null
                ? "All Assigned Students (" + recipientCount + ")"
                : "All Assigned Students");
        return dto;
    }

    private FacultyNotificationResponseDTO convertToResponse(FacultyNotification notification) {
        FacultyNotificationResponseDTO dto = buildBaseDto(notification);
        dto.setStudentId(notification.getStudentId());
        dto.setTargetScope(notification.getTargetScope() != null
                ? notification.getTargetScope()
                : (notification.getStudentId() == null ? SCOPE_ALL_ASSIGNED : SCOPE_STUDENT));

        String studentName = null;
        if (notification.getStudentId() != null) {
            Student s = studentRepository.findById(notification.getStudentId()).orElse(null);
            if (s != null) {
                studentName = s.getFullName();
            }
        }
        dto.setStudentName(studentName);
        return dto;
    }

    private FacultyNotificationResponseDTO buildBaseDto(FacultyNotification notification) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
        String formattedDate = notification.getCreatedAt() != null
                ? notification.getCreatedAt().format(formatter)
                : "Recent";

        FacultyNotificationResponseDTO dto = new FacultyNotificationResponseDTO();
        dto.setId(notification.getId());
        dto.setFacultyId(notification.getFacultyId());
        dto.setSenderName(notification.getSenderName() != null ? notification.getSenderName() : "Faculty Guide");
        dto.setTitle(notification.getTitle());
        dto.setMessage(notification.getMessage());
        dto.setType(notification.getType() != null ? notification.getType() : "GENERAL");
        dto.setIsRead(notification.getIsRead());
        dto.setDate(formattedDate);
        dto.setCreatedAt(notification.getCreatedAt());
        return dto;
    }
}