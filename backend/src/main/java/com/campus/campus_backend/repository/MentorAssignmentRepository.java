package com.campus.campus_backend.repository;

import com.campus.campus_backend.dto.mentor.MentorAssignmentProjection;
import com.campus.campus_backend.entity.MentorAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MentorAssignmentRepository
        extends JpaRepository<MentorAssignment, Long> {

    Optional<MentorAssignment> findByGroupNumber(
            Integer groupNumber
    );

    @Query(value = """
        SELECT DISTINCT
            sp.student_id AS "studentId",
            sr.full_name AS "fullName",
            ma.group_number AS "groupNumber"
        FROM submit_proposal sp
        JOIN mentor_assignments ma
            ON sp.student_id = ma.student_id
        JOIN student_register sr
            ON sp.student_id = sr.id
        """, nativeQuery = true)
    List<MentorAssignmentProjection> findStudentMentorAssignments();

    boolean existsByGroupNumber(
            Integer groupNumber
    );

    List<MentorAssignment> findByStudent_Id(
            Integer studentId
    );

    List<MentorAssignment> findAllByMentorIgnoreCase(
            String mentor
    );

    Optional<MentorAssignment> findFirstByProject(
            String project
    );
}