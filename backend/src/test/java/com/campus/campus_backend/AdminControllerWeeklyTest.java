package com.campus.campus_backend;

import com.campus.campus_backend.controller.AdminController;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.entity.WeeklyProgress;
import com.campus.campus_backend.entity.WeeklyReview;
import com.campus.campus_backend.repository.FacultyRepository;
import com.campus.campus_backend.repository.MentorAssignmentRepository;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import com.campus.campus_backend.repository.WeeklyProgressRepository;
import com.campus.campus_backend.repository.WeeklyReviewRepository;
import com.campus.campus_backend.service.AdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AdminControllerWeeklyTest {

    @Mock
    private AdminService adminService;
    @Mock
    private StudentRepository studentRepository;
    @Mock
    private FacultyRepository facultyRepository;
    @Mock
    private SubmitProposalRepository submitProposalRepository;
    @Mock
    private MentorAssignmentRepository mentorAssignmentRepository;
    @Mock
    private WeeklyProgressRepository weeklyProgressRepository;
    @Mock
    private WeeklyReviewRepository weeklyReviewRepository;

    @InjectMocks
    private AdminController adminController;

    private Student student;
    private WeeklyProgress w1;
    private WeeklyProgress w6;

    @BeforeEach
    void setUp() {
        student = new Student();
        student.setId(55);
        student.setFullName("rushika patel");
        student.setEnrollmentNo("22SOECE11001");

        w1 = new WeeklyProgress();
        w1.setProgressId(101);
        w1.setStudent(student);
        w1.setWeek("Week 1");
        w1.setProjectTitle("e commerce website");
        w1.setProgressTitle("Setup & DB");
        w1.setStatus("Submitted");

        w6 = new WeeklyProgress();
        w6.setProgressId(106);
        w6.setStudent(student);
        w6.setWeek("Week 6");
        w6.setProjectTitle("e commerce website");
        w6.setProgressTitle("Final Polish");
        w6.setStatus("Approved");
    }

    @Test
    @SuppressWarnings("unchecked")
    void testGetGroupedWeeklyProgressForAdmin_ReturnsOneRowPerStudentWithReportsByWeek() {
        WeeklyReview r6 = new WeeklyReview();
        r6.setProgressId(106);
        r6.setReviewStatus("Approved");
        r6.setFacultyFeedback("Great work!");

        when(weeklyProgressRepository.findAll()).thenReturn(List.of(w6, w1));
        when(weeklyReviewRepository.findAll()).thenReturn(List.of(r6));
        when(studentRepository.findAll()).thenReturn(List.of(student));
        when(submitProposalRepository.findAll()).thenReturn(Collections.emptyList());
        when(mentorAssignmentRepository.findAll()).thenReturn(Collections.emptyList());

        ResponseEntity<List<Map<String, Object>>> response = adminController.getGroupedWeeklyProgressForAdmin();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<Map<String, Object>> body = response.getBody();
        assertNotNull(body);
        assertEquals(1, body.size());

        Map<String, Object> group = body.get(0);
        assertEquals(55, group.get("studentId"));
        assertEquals("rushika patel", group.get("studentName"));
        assertEquals(List.of("Week 1", "Week 6"), group.get("availableWeeks"));
        assertEquals("Week 6", group.get("defaultWeek"));

        Map<String, Object> selected = (Map<String, Object>) group.get("selectedReport");
        assertEquals(106, selected.get("progressId"));
        assertEquals("Approved", selected.get("status"));
        assertEquals("Great work!", selected.get("facultyFeedback"));

        Map<String, Map<String, Object>> byWeek = (Map<String, Map<String, Object>>) group.get("reportsByWeek");
        assertEquals("Submitted", byWeek.get("Week 1").get("status"));
        assertEquals("Setup & DB", byWeek.get("Week 1").get("progressTitle"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void testGetStudentWeeklyProgressForAdmin_ByWeekReturnsSelectedWeek() {
        when(weeklyProgressRepository.findByStudentId(55)).thenReturn(List.of(w1, w6));
        when(weeklyReviewRepository.findAll()).thenReturn(Collections.emptyList());
        when(studentRepository.findAll()).thenReturn(List.of(student));
        when(submitProposalRepository.findAll()).thenReturn(Collections.emptyList());
        when(mentorAssignmentRepository.findAll()).thenReturn(Collections.emptyList());

        ResponseEntity<?> response = adminController.getStudentWeeklyProgressForAdmin(55, "Week 1");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        assertNotNull(body);
        assertEquals(101, body.get("progressId"));
        assertEquals("Week 1", body.get("week"));
        assertEquals("Setup & DB", body.get("progressTitle"));
    }
}
