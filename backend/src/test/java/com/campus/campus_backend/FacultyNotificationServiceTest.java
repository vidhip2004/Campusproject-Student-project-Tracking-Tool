package com.campus.campus_backend;

import com.campus.campus_backend.dto.notification.FacultyNotificationRequestDTO;
import com.campus.campus_backend.dto.notification.FacultyNotificationResponseDTO;
import com.campus.campus_backend.entity.Faculty;
import com.campus.campus_backend.entity.FacultyNotification;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.entity.SubmitProposal;
import com.campus.campus_backend.repository.FacultyNotificationRepository;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import com.campus.campus_backend.service.FacultyAuthorizationService;
import com.campus.campus_backend.service.FacultyNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class FacultyNotificationServiceTest {

    @Mock
    private FacultyNotificationRepository repository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private SubmitProposalRepository submitProposalRepository;

    @Mock
    private FacultyAuthorizationService facultyAuthorizationService;

    @InjectMocks
    private FacultyNotificationService service;

    private Faculty facultyA;

    @BeforeEach
    void setUp() {
        facultyA = new Faculty();
        facultyA.setFacultyId(1L);
        facultyA.setFacultyName("Dr. Alpha");
    }

    @Test
    void testSendToAllAssignedStudents_OnlyNotifiesFacultyAssignedStudents() {
        FacultyNotificationRequestDTO request = new FacultyNotificationRequestDTO();
        request.setTitle("Viva Schedule");
        request.setMessage("Viva is on Monday at 10 AM.");
        request.setType("VIVA");
        request.setStudentId(null);
        request.setTargetScope("ALL_ASSIGNED");

        when(facultyAuthorizationService.resolveFaculty(1L, "Dr. Alpha")).thenReturn(facultyA);
        when(facultyAuthorizationService.getAssignedStudentIds(1L, "Dr. Alpha")).thenReturn(Set.of(101, 102));
        when(repository.saveAll(anyList())).thenAnswer(invocation -> {
            List<FacultyNotification> list = invocation.getArgument(0);
            long idSeq = 10L;
            for (FacultyNotification n : list) {
                n.setId(idSeq++);
            }
            return list;
        });

        FacultyNotificationResponseDTO response = service.createNotification(request, 1L, "Dr. Alpha");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FacultyNotification>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository, times(1)).saveAll(captor.capture());
        List<FacultyNotification> saved = captor.getValue();

        assertEquals(2, saved.size());
        assertEquals(List.of(101, 102), saved.stream().map(FacultyNotification::getStudentId).toList());
        assertNotNull(saved.get(0).getBatchId());
        assertEquals(saved.get(0).getBatchId(), saved.get(1).getBatchId());
        assertEquals("ALL_ASSIGNED", saved.get(0).getTargetScope());

        assertNull(response.getStudentId());
        assertEquals("ALL_ASSIGNED", response.getTargetScope());
        assertEquals(2, response.getRecipientCount());
        assertEquals("All Assigned Students (2)", response.getStudentName());
    }

    @Test
    void testSendToAllAssignedStudents_WhenNoStudentsAssigned_ThrowsBadRequest() {
        FacultyNotificationRequestDTO request = new FacultyNotificationRequestDTO();
        request.setTitle("Announcement");
        request.setMessage("Hello students");
        request.setStudentId(null);

        when(facultyAuthorizationService.resolveFaculty(1L, "Dr. Alpha")).thenReturn(facultyA);
        when(facultyAuthorizationService.getAssignedStudentIds(1L, "Dr. Alpha")).thenReturn(Collections.emptySet());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.createNotification(request, 1L, "Dr. Alpha")
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(repository, never()).saveAll(anyList());
        verify(repository, never()).save(any());
    }

    @Test
    void testSendToSpecificUnassignedStudent_ThrowsForbidden() {
        FacultyNotificationRequestDTO request = new FacultyNotificationRequestDTO();
        request.setTitle("Reminder");
        request.setMessage("Submit report");
        request.setStudentId(999);

        when(facultyAuthorizationService.resolveFaculty(1L, "Dr. Alpha")).thenReturn(facultyA);
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Student is not assigned to you."))
                .when(facultyAuthorizationService).validateFacultyAccessToStudent(999, 1L, "Dr. Alpha");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                service.createNotification(request, 1L, "Dr. Alpha")
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void testSendToSpecificAssignedStudent_Success() {
        FacultyNotificationRequestDTO request = new FacultyNotificationRequestDTO();
        request.setTitle("Feedback");
        request.setMessage("Please update diagram.");
        request.setType("FEEDBACK");
        request.setStudentId(101);

        Student student = new Student();
        student.setId(101);
        student.setFullName("Aarav Shah");

        when(facultyAuthorizationService.resolveFaculty(1L, "Dr. Alpha")).thenReturn(facultyA);
        doNothing().when(facultyAuthorizationService).validateFacultyAccessToStudent(101, 1L, "Dr. Alpha");
        when(repository.save(any(FacultyNotification.class))).thenAnswer(invocation -> {
            FacultyNotification n = invocation.getArgument(0);
            n.setId(55L);
            return n;
        });
        when(studentRepository.findById(101)).thenReturn(Optional.of(student));

        FacultyNotificationResponseDTO response = service.createNotification(request, 1L, "Dr. Alpha");

        assertEquals(55L, response.getId());
        assertEquals(101, response.getStudentId());
        assertEquals("Aarav Shah", response.getStudentName());
        assertEquals("STUDENT", response.getTargetScope());
    }

    @Test
    void testGetNotificationsForStudent_ExcludesOtherFacultyLegacyBroadcastAndAvoidsBatchDuplicates() {
        Student member2 = new Student();
        member2.setId(102);
        member2.setEnrollmentNo("EN102");

        Student lead = new Student();
        lead.setId(101);

        SubmitProposal proposal = new SubmitProposal();
        proposal.setStudent(lead);
        proposal.setMember2Enrollment("EN102");

        FacultyNotification directAllAssigned = new FacultyNotification();
        directAllAssigned.setId(1L);
        directAllAssigned.setStudentId(102);
        directAllAssigned.setFacultyId(1L);
        directAllAssigned.setBatchId("batch-1");
        directAllAssigned.setTargetScope("ALL_ASSIGNED");
        directAllAssigned.setTitle("Team Viva");
        directAllAssigned.setMessage("Join at 10 AM");
        directAllAssigned.setIsRead(false);
        directAllAssigned.setCreatedAt(LocalDateTime.of(2026, 12, 3, 10, 0));

        FacultyNotification leadAllAssignedCopy = new FacultyNotification();
        leadAllAssignedCopy.setId(2L);
        leadAllAssignedCopy.setStudentId(101);
        leadAllAssignedCopy.setFacultyId(1L);
        leadAllAssignedCopy.setBatchId("batch-1");
        leadAllAssignedCopy.setTargetScope("ALL_ASSIGNED");
        leadAllAssignedCopy.setTitle("Team Viva");
        leadAllAssignedCopy.setMessage("Join at 10 AM");
        leadAllAssignedCopy.setCreatedAt(LocalDateTime.of(2026, 12, 3, 10, 0));

        FacultyNotification leadDirectNotif = new FacultyNotification();
        leadDirectNotif.setId(3L);
        leadDirectNotif.setStudentId(101);
        leadDirectNotif.setFacultyId(1L);
        leadDirectNotif.setTargetScope("STUDENT");
        leadDirectNotif.setTitle("Proposal Approved");
        leadDirectNotif.setMessage("Your proposal is approved");
        leadDirectNotif.setIsRead(true);
        leadDirectNotif.setCreatedAt(LocalDateTime.of(2026, 12, 3, 9, 0));

        FacultyNotification otherFacultyLegacyBroadcast = new FacultyNotification();
        otherFacultyLegacyBroadcast.setId(4L);
        otherFacultyLegacyBroadcast.setStudentId(null);
        otherFacultyLegacyBroadcast.setFacultyId(2L);
        otherFacultyLegacyBroadcast.setSenderName("Dr. Beta");
        otherFacultyLegacyBroadcast.setTitle("Beta Group Only");
        otherFacultyLegacyBroadcast.setMessage("Should not be visible to student 102");
        otherFacultyLegacyBroadcast.setCreatedAt(LocalDateTime.of(2026, 12, 3, 11, 0));

        when(repository.findByStudentIdOrderByCreatedAtDesc(102)).thenReturn(List.of(directAllAssigned));
        when(repository.findByStudentIdIsNullOrderByCreatedAtDesc()).thenReturn(List.of(otherFacultyLegacyBroadcast));
        when(facultyAuthorizationService.isStudentAssignedToFaculty(102, 2L, "Dr. Beta")).thenReturn(false);
        when(studentRepository.findById(102)).thenReturn(Optional.of(member2));
        when(submitProposalRepository.findFirstByMember2EnrollmentOrderByProposalIdDesc("EN102"))
                .thenReturn(Optional.of(proposal));
        when(repository.findByStudentIdOrderByCreatedAtDesc(101))
                .thenReturn(List.of(leadAllAssignedCopy, leadDirectNotif));
        when(studentRepository.findById(101)).thenReturn(Optional.of(lead));

        List<FacultyNotificationResponseDTO> result = service.getNotificationsForStudent(102);

        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).getId());
        assertEquals(3L, result.get(1).getId());
        assertEquals(1L, service.getUnreadCount(102));
    }

    @Test
    void testGetSentNotificationsForFaculty_CollapsesBatchIntoSingleEntry() {
        FacultyNotification n1 = new FacultyNotification();
        n1.setId(10L);
        n1.setStudentId(101);
        n1.setFacultyId(1L);
        n1.setSenderName("Dr. Alpha");
        n1.setBatchId("batch-xyz");
        n1.setTargetScope("ALL_ASSIGNED");
        n1.setTitle("Lab Notice");
        n1.setMessage("Bring laptops.");
        n1.setCreatedAt(LocalDateTime.of(2026, 12, 3, 12, 0));

        FacultyNotification n2 = new FacultyNotification();
        n2.setId(11L);
        n2.setStudentId(102);
        n2.setFacultyId(1L);
        n2.setSenderName("Dr. Alpha");
        n2.setBatchId("batch-xyz");
        n2.setTargetScope("ALL_ASSIGNED");
        n2.setTitle("Lab Notice");
        n2.setMessage("Bring laptops.");
        n2.setCreatedAt(LocalDateTime.of(2026, 12, 3, 12, 0));

        when(facultyAuthorizationService.resolveFaculty(1L, "Dr. Alpha")).thenReturn(facultyA);
        when(repository.findByFacultyIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(n1, n2));

        List<FacultyNotificationResponseDTO> history = service.getSentNotificationsForFaculty(1L, "Dr. Alpha");

        assertEquals(1, history.size());
        assertNull(history.get(0).getStudentId());
        assertEquals("ALL_ASSIGNED", history.get(0).getTargetScope());
        assertEquals(2, history.get(0).getRecipientCount());
        assertEquals("All Assigned Students (2)", history.get(0).getStudentName());
    }
}
