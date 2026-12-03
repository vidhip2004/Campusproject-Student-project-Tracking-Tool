package com.campus.campus_backend.util;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility for generating, normalizing, and validating standardized enrollment numbers:
 * {YY}CI2110{NNN} (e.g. 26CI2110001, 26CI2110093, 26CI2110117).
 */
public final class EnrollmentUtil {

    public static final String INSTITUTE_CODE = "CI";
    public static final String COURSE_CODE = "2110";
    private static final Pattern ACADEMIC_YEAR_PATTERN = Pattern.compile("^(\\d{4})(?:-(\\d{4}))?$");
    private static final Pattern ACADEMIC_YEAR_RANGE_PATTERN = Pattern.compile("^(\\d{4})-(\\d{4})$");
    private static final Pattern SEMESTER_PATTERN = Pattern.compile("^Sem\\s*([1-9]\\d*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FULL_ENROLLMENT_PATTERN = Pattern.compile("^(\\d{2}CI2110)(\\d+)$");
    private static final Pattern SERIES_PATTERN = Pattern.compile("^\\d{3,6}$");

    private EnrollmentUtil() {
    }

    /**
     * Returns expected academic year duration in years based on department (BCA = 3 years, others = 2 years).
     */
    public static int getExpectedDurationYears(String department) {
        if (department != null && department.trim().equalsIgnoreCase("BCA")) {
            return 3;
        }
        return 2;
    }

    /**
     * Returns maximum allowed semester count based on department (BCA = 6, others = 4).
     */
    public static int getMaxSemester(String department) {
        if (department != null && department.trim().equalsIgnoreCase("BCA")) {
            return 6;
        }
        return 4;
    }

    /**
     * Validates and normalizes semester (e.g. "Sem 1" .. "Sem 6" for BCA, "Sem 1" .. "Sem 4" otherwise).
     */
    public static String validateSemesterForDepartment(String sem, String department) {
        if (department == null || department.trim().isEmpty()) {
            throw new IllegalArgumentException("Department is required.");
        }
        if (sem == null || sem.trim().isEmpty()) {
            throw new IllegalArgumentException("Semester is required.");
        }

        String cleanDepartment = department.trim();
        String cleanSem = sem.trim();
        Matcher matcher = SEMESTER_PATTERN.matcher(cleanSem);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Semester must be in 'Sem X' format (e.g., Sem 1).");
        }

        int semNumber = Integer.parseInt(matcher.group(1));
        int maxSem = getMaxSemester(cleanDepartment);
        if (semNumber < 1 || semNumber > maxSem) {
            throw new IllegalArgumentException(
                    "For " + cleanDepartment + " department, valid semesters are Sem 1 to Sem " + maxSem + "."
            );
        }

        return "Sem " + semNumber;
    }

    /**
     * Validates that academicYear matches the expected span for the student's department.
     */
    public static String validateAcademicYearForDepartment(String academicYear, String department) {
        if (department == null || department.trim().isEmpty()) {
            throw new IllegalArgumentException("Department is required.");
        }
        if (academicYear == null || academicYear.trim().isEmpty()) {
            throw new IllegalArgumentException("Academic year is required.");
        }

        String cleanDepartment = department.trim();
        String cleanYear = academicYear.trim();
        Matcher matcher = ACADEMIC_YEAR_RANGE_PATTERN.matcher(cleanYear);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Academic year must be in YYYY-YYYY format (e.g., 2025-2028).");
        }

        int startYear = Integer.parseInt(matcher.group(1));
        int endYear = Integer.parseInt(matcher.group(2));
        int expectedDuration = getExpectedDurationYears(cleanDepartment);

        if (endYear - startYear != expectedDuration) {
            String example = startYear + "-" + (startYear + expectedDuration);
            throw new IllegalArgumentException(
                    "For " + cleanDepartment + " department, academic year period must be "
                            + expectedDuration + " years (e.g., " + example + ")."
            );
        }

        return cleanYear;
    }

    /**
     * Derives the fixed prefix (e.g. "26CI2110") from academicYear (e.g. "2026-2028").
     */
    public static String derivePrefix(String academicYear) {
        if (academicYear == null || academicYear.trim().isEmpty()) {
            return null;
        }
        Matcher matcher = ACADEMIC_YEAR_PATTERN.matcher(academicYear.trim());
        if (!matcher.matches()) {
            return null;
        }
        String startYear = matcher.group(1);
        String shortYear = startYear.substring(2, 4);
        return shortYear + INSTITUTE_CODE + COURSE_CODE;
    }

    /**
     * Extracts the prefix (e.g. "26CI2110") from an existing full enrollment number if it matches.
     */
    public static String extractPrefixFromEnrollment(String enrollmentNo) {
        if (enrollmentNo == null) {
            return null;
        }
        String compact = enrollmentNo.trim().replaceAll("[\\s-]+", "").toUpperCase();
        Matcher matcher = FULL_ENROLLMENT_PATTERN.matcher(compact);
        return matcher.matches() ? matcher.group(1) : null;
    }

    /**
     * Normalizes and validates either a series ("001", "093", "117") or a full enrollment ("26CI2110093")
     * against the expected prefix (e.g. "26CI2110").
     */
    public static String normalizeAndValidate(String rawEnrollment, String academicYear, String fallbackPrefix) {
        if (rawEnrollment == null || rawEnrollment.trim().isEmpty()) {
            throw new IllegalArgumentException("Enrollment number is required.");
        }

        String expectedPrefix = derivePrefix(academicYear);
        if (expectedPrefix == null && fallbackPrefix != null && !fallbackPrefix.isBlank()) {
            expectedPrefix = fallbackPrefix.trim().toUpperCase();
        }
        if (expectedPrefix == null) {
            throw new IllegalArgumentException("Valid academic year (e.g. 2026-2028) is required to build the enrollment number.");
        }

        String compact = rawEnrollment.trim().replaceAll("[\\s-]+", "").toUpperCase();
        String seriesPart;

        Matcher fullMatcher = FULL_ENROLLMENT_PATTERN.matcher(compact);
        if (fullMatcher.matches()) {
            String providedPrefix = fullMatcher.group(1);
            if (!expectedPrefix.equals(providedPrefix)) {
                throw new IllegalArgumentException(
                        "Enrollment number must start with " + expectedPrefix + " (for example, " + expectedPrefix + "001)."
                );
            }
            seriesPart = fullMatcher.group(2);
        } else if (compact.matches("^\\d+$")) {
            seriesPart = compact;
        } else {
            throw new IllegalArgumentException(
                    "Invalid enrollment number. Enter only the numeric series (e.g., 001, 093, 117) for " + expectedPrefix + "."
            );
        }

        long numericValue;
        try {
            numericValue = Long.parseLong(seriesPart);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Enrollment series must contain valid digits starting from 001.");
        }

        if (numericValue < 1) {
            throw new IllegalArgumentException("Enrollment number series must start from 001 (000 is not allowed).");
        }

        if (seriesPart.length() < 3) {
            seriesPart = String.format("%03d", numericValue);
        }

        if (!SERIES_PATTERN.matcher(seriesPart).matches()) {
            throw new IllegalArgumentException("Enrollment series must be between 3 and 6 digits (e.g., 001, 093, 117).");
        }

        return expectedPrefix + seriesPart;
    }

    public static final int MIN_STUDENT_AGE = 18;
    public static final int MAX_STUDENT_AGE = 23;

    /**
     * Validates an optional student Date of Birth (YYYY-MM-DD) ensuring the student's age is between 18 and 23 years.
     */
    public static String validateDateOfBirth(String dateOfBirth) {
        return validateDateOfBirth(dateOfBirth, LocalDate.now());
    }

    public static String validateDateOfBirth(String dateOfBirth, LocalDate referenceDate) {
        if (dateOfBirth == null || dateOfBirth.trim().isEmpty()) {
            return "";
        }
        String cleanDob = dateOfBirth.trim();
        LocalDate dob;
        try {
            dob = LocalDate.parse(cleanDob);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Date of birth must be a valid date in YYYY-MM-DD format.");
        }

        LocalDate today = referenceDate != null ? referenceDate : LocalDate.now();
        LocalDate maxAllowedDob = today.minusYears(MIN_STUDENT_AGE);
        LocalDate minAllowedDob = today.minusYears(MAX_STUDENT_AGE + 1).plusDays(1);

        if (dob.isAfter(today)) {
            throw new IllegalArgumentException("Date of birth cannot be in the future.");
        }

        int age = Period.between(dob, today).getYears();
        if (dob.isAfter(maxAllowedDob) || dob.isBefore(minAllowedDob) || age < MIN_STUDENT_AGE || age > MAX_STUDENT_AGE) {
            throw new IllegalArgumentException(
                    "Student age must be between " + MIN_STUDENT_AGE + " and " + MAX_STUDENT_AGE
                            + " years (" + minAllowedDob + " to " + maxAllowedDob + ")."
            );
        }

        return dob.toString();
    }
}
