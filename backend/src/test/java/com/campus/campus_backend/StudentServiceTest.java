package com.campus.campus_backend;

import com.campus.campus_backend.dto.student.StudentRegisterDTO;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.service.EmailService;
import com.campus.campus_backend.service.StudentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class StudentServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private StudentService studentService;

    private StudentRegisterDTO buildValidDto(String email) {
        StudentRegisterDTO dto = new StudentRegisterDTO();
        dto.setFullName("Riya Patel");
        dto.setEmail(email);
        dto.setPassword("secret123");
        dto.setMobileNo("9876543210");
        dto.setDepartment("MCA");
        dto.setSem("Sem 1");
        dto.setAcademicYear("2026-2028");
        dto.setEnrollmentNo("093");
        return dto;
    }

    @Test
    void testLevenshteinDistance() {
        assertEquals(0, StudentService.levenshteinDistance("gmail.com", "gmail.com"));
        assertEquals(1, StudentService.levenshteinDistance("gmal.com", "gmail.com"));
        assertEquals(1, StudentService.levenshteinDistance("gnail.com", "gmail.com"));
        assertEquals(2, StudentService.levenshteinDistance("gamil.com", "gmail.com"));
        assertEquals(2, StudentService.levenshteinDistance("gmial.com", "gmail.com"));
        assertEquals(5, StudentService.levenshteinDistance("yahoo.com", "gmail.com"));
    }

    @Test
    void testRegisterStudent_RejectsGmailTypoDomainsWithinLevenshteinDistance2() {
        String[] typoEmails = {
                "riya@gamil.com",
                "riya@gmial.com",
                "riya@gmal.com",
                "riya@gnail.com",
                "riya@gmaill.com",
                "riya@gmail.co",
                "riya@gmail.cm"
        };

        for (String email : typoEmails) {
            IllegalArgumentException ex = assertThrows(
                    IllegalArgumentException.class,
                    () -> studentService.registerStudent(buildValidDto(email)),
                    "Expected rejection for typo email: " + email
            );
            assertEquals("Invalid Gmail domain. Did you mean 'gmail.com'?", ex.getMessage());
        }
    }

    @Test
    void testRegisterStudent_AllowsValidGmailAndNonGmailDomains() {
        String[] validEmails = {
                "riya@gmail.com",
                "riya@yahoo.com",
                "riya@outlook.com",
                "riya@university.edu"
        };

        for (String email : validEmails) {
            when(studentRepository.existsByEmail(email)).thenReturn(false);
            when(studentRepository.existsByEnrollmentNoIgnoreCase("26CI2110093")).thenReturn(false);
            when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

            Student saved = studentService.registerStudent(buildValidDto(email));
            assertEquals(email, saved.getEmail());
        }
    }
}
