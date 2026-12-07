package com.campus.campus_backend.dto.weekly;

import java.util.List;
import java.util.Map;

public class StudentWeeklyProgressGroupDTO {

    private Integer studentId;
    private String studentName;
    private String projectTitle;
    private List<String> availableWeeks;
    private String defaultWeek;
    private WeeklyProgressResponseDTO selectedReport;
    private Map<String, WeeklyProgressResponseDTO> reportsByWeek;

    public Integer getStudentId() {
        return studentId;
    }

    public void setStudentId(Integer studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getProjectTitle() {
        return projectTitle;
    }

    public void setProjectTitle(String projectTitle) {
        this.projectTitle = projectTitle;
    }

    public List<String> getAvailableWeeks() {
        return availableWeeks;
    }

    public void setAvailableWeeks(List<String> availableWeeks) {
        this.availableWeeks = availableWeeks;
    }

    public String getDefaultWeek() {
        return defaultWeek;
    }

    public void setDefaultWeek(String defaultWeek) {
        this.defaultWeek = defaultWeek;
    }

    public WeeklyProgressResponseDTO getSelectedReport() {
        return selectedReport;
    }

    public void setSelectedReport(WeeklyProgressResponseDTO selectedReport) {
        this.selectedReport = selectedReport;
    }

    public Map<String, WeeklyProgressResponseDTO> getReportsByWeek() {
        return reportsByWeek;
    }

    public void setReportsByWeek(Map<String, WeeklyProgressResponseDTO> reportsByWeek) {
        this.reportsByWeek = reportsByWeek;
    }
}
