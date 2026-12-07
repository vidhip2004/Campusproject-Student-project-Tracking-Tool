package com.campus.campus_backend;

import com.campus.campus_backend.controller.MentorAssignmentController;
import com.campus.campus_backend.dto.mentor.MentorAssignmentProjection;
import com.campus.campus_backend.dto.mentor.MentorAssignmentResponseDTO;
import com.campus.campus_backend.entity.MentorAssignment;
import com.campus.campus_backend.repository.FacultyRepository;
import com.campus.campus_backend.repository.MentorAssignmentRepository;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import com.campus.campus_backend.service.MentorAssignmentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class MentorAssignmentServiceTest {

    @Mock
    private MentorAssignmentRepository assignmentRepository;

    @Mock
    private FacultyRepository facultyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private SubmitProposalRepository submitProposalRepository;

    @InjectMocks
    private MentorAssignmentServiceImpl mentorAssignmentService;

    private MentorAssignmentProjection projection(Integer studentId, String fullName, Integer groupNumber) {
        return new MentorAssignmentProjection() {
            @Override
            public Integer getStudentId() {
                return studentId;
            }

            @Override
            public String getFullName() {
                return fullName;
            }

            @Override
            public Integer getGroupNumber() {
                return groupNumber;
            }
        };
    }

    @Test
    void testGetAllAssignments_EnrichesStudentNameAndIdFromProjection() {
        MentorAssignment assignment = new MentorAssignment();
        assignment.setGroupNumber(1);
        assignment.setProject("E-Commerce Website");
        assignment.setMentor("Dr. Smith");
        assignment.setDepartment("CE");
        assignment.setStatus("Assigned");

        MentorAssignmentProjection proj = projection(55, "rushika patel", 1);

        when(assignmentRepository.findStudentMentorAssignments()).thenReturn(List.of(proj));
        when(assignmentRepository.findAll()).thenReturn(List.of(assignment));

        List<MentorAssignmentResponseDTO> result = mentorAssignmentService.getAllAssignments();

        assertEquals(1, result.size());
        assertEquals(1, result.get(0).getGroupNumber());
        assertEquals(55, result.get(0).getStudentId());
        assertEquals("rushika patel", result.get(0).getStudentName());
    }

    @Test
    void testControllerGetStudentMentorAssignments_ReturnsProjectionList() {
        MentorAssignmentProjection proj = projection(55, "rushika patel", 1);
        when(assignmentRepository.findStudentMentorAssignments()).thenReturn(List.of(proj));

        MentorAssignmentController controller = new MentorAssignmentController(mentorAssignmentService);
        ResponseEntity<List<MentorAssignmentProjection>> response = controller.getStudentMentorAssignments();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("rushika patel", response.getBody().get(0).getFullName());
        assertEquals(1, response.getBody().get(0).getGroupNumber());
    }
}
