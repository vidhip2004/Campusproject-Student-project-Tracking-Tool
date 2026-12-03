package com.campus.campus_backend;

import com.campus.campus_backend.dto.studentAdminDTO.StudentDTO;
import com.campus.campus_backend.entity.MentorAssignment;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.entity.SubmitProposal;
import com.campus.campus_backend.entity.WeeklyProgress;
import com.campus.campus_backend.repository.MentorAssignmentRepository;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import com.campus.campus_backend.repository.WeeklyProgressRepository;
import com.campus.campus_backend.repository.WeeklyReviewRepository;
import com.campus.campus_backend.service.ProjectCompletionService;
import com.campus.campus_backend.service.StudentAdminServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class StudentAdminServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private SubmitProposalRepository submitProposalRepository;

    @Mock
    private MentorAssignmentRepository mentorAssignmentRepository;

    @Mock
    private WeeklyProgressRepository weeklyProgressRepository;

    @Mock
    private WeeklyReviewRepository weeklyReviewRepository;

    private ProjectCompletionService projectCompletionService;
    private StudentAdminServiceImpl studentAdminService;

    @BeforeEach
    void setUp() {
        projectCompletionService = new ProjectCompletionService(
                weeklyProgressRepository,
                weeklyReviewRepository,
                submitProposalRepository,
                mentorAssignmentRepository
        );
        studentAdminService = new StudentAdminServiceImpl(
                studentRepository,
                submitProposalRepository,
                mentorAssignmentRepository,
                projectCompletionService
        );
    }

    private List<WeeklyProgress> createWeeklySubmissions(Student student, int approvedCount, String sixthStatus) {
        List<WeeklyProgress> list = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            WeeklyProgress wp = new WeeklyProgress();
            wp.setProgressId(i);
            wp.setStudent(student);
            wp.setWeek("Week " + i);
            wp.setStatus(i <= approvedCount ? "Approved" : sixthStatus);
            list.add(wp);
        }
        return list;
    }

    @Test
    void testGetAllStudents_MarksStudentCompletedWhenAllSixWeeksApproved() {
        Student student = new Student();
        student.setId(101);
        student.setFullName("Aarav Shah");
        student.setEnrollmentNo("EN101");

        SubmitProposal proposal = new SubmitProposal();
        proposal.setProposalId(1);
        proposal.setStudent(student);
        proposal.setProjectTitle("Smart Campus");
        proposal.setStatus("Active");

        MentorAssignment assignment = new MentorAssignment();
        assignment.setStudent(student);
        assignment.setMentor("Dr. Patel");
        assignment.setStatus("Active");

        when(studentRepository.findAll()).thenReturn(List.of(student));
        when(submitProposalRepository.findFirstByStudentIdOrderByProposalIdDesc(101)).thenReturn(Optional.of(proposal));
        when(mentorAssignmentRepository.findByStudent_Id(101)).thenReturn(List.of(assignment));
        when(weeklyProgressRepository.findByStudentId(101)).thenReturn(createWeeklySubmissions(student, 6, "Approved"));

        List<StudentDTO> students = studentAdminService.getAllStudents();

        assertEquals(1, students.size());
        assertEquals("Completed", students.get(0).getStatus());
        assertEquals("Smart Campus", students.get(0).getProject());
        assertEquals("Dr. Patel", students.get(0).getFaculty());

        List<StudentDTO> filteredCompleted = studentAdminService.searchStudents("", "Completed", "");
        assertEquals(1, filteredCompleted.size());
        assertEquals("Completed", filteredCompleted.get(0).getStatus());
    }

    @Test
    void testGetAllStudents_RemainsActiveWhenOnlyFiveWeeksApproved() {
        Student student = new Student();
        student.setId(102);
        student.setFullName("Diya Patel");
        student.setEnrollmentNo("EN102");

        SubmitProposal proposal = new SubmitProposal();
        proposal.setProposalId(2);
        proposal.setStudent(student);
        proposal.setProjectTitle("AI Grader");
        proposal.setStatus("Active");

        when(studentRepository.findAll()).thenReturn(List.of(student));
        when(submitProposalRepository.findFirstByStudentIdOrderByProposalIdDesc(102)).thenReturn(Optional.of(proposal));
        when(mentorAssignmentRepository.findByStudent_Id(102)).thenReturn(List.of());
        when(weeklyProgressRepository.findByStudentId(102)).thenReturn(createWeeklySubmissions(student, 5, "Submitted"));

        List<StudentDTO> students = studentAdminService.getAllStudents();

        assertEquals(1, students.size());
        assertEquals("Active", students.get(0).getStatus());
    }

    @Test
    void testSyncCompletionStatusForStudent_UpdatesProposalAndAssignmentWhenSixWeeksApproved() {
        Student student = new Student();
        student.setId(101);

        SubmitProposal proposal = new SubmitProposal();
        proposal.setProposalId(1);
        proposal.setStudent(student);
        proposal.setStatus("Active");

        MentorAssignment assignment = new MentorAssignment();
        assignment.setStudent(student);
        assignment.setStatus("Active");

        when(weeklyProgressRepository.findByStudentId(101)).thenReturn(createWeeklySubmissions(student, 6, "Approved"));
        when(submitProposalRepository.findAllByStudentId(101)).thenReturn(List.of(proposal));
        when(mentorAssignmentRepository.findByStudent_Id(101)).thenReturn(List.of(assignment));

        projectCompletionService.syncCompletionStatusForStudent(student);

        assertEquals("Completed", proposal.getStatus());
        assertEquals("Completed", assignment.getStatus());
        verify(submitProposalRepository, times(1)).save(proposal);
        verify(mentorAssignmentRepository, times(1)).save(assignment);
    }

    @Test
    void testSyncCompletionStatusForStudent_DoesNothingWhenLessThanSixWeeksApproved() {
        Student student = new Student();
        student.setId(102);

        when(weeklyProgressRepository.findByStudentId(102)).thenReturn(createWeeklySubmissions(student, 5, "Needs Improvement"));

        projectCompletionService.syncCompletionStatusForStudent(student);

        verify(submitProposalRepository, never()).save(any());
        verify(mentorAssignmentRepository, never()).save(any());
    }
}
