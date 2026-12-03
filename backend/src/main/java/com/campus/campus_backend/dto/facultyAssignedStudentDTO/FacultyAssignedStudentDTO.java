package com.campus.campus_backend.dto.facultyAssignedStudentDTO;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FacultyAssignedStudentDTO {

    private Integer id;
    private String name;
    private String enrollment;
    private String department;
    private String project;
    private Integer progress;
    private String status;
    private List<WeeklySubmissionDateDTO> weeklySubmissions = new ArrayList<>();

    public FacultyAssignedStudentDTO() {
    }

    public FacultyAssignedStudentDTO(
            Integer id,
            String name,
            String enrollment,
            String department,
            String project,
            Integer progress,
            String status
    ) {
        this.id = id;
        this.name = name;
        this.enrollment = enrollment;
        this.department = department;
        this.project = project;
        this.progress = progress;
        this.status = status;
    }

    public FacultyAssignedStudentDTO(
            Integer id,
            String name,
            String enrollment,
            String department,
            String project,
            Integer progress,
            String status,
            List<WeeklySubmissionDateDTO> weeklySubmissions
    ) {
        this(id, name, enrollment, department, project, progress, status);
        this.weeklySubmissions = weeklySubmissions != null ? weeklySubmissions : new ArrayList<>();
    }

    public static class WeeklySubmissionDateDTO {
        private String week;
        private String status;
        private Integer percentage;
        private LocalDateTime submittedAt;
        private LocalDateTime updatedAt;

        public WeeklySubmissionDateDTO() {
        }

        public WeeklySubmissionDateDTO(
                String week,
                String status,
                Integer percentage,
                LocalDateTime submittedAt,
                LocalDateTime updatedAt
        ) {
            this.week = week;
            this.status = status;
            this.percentage = percentage;
            this.submittedAt = submittedAt;
            this.updatedAt = updatedAt;
        }

        public String getWeek() {
            return week;
        }

        public void setWeek(String week) {
            this.week = week;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Integer getPercentage() {
            return percentage;
        }

        public void setPercentage(Integer percentage) {
            this.percentage = percentage;
        }

        public LocalDateTime getSubmittedAt() {
            return submittedAt;
        }

        public void setSubmittedAt(LocalDateTime submittedAt) {
            this.submittedAt = submittedAt;
        }

        public LocalDateTime getUpdatedAt() {
            return updatedAt;
        }

        public void setUpdatedAt(LocalDateTime updatedAt) {
            this.updatedAt = updatedAt;
        }
    }

    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEnrollment() {
        return enrollment;
    }

    public String getDepartment() {
        return department;
    }

    public String getProject() {
        return project;
    }

    public Integer getProgress() {
        return progress;
    }

    public String getStatus() {
        return status;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setEnrollment(String enrollment) {
        this.enrollment = enrollment;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public void setProject(String project) {
        this.project = project;
    }

    public void setProgress(Integer progress) {
        this.progress = progress;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<WeeklySubmissionDateDTO> getWeeklySubmissions() {
        return weeklySubmissions;
    }

    public void setWeeklySubmissions(List<WeeklySubmissionDateDTO> weeklySubmissions) {
        this.weeklySubmissions = weeklySubmissions != null ? weeklySubmissions : new ArrayList<>();
    }
}