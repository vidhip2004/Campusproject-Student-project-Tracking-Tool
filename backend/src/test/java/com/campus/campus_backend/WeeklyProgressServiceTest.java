package com.campus.campus_backend;

import com.campus.campus_backend.dto.weekly.StudentWeeklyProgressGroupDTO;
import com.campus.campus_backend.dto.weekly.WeeklyProgressRequestDTO;
import com.campus.campus_backend.dto.weekly.WeeklyProgressResponseDTO;
import com.campus.campus_backend.entity.ReviewProposal;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.entity.SubmitProposal;
import com.campus.campus_backend.entity.WeeklyProgress;
import com.campus.campus_backend.entity.WeeklyReview;
import com.campus.campus_backend.repository.ReviewProposalRepository;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import com.campus.campus_backend.repository.WeeklyProgressRepository;
import com.campus.campus_backend.repository.WeeklyReviewRepository;
import com.campus.campus_backend.service.FacultyAuthorizationService;
import com.campus.campus_backend.service.FileStorageService;
import com.campus.campus_backend.service.WeeklyProgressService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WeeklyProgressServiceTest {

    @Mock
    private WeeklyProgressRepository weeklyProgressRepository;

    @Mock
    private WeeklyReviewRepository weeklyReviewRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private FacultyAuthorizationService facultyAuthorizationService;

    @Mock
    private SubmitProposalRepository submitProposalRepository;

    @Mock
    private ReviewProposalRepository reviewProposalRepository;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private WeeklyProgressService weeklyProgressService;

    private Student student;
    private SubmitProposal approvedProposal;

    @BeforeEach
    void setUp() {
        student = new Student();
        student.setId(101);
        student.setFullName("John Student");
        student.setEnrollmentNo("22SOECE11099");

        approvedProposal = new SubmitProposal();
        approvedProposal.setProposalId(501);
        approvedProposal.setStudent(student);
        approvedProposal.setProjectTitle("Smart Campus");
        approvedProposal.setStatus("APPROVED");
    }

    private void mockApprovedProposalForStudent() {
        when(submitProposalRepository.findFirstByStudentIdOrderByProposalIdDesc(101))
                .thenReturn(Optional.of(approvedProposal));
        ReviewProposal rp = new ReviewProposal();
        rp.setProposalId(501);
        rp.setStatus("APPROVED");
        when(reviewProposalRepository.findByProposalId(501)).thenReturn(Optional.of(rp));
    }

    @Test
    void testCreateProgress_InitialStatusIsSubmitted() {
        WeeklyProgressRequestDTO dto = new WeeklyProgressRequestDTO();
        dto.setStudentId(101);
        dto.setWeek("Week 1");
        dto.setProgressTitle("Authentication Setup");
        dto.setWorkCompleted("Implemented JWT Login and Register");
        dto.setPercentage(10);

        when(studentRepository.findById(101)).thenReturn(Optional.of(student));
        mockApprovedProposalForStudent();
        when(weeklyProgressRepository.findByStudentAndWeek(student, "Week 1")).thenReturn(Optional.empty());
        when(weeklyProgressRepository.save(any(WeeklyProgress.class))).thenAnswer(invocation -> {
            WeeklyProgress wp = invocation.getArgument(0);
            wp.setProgressId(1);
            return wp;
        });

        WeeklyProgressResponseDTO response = weeklyProgressService.submitProgress(dto);

        assertNotNull(response);
        assertEquals("Submitted", response.getStatus());
        assertEquals(10, response.getPercentage());
        assertEquals("Week 1", response.getWeek());
        assertNotNull(response.getSubmittedAt());
        assertNotNull(response.getUpdatedAt());
        verify(weeklyProgressRepository, times(1)).save(any(WeeklyProgress.class));
    }

    @Test
    void testUpdateExistingWeek_ResubmissionFromNeedsImprovement() {
        WeeklyProgress existing = new WeeklyProgress();
        existing.setProgressId(12);
        existing.setStudent(student);
        existing.setWeek("Week 2");
        existing.setProgressTitle("Old Title");
        existing.setWorkCompleted("Old Work");
        existing.setStatus("Needs Improvement");
        existing.setPercentage(5);

        WeeklyProgressRequestDTO dto = new WeeklyProgressRequestDTO();
        dto.setStudentId(101);
        dto.setWeek("Week 2");
        dto.setProgressTitle("Updated Title with DB Schema");
        dto.setWorkCompleted("Added ER diagrams and screenshots as requested");
        dto.setPercentage(10);

        when(studentRepository.findById(101)).thenReturn(Optional.of(student));
        mockApprovedProposalForStudent();
        when(weeklyProgressRepository.findByStudentAndWeek(student, "Week 2")).thenReturn(Optional.of(existing));
        when(weeklyProgressRepository.save(any(WeeklyProgress.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WeeklyReview existingReview = new WeeklyReview();
        existingReview.setProgressId(12);
        existingReview.setReviewStatus("Needs Improvement");
        existingReview.setFacultyFeedback("Please add ER diagrams.");
        when(weeklyReviewRepository.findByProgressId(12)).thenReturn(Optional.of(existingReview));

        WeeklyProgressResponseDTO response = weeklyProgressService.submitProgress(dto);

        assertNotNull(response);
        assertEquals(12, response.getProgressId());
        // Lifecycle status must become "Submitted" upon student update/resubmission!
        assertEquals("Submitted", response.getStatus());
        assertEquals("Submitted", response.getReviewStatus());
        assertEquals("Submitted", existingReview.getReviewStatus());
        assertEquals("Please add ER diagrams.", response.getFacultyFeedback());
        verify(weeklyReviewRepository, times(1)).save(existingReview);
    }

    @Test
    void testPercentageValidation_RejectsOverTenPercent() {
        WeeklyProgressRequestDTO dto = new WeeklyProgressRequestDTO();
        dto.setStudentId(101);
        dto.setWeek("Week 1");
        dto.setProgressTitle("Too High");
        dto.setWorkCompleted("Tried to submit 25 percent");
        dto.setPercentage(25);

        when(studentRepository.findById(101)).thenReturn(Optional.of(student));
        mockApprovedProposalForStudent();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                weeklyProgressService.submitProgress(dto)
        );

        assertTrue(ex.getReason().contains("10% or less"));
    }

    @Test
    void testApprovedCannotBeModified() {
        WeeklyProgress approved = new WeeklyProgress();
        approved.setProgressId(5);
        approved.setStudent(student);
        approved.setWeek("Week 1");
        approved.setStatus("Approved");

        WeeklyProgressRequestDTO dto = new WeeklyProgressRequestDTO();
        dto.setStudentId(101);
        dto.setWeek("Week 1");
        dto.setProgressTitle("Trying to change approved work");
        dto.setWorkCompleted("Some work");
        dto.setPercentage(10);

        when(studentRepository.findById(101)).thenReturn(Optional.of(student));
        mockApprovedProposalForStudent();
        when(weeklyProgressRepository.findByStudentAndWeek(student, "Week 1")).thenReturn(Optional.of(approved));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                weeklyProgressService.submitProgress(dto)
        );

        assertTrue(ex.getReason().contains("already been approved"));
    }

    @Test
    void testGetAllProgress_FacultyScopedSecurity_NoFallbackToAll() {
        WeeklyProgress p1 = new WeeklyProgress();
        p1.setProgressId(1);
        p1.setStudent(student);
        p1.setWeek("Week 1");

        Student unassignedStudent = new Student();
        unassignedStudent.setId(999);
        WeeklyProgress p2 = new WeeklyProgress();
        p2.setProgressId(2);
        p2.setStudent(unassignedStudent);
        p2.setWeek("Week 1");

        when(facultyAuthorizationService.getAssignedStudentIds(1L, "Dr. Smith"))
                .thenReturn(Set.of(101));
        when(weeklyProgressRepository.findAll()).thenReturn(List.of(p1, p2));

        List<WeeklyProgressResponseDTO> result = weeklyProgressService.getAllProgress(1L, "Dr. Smith");

        assertEquals(1, result.size());
        assertEquals(101, result.get(0).getStudentId());

        // When faculty has NO assigned students, must return empty list (NO fallback to all students)
        when(facultyAuthorizationService.getAssignedStudentIds(2L, "Dr. Other"))
                .thenReturn(Collections.emptySet());

        List<WeeklyProgressResponseDTO> emptyResult = weeklyProgressService.getAllProgress(2L, "Dr. Other");
        assertTrue(emptyResult.isEmpty());
    }

    @Test
    void testGetAllProgress_IncludesResolvedReviewStatusesForFacultyTable() {
        WeeklyProgress approved = new WeeklyProgress();
        approved.setProgressId(1);
        approved.setStudent(student);
        approved.setWeek("Week 1");
        approved.setStatus("Approved");

        WeeklyProgress changesRequested = new WeeklyProgress();
        changesRequested.setProgressId(2);
        changesRequested.setStudent(student);
        changesRequested.setWeek("Week 2");
        changesRequested.setStatus("Needs Improvement");

        WeeklyProgress legacyUnreviewed = new WeeklyProgress();
        legacyUnreviewed.setProgressId(3);
        legacyUnreviewed.setStudent(student);
        legacyUnreviewed.setWeek("Week 3");
        legacyUnreviewed.setStatus(null);

        WeeklyReview r1 = new WeeklyReview();
        r1.setProgressId(1);
        r1.setReviewStatus("Approved");
        r1.setFacultyFeedback("Great progress");

        WeeklyReview r2 = new WeeklyReview();
        r2.setProgressId(2);
        r2.setReviewStatus("Needs Improvement");
        r2.setFacultyFeedback("Add unit tests");

        when(facultyAuthorizationService.getAssignedStudentIds(1L, "Dr. Smith"))
                .thenReturn(Set.of(101));
        when(weeklyProgressRepository.findAll()).thenReturn(List.of(approved, changesRequested, legacyUnreviewed));
        when(weeklyReviewRepository.findByProgressId(1)).thenReturn(Optional.of(r1));
        when(weeklyReviewRepository.findByProgressId(2)).thenReturn(Optional.of(r2));
        when(weeklyReviewRepository.findByProgressId(3)).thenReturn(Optional.empty());

        List<WeeklyProgressResponseDTO> result = weeklyProgressService.getAllProgress(1L, "Dr. Smith");

        assertEquals(3, result.size());
        assertEquals("Approved", result.get(0).getStatus());
        assertEquals("Approved", result.get(0).getReviewStatus());
        assertEquals("Needs Improvement", result.get(1).getStatus());
        assertEquals("Needs Improvement", result.get(1).getReviewStatus());
        assertEquals("Add unit tests", result.get(1).getFacultyFeedback());
        assertEquals("Submitted", result.get(2).getStatus());
        assertEquals("Submitted", result.get(2).getReviewStatus());
    }

    @Test
    void testGetGroupedProgressForFaculty_GroupsByStudentWithWeekMapAndDefaultLatest() {
        WeeklyProgress w1 = new WeeklyProgress();
        w1.setProgressId(10);
        w1.setStudent(student);
        w1.setWeek("Week 1");
        w1.setProjectTitle("E-Commerce Website");
        w1.setStatus("Approved");

        WeeklyProgress w6 = new WeeklyProgress();
        w6.setProgressId(16);
        w6.setStudent(student);
        w6.setWeek("Week 6");
        w6.setProjectTitle("E-Commerce Website");
        w6.setStatus("Submitted");

        Student unassigned = new Student();
        unassigned.setId(999);
        WeeklyProgress other = new WeeklyProgress();
        other.setProgressId(20);
        other.setStudent(unassigned);
        other.setWeek("Week 1");

        when(facultyAuthorizationService.getAssignedStudentIds(1L, "Dr. Smith"))
                .thenReturn(Set.of(101));
        when(weeklyProgressRepository.findAll()).thenReturn(List.of(w6, w1, other));
        when(weeklyReviewRepository.findByProgressId(anyInt())).thenReturn(Optional.empty());

        List<StudentWeeklyProgressGroupDTO> groups =
                weeklyProgressService.getGroupedProgressForFaculty(1L, "Dr. Smith");

        assertEquals(1, groups.size());
        StudentWeeklyProgressGroupDTO group = groups.get(0);
        assertEquals(101, group.getStudentId());
        assertEquals("John Student", group.getStudentName());
        assertEquals(List.of("Week 1", "Week 6"), group.getAvailableWeeks());
        assertEquals("Week 6", group.getDefaultWeek());
        assertNotNull(group.getSelectedReport());
        assertEquals(16, group.getSelectedReport().getProgressId());
        assertEquals("Approved", group.getReportsByWeek().get("Week 1").getStatus());
        assertEquals("Submitted", group.getReportsByWeek().get("Week 6").getStatus());
    }

    @Test
    void testGetStudentProgressByWeekForFaculty_ReturnsSelectedWeekAfterAuthCheck() {
        WeeklyProgress w2 = new WeeklyProgress();
        w2.setProgressId(22);
        w2.setStudent(student);
        w2.setWeek("Week 2");
        w2.setProgressTitle("Cart API");
        w2.setStatus("Approved");

        when(weeklyProgressRepository.findByStudentId(101)).thenReturn(List.of(w2));
        when(weeklyReviewRepository.findByProgressId(22)).thenReturn(Optional.empty());

        WeeklyProgressResponseDTO dto =
                weeklyProgressService.getStudentProgressByWeekForFaculty(101, "Week 2", 1L, "Dr. Smith");

        verify(facultyAuthorizationService).validateFacultyAccessToStudent(101, 1L, "Dr. Smith");
        assertEquals(22, dto.getProgressId());
        assertEquals("Week 2", dto.getWeek());
        assertEquals("Cart API", dto.getProgressTitle());
        assertEquals("Approved", dto.getStatus());
    }

    @Test
    void testSubmitProgress_WithoutProposal_ThrowsForbidden() {
        WeeklyProgressRequestDTO dto = new WeeklyProgressRequestDTO();
        dto.setStudentId(101);
        dto.setWeek("Week 1");
        dto.setProgressTitle("Setup");
        dto.setWorkCompleted("Initial setup work done");
        dto.setPercentage(10);

        when(studentRepository.findById(101)).thenReturn(Optional.of(student));
        when(submitProposalRepository.findFirstByStudentIdOrderByProposalIdDesc(101)).thenReturn(Optional.empty());
        when(submitProposalRepository.findByStudent(student)).thenReturn(Optional.empty());
        when(submitProposalRepository.findFirstByMember2EnrollmentOrderByProposalIdDesc("22SOECE11099"))
                .thenReturn(Optional.empty());
        when(submitProposalRepository.findFirstByMember3EnrollmentOrderByProposalIdDesc("22SOECE11099"))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                weeklyProgressService.submitProgress(dto)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("submit your project proposal"));
        verify(weeklyProgressRepository, never()).save(any());
    }

    @Test
    void testSubmitProgress_PendingProposal_ThrowsForbidden() {
        SubmitProposal pending = new SubmitProposal();
        pending.setProposalId(502);
        pending.setStudent(student);
        pending.setStatus("PENDING");

        ReviewProposal rp = new ReviewProposal();
        rp.setProposalId(502);
        rp.setStatus("PENDING");

        WeeklyProgressRequestDTO dto = new WeeklyProgressRequestDTO();
        dto.setStudentId(101);
        dto.setWeek("Week 1");
        dto.setProgressTitle("Setup");
        dto.setWorkCompleted("Initial setup work done");
        dto.setPercentage(10);

        when(studentRepository.findById(101)).thenReturn(Optional.of(student));
        when(submitProposalRepository.findFirstByStudentIdOrderByProposalIdDesc(101))
                .thenReturn(Optional.of(pending));
        when(reviewProposalRepository.findByProposalId(502)).thenReturn(Optional.of(rp));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                weeklyProgressService.submitProgress(dto)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("has not been approved"));
        verify(weeklyProgressRepository, never()).save(any());
    }

    @Test
    void testSubmitProgressMultipart_UnapprovedProposal_DoesNotStoreFile() {
        SubmitProposal changesRequested = new SubmitProposal();
        changesRequested.setProposalId(503);
        changesRequested.setStudent(student);
        changesRequested.setStatus("CHANGES_REQUESTED");

        ReviewProposal rp = new ReviewProposal();
        rp.setProposalId(503);
        rp.setStatus("CHANGES_REQUESTED");

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "week1.pdf",
                "application/pdf",
                "dummy".getBytes()
        );

        when(studentRepository.findById(101)).thenReturn(Optional.of(student));
        when(submitProposalRepository.findFirstByStudentIdOrderByProposalIdDesc(101))
                .thenReturn(Optional.of(changesRequested));
        when(reviewProposalRepository.findByProposalId(503)).thenReturn(Optional.of(rp));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                weeklyProgressService.submitProgressMultipart(
                        101,
                        "Week 1",
                        "Smart Campus",
                        "Setup",
                        "Initial setup work done",
                        "Completed",
                        10,
                        "",
                        "",
                        file
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("requires changes"));
        verify(fileStorageService, never()).storeFile(any(), anyString(), any());
        verify(weeklyProgressRepository, never()).save(any());
    }

    @Test
    void testSubmitProgress_TeamMemberWithApprovedProposal_Succeeds() {
        Student member2 = new Student();
        member2.setId(102);
        member2.setFullName("Member Two");
        member2.setEnrollmentNo("22SOECE11100");

        approvedProposal.setMember2Enrollment("22SOECE11100");

        WeeklyProgressRequestDTO dto = new WeeklyProgressRequestDTO();
        dto.setStudentId(102);
        dto.setWeek("Week 1");
        dto.setProgressTitle("UI Setup");
        dto.setWorkCompleted("Created initial layout and routing");
        dto.setPercentage(10);

        when(studentRepository.findById(102)).thenReturn(Optional.of(member2));
        when(submitProposalRepository.findFirstByStudentIdOrderByProposalIdDesc(102)).thenReturn(Optional.empty());
        when(submitProposalRepository.findByStudent(member2)).thenReturn(Optional.empty());
        when(submitProposalRepository.findFirstByMember2EnrollmentOrderByProposalIdDesc("22SOECE11100"))
                .thenReturn(Optional.of(approvedProposal));

        ReviewProposal rp = new ReviewProposal();
        rp.setProposalId(501);
        rp.setStatus("APPROVED");
        when(reviewProposalRepository.findByProposalId(501)).thenReturn(Optional.of(rp));

        when(weeklyProgressRepository.findByStudentAndWeek(member2, "Week 1")).thenReturn(Optional.empty());
        when(weeklyProgressRepository.save(any(WeeklyProgress.class))).thenAnswer(inv -> {
            WeeklyProgress wp = inv.getArgument(0);
            wp.setProgressId(99);
            return wp;
        });

        WeeklyProgressResponseDTO response = weeklyProgressService.submitProgress(dto);

        assertNotNull(response);
        assertEquals(99, response.getProgressId());
        assertEquals("Submitted", response.getStatus());
    }
}
