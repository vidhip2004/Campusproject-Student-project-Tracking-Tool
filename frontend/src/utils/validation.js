/**
 * Centralized Validation Utilities for Form Validation across the Project
 */

// Phone regex: Exactly 10 digits (common for Indian mobile numbers)
export const PHONE_REGEX = /^[0-9]{10}$/;

// Name regex: Letters and spaces only, min 2 chars
export const NAME_REGEX = /^[a-zA-Z\s.'-]{3,50}$/;

// 6-digit OTP regex
export const OTP_REGEX = /^[0-9]{6}$/;

// Recognized and valid Top-Level Domains (TLDs)
const VALID_TLDS = new Set([
  "com", "org", "net", "edu", "gov", "mil", "int",
  "in", "co", "io", "ai", "ac", "info", "biz", "dev", "app",
  "me", "tech", "online", "site", "store", "xyz", "pro", "tv",
  "cc", "us", "uk", "ca", "au", "de", "fr", "jp", "cn", "ru",
  "ch", "nl", "se", "no", "es", "it", "br", "za", "mx", "sg",
  "nz", "global", "cloud", "digital", "academy", "institute", "university",
  "co.in", "ac.in", "edu.in", "res.in", "gov.in", "net.in", "org.in",
  "co.uk", "ac.uk", "org.uk", "gov.uk",
  "com.au", "edu.au", "gov.au",
  "co.nz", "ac.nz"
]);

// Common domain typos that must be rejected
const COMMON_TYPO_TLDS = new Set([
  "coom", "comm", "con", "cpm", "xom", "cmo", "col", "cm", "om", "cpm"
]);

export const validateEmail = (email) => {
  if (!email || !email.trim()) {
    return "Email address is required.";
  }

  const cleanEmail = email.trim().toLowerCase();

  // Basic structural regex check
  const basicRegex = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,10}$/;
  if (!basicRegex.test(cleanEmail)) {
    return "Please enter a valid email address (e.g. name@example.com).";
  }

  // Prevent consecutive dots or dot at boundary of local part
  const [localPart, domainPart] = cleanEmail.split("@");
  if (!localPart || !domainPart) {
    return "Please enter a valid email address.";
  }

  if (localPart.startsWith(".") || localPart.endsWith(".") || localPart.includes("..")) {
    return "Email username contains invalid dot placement.";
  }

  if (domainPart.startsWith(".") || domainPart.endsWith(".") || domainPart.includes("..")) {
    return "Email domain format is invalid.";
  }

  const domainParts = domainPart.split(".");
  if (domainParts.length < 2) {
    return "Email domain must include an extension (e.g. .com).";
  }

  const tld = domainParts[domainParts.length - 1];
  const compoundTld = domainParts.length >= 3 ? domainParts.slice(-2).join(".") : "";

  // Reject common typo TLDs like coom, comm, con
  if (COMMON_TYPO_TLDS.has(tld)) {
    return `Invalid domain extension '.${tld}'. Did you mean '.com'?`;
  }

  // Check specific major email providers
  if (domainPart.startsWith("gmail.")) {
    if (domainPart !== "gmail.com") {
      return "Invalid Gmail address. Gmail addresses must end with @gmail.com.";
    }
  }

  if (domainPart.startsWith("yahoo.")) {
    if (!["yahoo.com", "yahoo.co.in", "yahoo.in", "yahoo.co.uk"].includes(domainPart)) {
      return "Invalid Yahoo address. Please use a valid Yahoo domain (e.g. @yahoo.com).";
    }
  }

  if (domainPart.startsWith("outlook.") || domainPart.startsWith("hotmail.")) {
    const validOutlook = ["outlook.com", "outlook.in", "hotmail.com", "hotmail.co.in"];
    if (!validOutlook.includes(domainPart)) {
      return `Invalid domain '${domainPart}'. Please use a valid domain (e.g. @outlook.com).`;
    }
  }

  // Check if TLD or compound TLD is valid
  const isValidTld = VALID_TLDS.has(tld) || (compoundTld && VALID_TLDS.has(compoundTld));
  if (!isValidTld) {
    return `'.${tld}' is not a valid domain extension. Please use a valid domain (e.g. .com, .in, .edu).`;
  }

  return "";
};

export const validatePhone = (phone) => {
  if (!phone || !String(phone).trim()) {
    return "Mobile number is required.";
  }
  const cleanPhone = String(phone).trim();
  if (!/^\d+$/.test(cleanPhone)) {
    return "Mobile number must contain digits only.";
  }
  if (cleanPhone.length !== 10) {
    return "Mobile number must be exactly 10 digits.";
  }
  return "";
};

export const validateFullName = (name) => {
  if (!name || !name.trim()) {
    return "Full name is required.";
  }
  if (name.trim().length < 3) {
    return "Full name must be at least 3 characters long.";
  }
  if (!/^[a-zA-Z\s.'-]+$/.test(name.trim())) {
    return "Full name should only contain letters and spaces.";
  }
  return "";
};

export const validatePassword = (password, minLength = 6) => {
  if (!password) {
    return "Password is required.";
  }
  if (password.length < minLength) {
    return `Password must be at least ${minLength} characters long.`;
  }
  return "";
};

export const ENROLLMENT_INSTITUTE_CODE = "CI";
export const ENROLLMENT_COURSE_CODE = "2110";
export const ACADEMIC_START_YEARS = [2023, 2024, 2025, 2026, 2027];

/**
 * Returns program duration in years for a department (BCA = 3 years, others = 2 years).
 */
export const getAcademicYearDuration = (department) => {
  if (department && String(department).trim().toUpperCase() === "BCA") {
    return 3;
  }
  return 2;
};

/**
 * Returns maximum semester count for a department (BCA = 6, others = 4).
 */
export const getMaxSemester = (department) => {
  if (department && String(department).trim().toUpperCase() === "BCA") {
    return 6;
  }
  return 4;
};

/**
 * Generates valid semester options for a department ("Sem 1" .. "Sem 6" for BCA, "Sem 1" .. "Sem 4" otherwise).
 */
export const getSemesterOptions = (department) => {
  if (!department || !String(department).trim()) return [];
  const maxSem = getMaxSemester(department);
  return Array.from({ length: maxSem }, (_, idx) => `Sem ${idx + 1}`);
};

/**
 * Validates semester against department limits.
 */
export const validateSemesterForDepartment = (sem, department) => {
  if (!department || !String(department).trim()) {
    return "Please select Department first.";
  }
  if (!sem || !String(sem).trim()) {
    return "Semester is required.";
  }
  const match = String(sem).trim().match(/^Sem\s*([1-9]\d*)$/i);
  if (!match) {
    return "Please select a valid semester.";
  }
  const semNum = Number.parseInt(match[1], 10);
  const maxSem = getMaxSemester(department);
  if (semNum < 1 || semNum > maxSem) {
    return `For ${department} department, valid semesters are Sem 1 to Sem ${maxSem}.`;
  }
  return "";
};

/**
 * Generates academic year options (e.g. "2025-2028" for BCA, "2025-2027" for MCA).
 */
export const getAcademicYearOptions = (department) => {
  if (!department || !String(department).trim()) return [];
  const duration = getAcademicYearDuration(department);
  return ACADEMIC_START_YEARS.map((start) => `${start}-${start + duration}`);
};

/**
 * Maps an existing academicYear's start year to the new department's span (e.g. "2025-2027" -> "2025-2028" for BCA).
 */
export const remapAcademicYearForDepartment = (currentAcademicYear, nextDepartment) => {
  if (!nextDepartment || !String(nextDepartment).trim() || !currentAcademicYear) {
    return "";
  }
  const match = String(currentAcademicYear).trim().match(/^(\d{4})-\d{4}$/);
  if (!match) return "";
  const startYear = Number.parseInt(match[1], 10);
  if (!ACADEMIC_START_YEARS.includes(startYear)) return "";
  return `${startYear}-${startYear + getAcademicYearDuration(nextDepartment)}`;
};

/**
 * Validates academicYear period against department duration.
 */
export const validateAcademicYearForDepartment = (academicYear, department) => {
  if (!department || !String(department).trim()) {
    return "Please select Department first.";
  }
  if (!academicYear || !String(academicYear).trim()) {
    return "Academic Year is required.";
  }
  const match = String(academicYear).trim().match(/^(\d{4})-(\d{4})$/);
  if (!match) {
    return "Academic Year must be in YYYY-YYYY format.";
  }
  const startYear = Number.parseInt(match[1], 10);
  const endYear = Number.parseInt(match[2], 10);
  const expectedDuration = getAcademicYearDuration(department);
  if (endYear - startYear !== expectedDuration) {
    return `For ${department} department, academic year period must be ${expectedDuration} years (e.g., ${startYear}-${startYear + expectedDuration}).`;
  }
  return "";
};

/**
 * Derives fixed enrollment prefix from academic year, e.g. "2026-2028" -> "26CI2110".
 */
export const getEnrollmentPrefix = (academicYear) => {
  if (!academicYear) return "";
  const match = String(academicYear).trim().match(/^(\d{4})(?:-\d{4})?$/);
  if (!match) return "";
  const shortYear = match[1].slice(-2);
  return `${shortYear}${ENROLLMENT_INSTITUTE_CODE}${ENROLLMENT_COURSE_CODE}`;
};

/**
 * Extracts enrollment prefix from a full enrollment number if it matches YYCI2110...
 */
export const extractEnrollmentPrefix = (enrollmentNo) => {
  if (!enrollmentNo) return "";
  const compact = String(enrollmentNo).trim().replace(/[\s-]+/g, "").toUpperCase();
  const match = compact.match(/^(\d{2}CI2110)(\d+)$/);
  return match ? match[1] : "";
};

/**
 * Sanitizes student input into digits-only series, stripping any pasted prefix (e.g. 26CI2110093 -> 093).
 */
export const sanitizeEnrollmentSeriesInput = (rawValue, prefix = "") => {
  if (!rawValue) return "";
  let cleaned = String(rawValue).trim().replace(/[\s-]+/g, "").toUpperCase();

  if (prefix && cleaned.startsWith(prefix.toUpperCase())) {
    cleaned = cleaned.slice(prefix.length);
  } else {
    const prefixMatch = cleaned.match(/^\d{2}CI2110(.*)$/i);
    if (prefixMatch) {
      cleaned = prefixMatch[1];
    }
  }

  return cleaned.replace(/\D/g, "").slice(0, 6);
};

/**
 * Pads 1-2 digit non-zero series on blur (e.g., "93" -> "093", "1" -> "001").
 */
export const formatEnrollmentSeriesOnBlur = (series) => {
  const digits = String(series || "").replace(/\D/g, "");
  if (!digits) return "";
  const num = Number.parseInt(digits, 10);
  if (Number.isNaN(num) || num < 1) return digits;
  return digits.length < 3 ? String(num).padStart(3, "0") : digits;
};

/**
 * Builds the full enrollment number (e.g. "26CI2110093").
 */
export const buildFullEnrollmentNo = (prefix, series) => {
  const cleanSeries = formatEnrollmentSeriesOnBlur(series);
  if (!prefix || !cleanSeries) return cleanSeries || "";
  return `${prefix}${cleanSeries}`;
};

/**
 * Validates the student-entered enrollment number series against the expected prefix.
 */
export const validateEnrollmentSeries = (series, prefix) => {
  if (!prefix) {
    return "Please select Academic Year first.";
  }
  const clean = String(series || "").trim();
  if (!clean) {
    return "Enrollment series number is required (e.g., 001, 093, 117).";
  }
  if (!/^\d+$/.test(clean)) {
    return "Enter digits only for enrollment series (e.g., 001, 093, 117).";
  }
  const num = Number.parseInt(clean, 10);
  if (Number.isNaN(num) || num < 1) {
    return "Enrollment series must start from 001 (000 is not allowed).";
  }
  const padded = formatEnrollmentSeriesOnBlur(clean);
  if (padded.length < 3 || padded.length > 6) {
    return "Enrollment series must be 3 to 6 digits (e.g., 001, 093, 117).";
  }
  return "";
};

// Legacy helper kept compatible while supporting series check
export const validateEnrollmentNo = (enrollmentNo, academicYear) => {
  if (!enrollmentNo || !String(enrollmentNo).trim()) {
    return "Enrollment number is required.";
  }
  if (academicYear) {
    const prefix = getEnrollmentPrefix(academicYear);
    if (!prefix) return "Please select a valid Academic Year.";
    const series = sanitizeEnrollmentSeriesInput(enrollmentNo, prefix);
    return validateEnrollmentSeries(series, prefix);
  }
  return "";
};

export const validateRequired = (value, fieldName = "This field") => {
  if (value === undefined || value === null || String(value).trim() === "") {
    return `${fieldName} is required.`;
  }
  return "";
};

export const validateOtp = (otp) => {
  if (!otp || !otp.trim()) {
    return "OTP is required.";
  }
  if (!OTP_REGEX.test(otp.trim())) {
    return "OTP must be exactly 6 numeric digits.";
  }
  return "";
};

export const MIN_STUDENT_AGE = 18;
export const MAX_STUDENT_AGE = 23;

/**
 * Computes location-agnostic calendar min/max DOB bounds for students aged 18..23.
 */
export const getDobBounds = () => {
  if (typeof globalThis.Temporal !== "undefined") {
    const today = globalThis.Temporal.Now.plainDateISO();
    return {
      maxDob: today.subtract({ years: MIN_STUDENT_AGE }).toString(),
      minDob: today.subtract({ years: MAX_STUDENT_AGE + 1 }).add({ days: 1 }).toString(),
    };
  }

  const now = new Date();
  const pad = (n) => String(n).padStart(2, "0");
  const formatYmd = (dateObj) =>
    `${dateObj.getFullYear()}-${pad(dateObj.getMonth() + 1)}-${pad(dateObj.getDate())}`;

  const shiftYears = (years, addDays = 0) => {
    const targetYear = now.getFullYear() - years;
    const month = now.getMonth() + 1;
    const maxDay = new Date(targetYear, month, 0).getDate();
    const day = Math.min(now.getDate(), maxDay);
    return formatYmd(new Date(targetYear, month - 1, day + addDays));
  };

  return {
    maxDob: shiftYears(MIN_STUDENT_AGE),
    minDob: shiftYears(MAX_STUDENT_AGE + 1, 1),
  };
};

/**
 * Validates an optional YYYY-MM-DD date of birth against 18..23 age bounds.
 */
export const validateDateOfBirth = (dob) => {
  if (!dob || !String(dob).trim()) {
    return "";
  }
  const cleanDob = String(dob).trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(cleanDob)) {
    return "Please enter a valid Date of Birth.";
  }

  if (typeof globalThis.Temporal !== "undefined") {
    try {
      globalThis.Temporal.PlainDate.from(cleanDob);
    } catch {
      return "Please enter a valid calendar Date of Birth.";
    }
  } else {
    const [y, m, d] = cleanDob.split("-").map(Number);
    const parsed = new Date(y, m - 1, d);
    if (
      parsed.getFullYear() !== y ||
      parsed.getMonth() !== m - 1 ||
      parsed.getDate() !== d
    ) {
      return "Please enter a valid calendar Date of Birth.";
    }
  }

  const { minDob, maxDob } = getDobBounds();
  if (cleanDob > maxDob || cleanDob < minDob) {
    return `Student age must be between ${MIN_STUDENT_AGE} and ${MAX_STUDENT_AGE} years (${minDob} to ${maxDob}).`;
  }
  return "";
};
