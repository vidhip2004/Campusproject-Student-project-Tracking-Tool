package com.campus.campus_backend;

import com.campus.campus_backend.dto.facultyAssignedStudentDTO.FacultyAssignedStudentDTO;
import com.campus.campus_backend.entity.Faculty;
import com.campus.campus_backend.entity.MentorAssignment;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.entity.SubmitProposal;
import com.campus.campus_backend.entity.WeeklyProgress;
import com.campus.campus_backend.repository.FinalSubmissionRepository;
import com.campus.campus_backend.repository.MentorAssignmentRepository;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import com.campus.campus_backend.repository.WeeklyProgressRepository;
import com.campus.campus_backend.service.FacultyAssignedStudentServiceImpl;
import com.campus.campus_backend.service.FacultyAuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class FacultyAssignedStudentServiceTest {

    @Mock
    private MentorAssignmentRepository mentorAssignmentRepository;

    @Mock
    private SubmitProposalRepository submitProposalRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private FacultyAuthorizationService facultyAuthorizationService;

    @Mock
    private WeeklyProgressRepository weeklyProgressRepository;

    @Mock
    private FinalSubmissionRepository finalSubmissionRepository;

    @InjectMocks
    private FacultyAssignedStudentServiceImpl service;

    @Test
    void testGetAssignedStudents_IncludesSortedWeeklySubmissionTimestamps() {
        Faculty faculty = new Faculty();
        faculty.setFacultyId(10L);
        faculty.setFacultyName("Dr. Patel");

        Student student = new Student();
        student.setId(101);
        student.setFullName("Aarav Shah");
        student.setEnrollmentNo("EN001");
        student.setDepartment("MCA");

        MentorAssignment assignment = new MentorAssignment();
        assignment.setStudent(student);
        assignment.setMentor("Dr. Patel");
        assignment.setProject("Campus Tracker");
        assignment.setStatus("Active");

        SubmitProposal proposal = new SubmitProposal();
        proposal.setStudent(student);
        proposal.setProjectTitle("Campus Tracker");
        proposal.setStatus("Approved");

        WeeklyProgress week2 = new WeeklyProgress();
        week2.setProgressId(2);
        week2.setWeek("Week 2");
        week2.setStatus("Approved");
        week2.setPercentage(10);
        week2.setSubmittedAt(LocalDateTime.of(2026, 12, 8, 16, 45));
        week2.setUpdatedAt(LocalDateTime.of(2026, 12, 9, 10, 0));

        WeeklyProgress week1 = new WeeklyProgress();
        week1.setProgressId(1);
        week1.setWeek("Week 1");
        week1.setStatus("Submitted");
        week1.setPercentage(10);
        week1.setSubmittedAt(LocalDateTime.of(2026, 12, 1, 11, 20));
        week1.setUpdatedAt(LocalDateTime.of(2026, 12, 1, 11, 20));

        when(facultyAuthorizationService.resolveFaculty(10L, "Dr. Patel")).thenReturn(faculty);
        when(mentorAssignmentRepository.findAllByMentorIgnoreCase("Dr. Patel")).thenReturn(List.of(assignment));
        when(submitProposalRepository.findByStudentId(101)).thenReturn(Optional.of(proposal));
        when(weeklyProgressRepository.findByStudentId(101)).thenReturn(List.of(week2, week1));
        when(finalSubmissionRepository.existsByStudentId(101)).thenReturn(false);

        List<FacultyAssignedStudentDTO> result = service.getAssignedStudents(10L, "Dr. Patel");

        assertEquals(1, result.size());
        FacultyAssignedStudentDTO dto = result.get(0);
        assertEquals(50, dto.getProgress());
        assertNotNull(dto.getWeeklySubmissions());
        assertEquals(2, dto.getWeeklySubmissions().size());
        assertEquals("Week 1", dto.getWeeklySubmissions().get(0).getWeek());
        assertEquals(LocalDateTime.of(2026, 12, 1, 11, 20), dto.getWeeklySubmissions().get(0).getSubmittedAt());
        assertEquals("Week 2", dto.getWeeklySubmissions().get(1).getWeek());
        assertEquals(LocalDateTime.of(2026, 12, 8, 16, 45), dto.getWeeklySubmissions().get(1).getSubmittedAt());
    }

    @Test
    void testGetAssignedStudents_DoesNotIncludeOtherFacultyStudentsWhenUnassigned() {
        Faculty facultyB = new Faculty();
        facultyB.setFacultyId(20L);
        facultyB.setFacultyName("Dr. Mehta");

        Student otherFacultyStudent = new Student();
        otherFacultyStudent.setId(202);
        otherFacultyStudent.setFullName("Other Student");

        SubmitProposal otherProposal = new SubmitProposal();
        otherProposal.setStudent(otherFacultyStudent);
        otherProposal.setGuideName("Dr. Patel");
        otherProposal.setProjectTitle("Other Project");

        when(facultyAuthorizationService.resolveFaculty(20L, "Dr. Mehta")).thenReturn(facultyB);
        when(mentorAssignmentRepository.findAllByMentorIgnoreCase("Dr. Mehta")).thenReturn(List.of());
        when(submitProposalRepository.findAll()).thenReturn(List.of(otherProposal));

        List<FacultyAssignedStudentDTO> result = service.getAssignedStudents(20L, "Dr. Mehta");

        assertTrue(result.isEmpty());
    }
}
