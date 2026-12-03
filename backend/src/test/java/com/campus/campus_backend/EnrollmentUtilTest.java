package com.campus.campus_backend;

import com.campus.campus_backend.dto.profile.StudentProfileRequestDTO;
import com.campus.campus_backend.dto.student.StudentRegisterDTO;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.repository.StudentRepository;
import com.campus.campus_backend.service.EmailService;
import com.campus.campus_backend.service.StudentService;
import com.campus.campus_backend.util.EnrollmentUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class EnrollmentUtilTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private StudentService studentService;

    @Test
    void testDerivePrefixAndNormalizeSeries() {
        assertEquals("26CI2110", EnrollmentUtil.derivePrefix("2026-2028"));
        assertEquals("25CI2110", EnrollmentUtil.derivePrefix("2025-2027"));
        assertEquals("26CI2110001", EnrollmentUtil.normalizeAndValidate("001", "2026-2028", null));
        assertEquals("26CI2110093", EnrollmentUtil.normalizeAndValidate("93", "2026-2028", null));
        assertEquals("26CI2110117", EnrollmentUtil.normalizeAndValidate("26CI2110117", "2026-2028", null));
        assertEquals("26CI2110093", EnrollmentUtil.normalizeAndValidate("26-CI-2110-093", "2026-2028", null));
    }

    @Test
    void testRejectsZeroSeriesAndWrongYearPrefix() {
        IllegalArgumentException zeroEx = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.normalizeAndValidate("000", "2026-2028", null)
        );
        assertTrue(zeroEx.getMessage().contains("001"));

        IllegalArgumentException wrongYearEx = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.normalizeAndValidate("25CI2110093", "2026-2028", null)
        );
        assertTrue(wrongYearEx.getMessage().contains("26CI2110"));
    }

    @Test
    void testRegisterStudent_NormalizesAndSavesEnrollment() {
        StudentRegisterDTO dto = new StudentRegisterDTO();
        dto.setFullName("Riya Patel");
        dto.setEmail("riya@example.com");
        dto.setPassword("secret123");
        dto.setMobileNo("9876543210");
        dto.setDepartment("MCA");
        dto.setSem("Sem 1");
        dto.setAcademicYear("2026-2028");
        dto.setEnrollmentNo("093");

        when(studentRepository.existsByEmail("riya@example.com")).thenReturn(false);
        when(studentRepository.existsByEnrollmentNoIgnoreCase("26CI2110093")).thenReturn(false);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student saved = studentService.registerStudent(dto);

        assertEquals("26CI2110093", saved.getEnrollmentNo());
        assertEquals("2026-2028", saved.getAcademicYear());
    }

    @Test
    void testAcademicYearPeriodByDepartment() {
        assertEquals("2025-2028", EnrollmentUtil.validateAcademicYearForDepartment("2025-2028", "BCA"));
        assertEquals("2025-2027", EnrollmentUtil.validateAcademicYearForDepartment("2025-2027", "MCA"));

        IllegalArgumentException bcaInvalid = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.validateAcademicYearForDepartment("2025-2027", "BCA")
        );
        assertTrue(bcaInvalid.getMessage().contains("3 years"));

        IllegalArgumentException mcaInvalid = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.validateAcademicYearForDepartment("2025-2028", "MCA")
        );
        assertTrue(mcaInvalid.getMessage().contains("2 years"));
    }

    @Test
    void testRegisterBcaStudent_ThreeYearPeriodAndEnrollmentPrefix() {
        StudentRegisterDTO dto = new StudentRegisterDTO();
        dto.setFullName("Aarav Mehta");
        dto.setEmail("aarav.bca@example.com");
        dto.setPassword("secret123");
        dto.setMobileNo("9876543211");
        dto.setDepartment("BCA");
        dto.setSem("Sem 6");
        dto.setAcademicYear("2025-2028");
        dto.setEnrollmentNo("001");

        when(studentRepository.existsByEmail("aarav.bca@example.com")).thenReturn(false);
        when(studentRepository.existsByEnrollmentNoIgnoreCase("25CI2110001")).thenReturn(false);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> inv.getArgument(0));

        Student saved = studentService.registerStudent(dto);

        assertEquals("BCA", saved.getDepartment());
        assertEquals("Sem 6", saved.getSem());
        assertEquals("2025-2028", saved.getAcademicYear());
        assertEquals("25CI2110001", saved.getEnrollmentNo());
    }

    @Test
    void testSemesterLimitsByDepartment() {
        assertEquals("Sem 6", EnrollmentUtil.validateSemesterForDepartment("Sem 6", "BCA"));
        assertEquals("Sem 4", EnrollmentUtil.validateSemesterForDepartment("Sem 4", "MCA"));

        IllegalArgumentException mcaSem5 = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.validateSemesterForDepartment("Sem 5", "MCA")
        );
        assertTrue(mcaSem5.getMessage().contains("Sem 1 to Sem 4"));

        IllegalArgumentException bcaSem7 = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.validateSemesterForDepartment("Sem 7", "BCA")
        );
        assertTrue(bcaSem7.getMessage().contains("Sem 1 to Sem 6"));
    }

    @Test
    void testDateOfBirthMustBeBetween18And23YearsOld() {
        LocalDate ref = LocalDate.of(2026, 12, 1);

        assertEquals("2008-12-01", EnrollmentUtil.validateDateOfBirth("2008-12-01", ref));
        assertEquals("2004-05-15", EnrollmentUtil.validateDateOfBirth("2004-05-15", ref));
        assertEquals("2003-05-15", EnrollmentUtil.validateDateOfBirth("2003-05-15", ref));
        assertEquals("2002-12-02", EnrollmentUtil.validateDateOfBirth("2002-12-02", ref));
        assertEquals("", EnrollmentUtil.validateDateOfBirth("", ref));

        IllegalArgumentException underAge2018 = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.validateDateOfBirth("2018-05-10", ref)
        );
        assertTrue(underAge2018.getMessage().contains("between 18 and 23"));

        IllegalArgumentException oneDayTooYoung = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.validateDateOfBirth("2008-12-02", ref)
        );
        assertTrue(oneDayTooYoung.getMessage().contains("between 18 and 23"));

        IllegalArgumentException turned24 = assertThrows(IllegalArgumentException.class, () ->
                EnrollmentUtil.validateDateOfBirth("2002-12-01", ref)
        );
        assertTrue(turned24.getMessage().contains("between 18 and 23"));

        Student existing = new Student();
        existing.setId(1);
        existing.setEnrollmentNo("25CI2110111");
        when(studentRepository.findById(1)).thenReturn(Optional.of(existing));

        StudentProfileRequestDTO profileReq = new StudentProfileRequestDTO();
        profileReq.setFullName("Dishika Patel");
        profileReq.setEmail("dishika@example.com");
        profileReq.setMobileNo("9876543210");
        profileReq.setDateOfBirth("2018-01-01");

        IllegalArgumentException serviceEx = assertThrows(IllegalArgumentException.class, () ->
                studentService.updateStudent(1, profileReq)
        );
        assertTrue(serviceEx.getMessage().contains("between 18 and 23"));
    }
}
