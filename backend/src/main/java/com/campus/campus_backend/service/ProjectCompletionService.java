package com.campus.campus_backend.service;

import com.campus.campus_backend.entity.MentorAssignment;
import com.campus.campus_backend.entity.Student;
import com.campus.campus_backend.entity.SubmitProposal;
import com.campus.campus_backend.entity.WeeklyProgress;
import com.campus.campus_backend.entity.WeeklyReview;
import com.campus.campus_backend.repository.MentorAssignmentRepository;
import com.campus.campus_backend.repository.SubmitProposalRepository;
import com.campus.campus_backend.repository.WeeklyProgressRepository;
import com.campus.campus_backend.repository.WeeklyReviewRepository;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Resolves and synchronizes project completion status when all 6 weekly submissions are approved.
 */
@Service
public class ProjectCompletionService {

    private static final int REQUIRED_WEEK_COUNT = 6;

    private final WeeklyProgressRepository weeklyProgressRepository;
    private final WeeklyReviewRepository weeklyReviewRepository;
    private final SubmitProposalRepository submitProposalRepository;
    private final MentorAssignmentRepository mentorAssignmentRepository;

    public ProjectCompletionService(
            WeeklyProgressRepository weeklyProgressRepository,
            WeeklyReviewRepository weeklyReviewRepository,
            SubmitProposalRepository submitProposalRepository,
            MentorAssignmentRepository mentorAssignmentRepository
    ) {
        this.weeklyProgressRepository = weeklyProgressRepository;
        this.weeklyReviewRepository = weeklyReviewRepository;
        this.submitProposalRepository = submitProposalRepository;
        this.mentorAssignmentRepository = mentorAssignmentRepository;
    }

    public boolean areAllSixWeeksApproved(Integer studentId) {
        if (studentId == null) {
            return false;
        }
        List<WeeklyProgress> progressList = weeklyProgressRepository.findByStudentId(studentId);
        if (progressList == null || progressList.isEmpty()) {
            return false;
        }

        Set<Integer> approvedWeeks = new HashSet<>();
        for (WeeklyProgress wp : progressList) {
            int weekNum = extractWeekNumber(wp.getWeek());
            if (weekNum < 1 || weekNum > REQUIRED_WEEK_COUNT) {
                continue;
            }
            if (isApproved(wp)) {
                approvedWeeks.add(weekNum);
            }
        }
        return approvedWeeks.size() == REQUIRED_WEEK_COUNT;
    }

    public boolean hasCompletedAllSixWeeks(Student student, SubmitProposal proposal) {
        if (student == null || student.getId() == null) {
            return false;
        }
        if (areAllSixWeeksApproved(student.getId())) {
            return true;
        }
        // If student is a group member (member 2/3) with no separate weekly entries, check group lead
        if (proposal != null && proposal.getStudent() != null
                && proposal.getStudent().getId() != null
                && !proposal.getStudent().getId().equals(student.getId())) {
            List<WeeklyProgress> ownRows = weeklyProgressRepository.findByStudentId(student.getId());
            if (ownRows == null || ownRows.isEmpty()) {
                return areAllSixWeeksApproved(proposal.getStudent().getId());
            }
        }
        return false;
    }

    public String resolveStudentProjectStatus(Student student, SubmitProposal proposal) {
        if (hasCompletedAllSixWeeks(student, proposal)) {
            return "Completed";
        }
        if (proposal == null) {
            return "Not Submitted";
        }
        if (proposal.getStatus() == null || proposal.getStatus().trim().isEmpty()) {
            return "Submitted";
        }
        return proposal.getStatus();
    }

    public void syncCompletionStatusForStudent(Student student) {
        if (student == null || student.getId() == null) {
            return;
        }
        if (!areAllSixWeeksApproved(student.getId())) {
            return;
        }

        List<SubmitProposal> proposals = submitProposalRepository.findAllByStudentId(student.getId());
        if (proposals != null) {
            for (SubmitProposal proposal : proposals) {
                if (!"Completed".equalsIgnoreCase(proposal.getStatus())) {
                    proposal.setStatus("Completed");
                    submitProposalRepository.save(proposal);
                }
            }
        }

        List<MentorAssignment> assignments = mentorAssignmentRepository.findByStudent_Id(student.getId());
        if (assignments != null) {
            for (MentorAssignment assignment : assignments) {
                if (!"Completed".equalsIgnoreCase(assignment.getStatus())) {
                    assignment.setStatus("Completed");
                    mentorAssignmentRepository.save(assignment);
                }
            }
        }
    }

    private boolean isApproved(WeeklyProgress wp) {
        String status = wp.getStatus();
        if (status != null && !status.trim().isEmpty()) {
            return "Approved".equalsIgnoreCase(status.trim());
        }
        if (wp.getProgressId() != null) {
            return weeklyReviewRepository.findByProgressId(wp.getProgressId())
                    .map(WeeklyReview::getReviewStatus)
                    .map(s -> "Approved".equalsIgnoreCase(s.trim()))
                    .orElse(false);
        }
        return false;
    }

    private int extractWeekNumber(String week) {
        if (week == null) {
            return -1;
        }
        String digits = week.replaceAll("\\D+", "");
        if (digits.isEmpty()) {
            return -1;
        }
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
