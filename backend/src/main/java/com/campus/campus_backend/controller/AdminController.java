package com.campus.campus_backend.controller;

import com.campus.campus_backend.dto.adminLogin.*;
import com.campus.campus_backend.service.AdminService;
import com.campus.campus_backend.dto.dashboard.AdminDashboardDTO;
import com.campus.campus_backend.entity.SubmitProposal;
import com.campus.campus_backend.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "http://localhost:5173")
public class AdminController {

    private final AdminService adminService;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final SubmitProposalRepository submitProposalRepository;
    private final MentorAssignmentRepository mentorAssignmentRepository;
    private final WeeklyProgressRepository weeklyProgressRepository;
    private final WeeklyReviewRepository weeklyReviewRepository;

    public AdminController(
            AdminService adminService,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            SubmitProposalRepository submitProposalRepository,
            MentorAssignmentRepository mentorAssignmentRepository,
            WeeklyProgressRepository weeklyProgressRepository,
            WeeklyReviewRepository weeklyReviewRepository
    ) {
        this.adminService = adminService;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.submitProposalRepository = submitProposalRepository;
        this.mentorAssignmentRepository = mentorAssignmentRepository;
        this.weeklyProgressRepository = weeklyProgressRepository;
        this.weeklyReviewRepository = weeklyReviewRepository;
    }


    // =========================================================
    // LOGIN
    // =========================================================

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequestDTO request) {

        return adminService.login(request);
    }


    // =========================================================
    // RESET PASSWORD
    // =========================================================

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(
            @RequestBody ResetPasswordRequestDTO request) {

        return adminService.resetPassword(request);
    }

    // =========================================================
    // DASHBOARD STATS
    // =========================================================

    @GetMapping("/dashboard-stats")
    public ResponseEntity<AdminDashboardDTO> getDashboardStats() {
        long totalStudents = studentRepository.count();
        long totalFaculty = facultyRepository.count();
        long totalProjects = submitProposalRepository.count();

        List<SubmitProposal> allProposals = submitProposalRepository.findAll();
        long pendingApprovals = allProposals
                .stream()
                .filter(p -> p.getStatus() == null || p.getStatus().trim().isEmpty() || p.getStatus().equalsIgnoreCase("Pending"))
                .count();

        long completedProjects = allProposals
                .stream()
                .filter(p -> p.getStatus() != null && (p.getStatus().equalsIgnoreCase("Approved") || p.getStatus().equalsIgnoreCase("Completed")))
                .count();

        long inProgressProjects = allProposals
                .stream()
                .filter(p -> p.getStatus() != null && (p.getStatus().equalsIgnoreCase("Changes Requested") || p.getStatus().equalsIgnoreCase("In Progress")))
                .count();

        long unsubmittedCount = Math.max(0, totalStudents - allProposals.size());
        long pendingCount = pendingApprovals + unsubmittedCount;

        AdminDashboardDTO dto = new AdminDashboardDTO(
                totalStudents,
                totalFaculty,
                totalProjects,
                pendingApprovals
        );

        long mentorAssignedCount = mentorAssignmentRepository.count();
        List<com.campus.campus_backend.entity.WeeklyProgress> allWeekly = weeklyProgressRepository.findAll();
        List<com.campus.campus_backend.entity.WeeklyReview> allReviews = weeklyReviewRepository.findAll();
        long totalWeeklyProgressCount = allWeekly.size();

        dto.setAssignedStudents(mentorAssignedCount > 0 ? mentorAssignedCount : totalStudents);
        dto.setMentorAssignments(mentorAssignedCount > 0 ? mentorAssignedCount : totalProjects);
        dto.setReports(totalWeeklyProgressCount);

        // 1. DYNAMIC PROJECT STATUS DATA
        List<AdminDashboardDTO.ProjectStatusItem> statusList = new ArrayList<>();
        statusList.add(new AdminDashboardDTO.ProjectStatusItem("Completed", completedProjects));
        statusList.add(new AdminDashboardDTO.ProjectStatusItem("In Progress", inProgressProjects));
        statusList.add(new AdminDashboardDTO.ProjectStatusItem("Pending / Unassigned", pendingCount));
        dto.setProjectStatusData(statusList);

        // 2. DYNAMIC STUDENTS BY MENTOR
        Map<String, Long> mentorMap = new java.util.LinkedHashMap<>();
        facultyRepository.findAll().forEach(f -> mentorMap.put(f.getFacultyName(), 0L));

        for (var ma : mentorAssignmentRepository.findAll()) {
            if (ma.getMentor() != null && !ma.getMentor().trim().isEmpty()) {
                String mName = ma.getMentor().trim();
                mentorMap.put(mName, mentorMap.getOrDefault(mName, 0L) + 1);
            }
        }

        List<AdminDashboardDTO.MentorDataItem> mentorItems = mentorMap.entrySet().stream()
                .map(e -> new AdminDashboardDTO.MentorDataItem(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
        dto.setMentorData(mentorItems);

        // 3. DYNAMIC WEEKLY PROGRESS BREAKDOWN (Weeks 1..6 plus any extra weeks)
        Map<Integer, com.campus.campus_backend.entity.WeeklyReview> reviewMap = allReviews.stream()
                .collect(Collectors.toMap(
                        com.campus.campus_backend.entity.WeeklyReview::getProgressId,
                        r -> r,
                        (r1, r2) -> r1
                ));

        int maxWeekNum = allWeekly.stream()
                .mapToInt(w -> extractWeekNumber(w.getWeek()))
                .filter(n -> n > 0 && n < 999)
                .max()
                .orElse(6);
        int totalWeeks = Math.max(6, maxWeekNum);

        List<AdminDashboardDTO.WeeklyProgressItem> weeklyList = new ArrayList<>();
        for (int i = 1; i <= totalWeeks; i++) {
            String wk = "Week " + i;
            String wkShort = "W" + i;
            List<com.campus.campus_backend.entity.WeeklyProgress> listForWk = allWeekly.stream()
                    .filter(w -> w.getWeek() != null &&
                            (w.getWeek().trim().equalsIgnoreCase(wk) || w.getWeek().trim().equalsIgnoreCase(wkShort)))
                    .collect(Collectors.toList());

            long totalWk = listForWk.size();
            long approvedWk = listForWk.stream()
                    .filter(w -> {
                        var rev = reviewMap.get(w.getProgressId());
                        String s = rev != null && rev.getReviewStatus() != null ? rev.getReviewStatus() : w.getStatus();
                        return s != null && s.equalsIgnoreCase("Approved");
                    })
                    .count();

            long needsImpWk = listForWk.stream()
                    .filter(w -> {
                        var rev = reviewMap.get(w.getProgressId());
                        String s = rev != null && rev.getReviewStatus() != null ? rev.getReviewStatus() : w.getStatus();
                        return s != null && (s.equalsIgnoreCase("Needs Improvement") || s.equalsIgnoreCase("CHANGES_REQUESTED"));
                    })
                    .count();

            long pendingWk = Math.max(0, totalWk - approvedWk - needsImpWk);

            weeklyList.add(new AdminDashboardDTO.WeeklyProgressItem(wk, totalWk, approvedWk, needsImpWk, pendingWk));
        }
        dto.setWeeklyProgressData(weeklyList);

        // 4. DYNAMIC MONTHLY REPORTS DATA (Rolling 6-month window from live timestamps)
        java.time.format.DateTimeFormatter monthFmt = java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.ENGLISH);
        java.time.YearMonth currentYm = java.time.YearMonth.now();
        Map<String, Long> monthlyCounts = new java.util.LinkedHashMap<>();
        for (int offset = 5; offset >= 0; offset--) {
            monthlyCounts.put(currentYm.minusMonths(offset).format(monthFmt), 0L);
        }

        for (var wp : allWeekly) {
            var rev = reviewMap.get(wp.getProgressId());
            java.time.LocalDateTime ts = wp.getSubmittedAt() != null
                    ? wp.getSubmittedAt()
                    : (rev != null && rev.getReviewedAt() != null ? rev.getReviewedAt() : java.time.LocalDateTime.now());
            String mName = ts.format(monthFmt);
            monthlyCounts.put(mName, monthlyCounts.getOrDefault(mName, 0L) + 1);
        }

        List<AdminDashboardDTO.ReportDataItem> reportItems = monthlyCounts.entrySet().stream()
                .map(e -> new AdminDashboardDTO.ReportDataItem(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
        dto.setReportData(reportItems);

        return ResponseEntity.ok(dto);
    }

    // =========================================================
    // ADMIN - ALL WEEKLY PROGRESS REPORTS (LIVE, ACROSS ALL STUDENTS)
    // =========================================================

    private record AdminWeeklyContext(
            Map<Integer, com.campus.campus_backend.entity.WeeklyReview> reviewMap,
            Map<Integer, SubmitProposal> proposalByStudent,
            Map<Integer, com.campus.campus_backend.entity.MentorAssignment> mentorByStudent
    ) {}

    private AdminWeeklyContext loadAdminWeeklyContext() {
        Map<Integer, com.campus.campus_backend.entity.WeeklyReview> reviewMap = weeklyReviewRepository.findAll().stream()
                .collect(Collectors.toMap(
                        com.campus.campus_backend.entity.WeeklyReview::getProgressId,
                        r -> r,
                        (r1, r2) -> r1
                ));

        Map<String, Integer> studentIdByEnrollment = new java.util.HashMap<>();
        for (var s : studentRepository.findAll()) {
            if (s.getId() != null && s.getEnrollmentNo() != null && !s.getEnrollmentNo().isBlank()) {
                studentIdByEnrollment.put(s.getEnrollmentNo().trim().toLowerCase(), s.getId());
            }
        }

        Map<Integer, SubmitProposal> proposalByStudent = new java.util.HashMap<>();
        for (SubmitProposal p : submitProposalRepository.findAll()) {
            if (p.getStudent() != null && p.getStudent().getId() != null) {
                proposalByStudent.put(p.getStudent().getId(), p);
            }
            if (p.getMember2Enrollment() != null && !p.getMember2Enrollment().isBlank()) {
                Integer m2Id = studentIdByEnrollment.get(p.getMember2Enrollment().trim().toLowerCase());
                if (m2Id != null) proposalByStudent.putIfAbsent(m2Id, p);
            }
            if (p.getMember3Enrollment() != null && !p.getMember3Enrollment().isBlank()) {
                Integer m3Id = studentIdByEnrollment.get(p.getMember3Enrollment().trim().toLowerCase());
                if (m3Id != null) proposalByStudent.putIfAbsent(m3Id, p);
            }
        }

        Map<Integer, com.campus.campus_backend.entity.MentorAssignment> mentorByStudent = new java.util.HashMap<>();
        for (var ma : mentorAssignmentRepository.findAll()) {
            if (ma.getStudent() != null && ma.getStudent().getId() != null) {
                mentorByStudent.put(ma.getStudent().getId(), ma);
            }
        }

        return new AdminWeeklyContext(reviewMap, proposalByStudent, mentorByStudent);
    }

    private Map<String, Object> buildAdminWeeklyProgressRow(
            com.campus.campus_backend.entity.WeeklyProgress wp,
            AdminWeeklyContext context
    ) {
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        var st = wp.getStudent();
        Integer stId = st != null ? st.getId() : null;
        SubmitProposal prop = stId != null ? context.proposalByStudent().get(stId) : null;
        var ma = stId != null ? context.mentorByStudent().get(stId) : null;
        var rev = context.reviewMap().get(wp.getProgressId());

        String progressStatus = normalizeWeeklyReviewStatus(wp.getStatus());
        String reviewStatus = rev != null ? normalizeWeeklyReviewStatus(rev.getReviewStatus()) : null;
        String effectiveStatus;
        if (progressStatus != null) {
            if ("Submitted".equals(progressStatus)
                    && reviewStatus != null
                    && !"Submitted".equals(reviewStatus)
                    && wp.getUpdatedAt() != null
                    && rev.getReviewedAt() != null
                    && !wp.getUpdatedAt().isAfter(rev.getReviewedAt())) {
                effectiveStatus = reviewStatus;
            } else {
                effectiveStatus = progressStatus;
            }
        } else {
            effectiveStatus = reviewStatus != null ? reviewStatus : "Submitted";
        }

        String guide = (ma != null && ma.getMentor() != null && !ma.getMentor().isBlank())
                ? ma.getMentor()
                : (prop != null && prop.getGuideName() != null ? prop.getGuideName() : "Not Assigned");

        String projectTitle = (wp.getProjectTitle() != null && !wp.getProjectTitle().isBlank() && !"Project".equalsIgnoreCase(wp.getProjectTitle()))
                ? wp.getProjectTitle()
                : (prop != null && prop.getProjectTitle() != null ? prop.getProjectTitle()
                : (ma != null && ma.getProject() != null ? ma.getProject() : "Untitled Project"));

        row.put("progressId", wp.getProgressId());
        row.put("studentId", stId);
        row.put("studentName", st != null && st.getFullName() != null ? st.getFullName() : "Student");
        row.put("enrollmentNo", st != null && st.getEnrollmentNo() != null ? st.getEnrollmentNo() : "-");
        row.put("department", st != null && st.getDepartment() != null ? st.getDepartment() : (ma != null && ma.getDepartment() != null ? ma.getDepartment() : "-"));
        row.put("groupNumber", ma != null && ma.getGroupNumber() != null ? "GRP-" + ma.getGroupNumber() : (prop != null ? "PRJ-" + prop.getProposalId() : "-"));
        row.put("projectName", projectTitle);
        row.put("projectTitle", projectTitle);
        row.put("guideName", guide);
        row.put("week", wp.getWeek());
        row.put("progressTitle", wp.getProgressTitle());
        row.put("workCompleted", wp.getWorkCompleted());
        row.put("status", effectiveStatus);
        row.put("reviewStatus", effectiveStatus);
        row.put("percentage", wp.getPercentage() != null ? wp.getPercentage() : 0);
        row.put("challenges", wp.getChallenges());
        row.put("nextPlan", wp.getNextPlan());
        row.put("fileName", wp.getFileName());
        row.put("facultyFeedback", rev != null ? rev.getFacultyFeedback() : null);
        row.put("submittedAt", wp.getSubmittedAt());
        row.put("updatedAt", wp.getUpdatedAt());
        row.put("reviewedAt", rev != null ? rev.getReviewedAt() : null);
        return row;
    }

    @GetMapping("/weekly-progress")
    public ResponseEntity<List<Map<String, Object>>> getAllWeeklyProgressForAdmin() {
        List<com.campus.campus_backend.entity.WeeklyProgress> allWeekly = weeklyProgressRepository.findAll();
        AdminWeeklyContext context = loadAdminWeeklyContext();

        List<Map<String, Object>> result = allWeekly.stream()
                .sorted((a, b) -> {
                    int wA = extractWeekNumber(a.getWeek());
                    int wB = extractWeekNumber(b.getWeek());
                    if (wA != wB) return Integer.compare(wB, wA);
                    return Integer.compare(
                            b.getProgressId() != null ? b.getProgressId() : 0,
                            a.getProgressId() != null ? a.getProgressId() : 0
                    );
                })
                .map(wp -> buildAdminWeeklyProgressRow(wp, context))
                .collect(Collectors.toList());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/weekly-progress/students")
    public ResponseEntity<List<Map<String, Object>>> getGroupedWeeklyProgressForAdmin() {
        List<com.campus.campus_backend.entity.WeeklyProgress> allWeekly = weeklyProgressRepository.findAll();
        AdminWeeklyContext context = loadAdminWeeklyContext();

        Map<Integer, List<com.campus.campus_backend.entity.WeeklyProgress>> groupedByStudent = new java.util.LinkedHashMap<>();
        for (var wp : allWeekly) {
            Integer studentKey = (wp.getStudent() != null && wp.getStudent().getId() != null)
                    ? wp.getStudent().getId()
                    : -(wp.getProgressId() != null ? wp.getProgressId() : 0);
            groupedByStudent.computeIfAbsent(studentKey, k -> new ArrayList<>()).add(wp);
        }

        List<Map<String, Object>> groups = new ArrayList<>();
        for (var entry : groupedByStudent.entrySet()) {
            List<com.campus.campus_backend.entity.WeeklyProgress> studentReports = entry.getValue().stream()
                    .sorted((a, b) -> {
                        int wA = extractWeekNumber(a.getWeek());
                        int wB = extractWeekNumber(b.getWeek());
                        if (wA != wB) return Integer.compare(wA, wB);
                        return Integer.compare(
                                a.getProgressId() != null ? a.getProgressId() : 0,
                                b.getProgressId() != null ? b.getProgressId() : 0
                        );
                    })
                    .collect(Collectors.toList());

            Map<String, Map<String, Object>> reportsByWeek = new java.util.LinkedHashMap<>();
            for (var wp : studentReports) {
                Map<String, Object> row = buildAdminWeeklyProgressRow(wp, context);
                String weekKey = (wp.getWeek() != null && !wp.getWeek().isBlank()) ? wp.getWeek().trim() : "Week";
                reportsByWeek.put(weekKey, row);
            }

            if (reportsByWeek.isEmpty()) continue;

            List<String> availableWeeks = new ArrayList<>(reportsByWeek.keySet());
            String defaultWeek = availableWeeks.get(availableWeeks.size() - 1);
            Map<String, Object> selectedReport = reportsByWeek.get(defaultWeek);

            Map<String, Object> group = new java.util.LinkedHashMap<>();
            group.put("studentId", selectedReport.get("studentId"));
            group.put("studentName", selectedReport.get("studentName"));
            group.put("enrollmentNo", selectedReport.get("enrollmentNo"));
            group.put("department", selectedReport.get("department"));
            group.put("groupNumber", selectedReport.get("groupNumber"));
            group.put("projectName", selectedReport.get("projectName"));
            group.put("projectTitle", selectedReport.get("projectTitle"));
            group.put("guideName", selectedReport.get("guideName"));
            group.put("availableWeeks", availableWeeks);
            group.put("defaultWeek", defaultWeek);
            group.put("selectedReport", selectedReport);
            group.put("reportsByWeek", reportsByWeek);
            groups.add(group);
        }

        groups.sort((a, b) -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> repA = (Map<String, Object>) a.get("selectedReport");
            @SuppressWarnings("unchecked")
            Map<String, Object> repB = (Map<String, Object>) b.get("selectedReport");
            int wA = extractWeekNumber(repA != null ? (String) repA.get("week") : null);
            int wB = extractWeekNumber(repB != null ? (String) repB.get("week") : null);
            if (wA != wB) return Integer.compare(wB, wA);
            Integer idA = repA != null && repA.get("progressId") instanceof Integer ? (Integer) repA.get("progressId") : 0;
            Integer idB = repB != null && repB.get("progressId") instanceof Integer ? (Integer) repB.get("progressId") : 0;
            return Integer.compare(idB, idA);
        });

        return ResponseEntity.ok(groups);
    }

    @GetMapping("/weekly-progress/student/{studentId}")
    public ResponseEntity<?> getStudentWeeklyProgressForAdmin(
            @PathVariable Integer studentId,
            @RequestParam(required = false) String week
    ) {
        List<com.campus.campus_backend.entity.WeeklyProgress> studentReports = weeklyProgressRepository.findByStudentId(studentId);
        AdminWeeklyContext context = loadAdminWeeklyContext();

        if (week != null && !week.isBlank()) {
            String targetWeek = week.trim();
            int targetWeekNum = extractWeekNumber(targetWeek);
            var matched = studentReports.stream()
                    .filter(wp -> wp.getWeek() != null && (
                            wp.getWeek().trim().equalsIgnoreCase(targetWeek)
                            || (targetWeekNum < 999 && extractWeekNumber(wp.getWeek()) == targetWeekNum)
                    ))
                    .reduce((first, second) -> second)
                    .orElse(null);

            if (matched == null) {
                return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND)
                        .body(Map.of("message", "Weekly progress not found for student and selected week."));
            }

            return ResponseEntity.ok(buildAdminWeeklyProgressRow(matched, context));
        }

        List<Map<String, Object>> rows = studentReports.stream()
                .sorted((a, b) -> {
                    int wA = extractWeekNumber(a.getWeek());
                    int wB = extractWeekNumber(b.getWeek());
                    if (wA != wB) return Integer.compare(wA, wB);
                    return Integer.compare(
                            a.getProgressId() != null ? a.getProgressId() : 0,
                            b.getProgressId() != null ? b.getProgressId() : 0
                    );
                })
                .map(wp -> buildAdminWeeklyProgressRow(wp, context))
                .collect(Collectors.toList());

        return ResponseEntity.ok(rows);
    }

    private String normalizeWeeklyReviewStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return null;
        }
        String trimmed = rawStatus.trim();
        if ("Approved".equalsIgnoreCase(trimmed)) {
            return "Approved";
        }
        if ("Needs Improvement".equalsIgnoreCase(trimmed) || "Changes Requested".equalsIgnoreCase(trimmed)) {
            return "Needs Improvement";
        }
        if ("Submitted".equalsIgnoreCase(trimmed)) {
            return "Submitted";
        }
        return null;
    }

    private int extractWeekNumber(String week) {
        if (week == null) return 999;
        String digits = week.replaceAll("\\D+", "");
        if (digits.isEmpty()) return 999;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 999;
        }
    }
}