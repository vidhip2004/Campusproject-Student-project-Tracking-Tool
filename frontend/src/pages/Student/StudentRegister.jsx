import { useState } from "react";
import "./StudentRegister.css";
import { useNavigate } from "react-router-dom";
import background from "../../assets/background.jpg";
import {
  validateEmail,
  validatePhone,
  validateFullName,
  validatePassword,
  validateRequired,
  getEnrollmentPrefix,
  sanitizeEnrollmentSeriesInput,
  formatEnrollmentSeriesOnBlur,
  buildFullEnrollmentNo,
  validateEnrollmentSeries,
  getAcademicYearDuration,
  getAcademicYearOptions,
  remapAcademicYearForDepartment,
  validateAcademicYearForDepartment,
  getMaxSemester,
  getSemesterOptions,
  validateSemesterForDepartment,
} from "../../utils/validation";

function StudentRegister() {
  const navigate = useNavigate();

  const [student, setStudent] = useState({
    fullName: "",
    password: "",
    email: "",
    mobileNo: "",
    department: "",
    sem: "",
    academicYear: "",
    enrollmentNo: "",
  });

  const [errors, setErrors] = useState({});
  const [touched, setTouched] = useState({});
  const [serverError, setServerError] = useState("");
  const [loading, setLoading] = useState(false);

  const enrollmentPrefix = getEnrollmentPrefix(student.academicYear);
  const academicYearOptions = getAcademicYearOptions(student.department);
  const departmentDuration = getAcademicYearDuration(student.department);
  const semesterOptions = getSemesterOptions(student.department);
  const maxSemester = getMaxSemester(student.department);

  // Validate a single field
  const validateField = (
    name,
    value,
    currentAcademicYear = student.academicYear,
    currentDepartment = student.department
  ) => {
    switch (name) {
      case "fullName":
        return validateFullName(value);
      case "password":
        return validatePassword(value, 6);
      case "email":
        return validateEmail(value);
      case "mobileNo":
        return validatePhone(value);
      case "department":
        return validateRequired(value, "Department");
      case "sem":
        return validateSemesterForDepartment(value, currentDepartment);
      case "academicYear":
        return validateAcademicYearForDepartment(value, currentDepartment);
      case "enrollmentNo":
        return validateEnrollmentSeries(value, getEnrollmentPrefix(currentAcademicYear));
      default:
        return "";
    }
  };

  // Handle change with real-time validation
  const handleChange = (e) => {
    const { name, value } = e.target;
    let updatedValue = value;

    // For mobile number: allow only numbers and max 10 characters
    if (name === "mobileNo") {
      updatedValue = value.replace(/\D/g, "").slice(0, 10);
    } else if (name === "enrollmentNo") {
      updatedValue = sanitizeEnrollmentSeriesInput(value, enrollmentPrefix);
    }

    let nextAcademicYear = student.academicYear;
    let nextSem = student.sem;
    if (name === "department") {
      nextAcademicYear = remapAcademicYearForDepartment(student.academicYear, updatedValue);
      const allowedSems = getSemesterOptions(updatedValue);
      if (!allowedSems.includes(student.sem)) {
        nextSem = "";
      }
    } else if (name === "academicYear") {
      nextAcademicYear = updatedValue;
    }

    setStudent((prev) => ({
      ...prev,
      [name]: updatedValue,
      ...(name === "department" ? { academicYear: nextAcademicYear, sem: nextSem } : {}),
    }));

    // Clear server error when user makes edits
    if (serverError) setServerError("");

    // Re-validate dependent fields when department or academicYear changes
    if (name === "department") {
      setErrors((prev) => ({
        ...prev,
        ...(touched.department ? { department: validateField("department", updatedValue, nextAcademicYear, updatedValue) } : {}),
        ...(touched.sem ? { sem: validateField("sem", nextSem, nextAcademicYear, updatedValue) } : {}),
        ...(touched.academicYear ? { academicYear: validateField("academicYear", nextAcademicYear, nextAcademicYear, updatedValue) } : {}),
        ...(touched.enrollmentNo ? { enrollmentNo: validateField("enrollmentNo", student.enrollmentNo, nextAcademicYear, updatedValue) } : {}),
      }));
      return;
    }

    if (name === "academicYear" && touched.enrollmentNo) {
      setErrors((prev) => ({
        ...prev,
        enrollmentNo: validateField("enrollmentNo", student.enrollmentNo, updatedValue, student.department),
      }));
    }

    // Validate if the field was already touched
    if (touched[name]) {
      const fieldError = validateField(name, updatedValue);
      setErrors((prev) => ({
        ...prev,
        [name]: fieldError,
      }));
    }
  };

  // Handle blur to trigger validation when user leaves field
  const handleBlur = (e) => {
    const { name, value } = e.target;
    let finalValue = value;

    if (name === "enrollmentNo") {
      finalValue = formatEnrollmentSeriesOnBlur(value);
      if (finalValue !== value) {
        setStudent((prev) => ({ ...prev, enrollmentNo: finalValue }));
      }
    }

    setTouched((prev) => ({
      ...prev,
      [name]: true,
    }));

    const fieldError = validateField(name, finalValue);
    setErrors((prev) => ({
      ...prev,
      [name]: fieldError,
    }));
  };

  // Validate all fields
  const validateAll = () => {
    const newErrors = {};
    const newTouched = {};
    const paddedSeries = formatEnrollmentSeriesOnBlur(student.enrollmentNo);

    if (paddedSeries !== student.enrollmentNo) {
      setStudent((prev) => ({ ...prev, enrollmentNo: paddedSeries }));
    }

    Object.keys(student).forEach((key) => {
      newTouched[key] = true;
      const valueToCheck = key === "enrollmentNo" ? paddedSeries : student[key];
      const errorMsg = validateField(key, valueToCheck);
      if (errorMsg) {
        newErrors[key] = errorMsg;
      }
    });

    setTouched(newTouched);
    setErrors(newErrors);
    return newErrors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError("");

    const validationErrors = validateAll();
    if (Object.keys(validationErrors).length > 0) {
      // Find first field with error and focus it
      const firstErrorField = Object.keys(validationErrors)[0];
      const element = document.querySelector(`[name="${firstErrorField}"]`);
      if (element) {
        element.focus();
      }
      return;
    }

    setLoading(true);

    const fullEnrollmentNo = buildFullEnrollmentNo(enrollmentPrefix, student.enrollmentNo);
    const payload = {
      ...student,
      enrollmentNo: fullEnrollmentNo,
    };

    try {
      const response = await fetch("http://localhost:8081/student/register", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify(payload),
      });

      const data = await response.json().catch(() => null);

      if (response.ok) {
        alert("Registration Successful!");
        navigate("/student-login");
      } else {
        const errorMsg =
          data?.message ||
          data?.error ||
          "Registration Failed! Please check if your Email ID or Enrollment Number is already registered.";
        setServerError(errorMsg);

        // Highlight email or enrollment if mentioned in error
        if (errorMsg.toLowerCase().includes("email")) {
          setErrors((prev) => ({
            ...prev,
            email: "This Email ID is already registered.",
          }));
          setTouched((prev) => ({ ...prev, email: true }));
        } else if (errorMsg.toLowerCase().includes("enrollment")) {
          setErrors((prev) => ({
            ...prev,
            enrollmentNo: "This Enrollment Number is already registered.",
          }));
          setTouched((prev) => ({ ...prev, enrollmentNo: true }));
        }
      }
    } catch (error) {
      console.error("Network / Server error:", error);
      setServerError("Server Error! Please ensure the backend server is running on port 8081.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      className="register-container"
      style={{ backgroundImage: `url(${background})` }}
    >
      <h2>Student Registration</h2>

      <form onSubmit={handleSubmit} noValidate>
        {serverError && (
          <div className="server-error-banner" role="alert">
            <span>⚠️ {serverError}</span>
          </div>
        )}

        {/* FULL NAME */}
        <div className="form-field-group">
          <label htmlFor="fullName">Full Name</label>
          <input
            id="fullName"
            type="text"
            name="fullName"
            placeholder="Enter Full Name"
            value={student.fullName}
            onChange={handleChange}
            onBlur={handleBlur}
            className={touched.fullName && errors.fullName ? "input-error" : ""}
            required
          />
          {touched.fullName && errors.fullName && (
            <span className="field-error" id="fullName-error">
              {errors.fullName}
            </span>
          )}
        </div>

        {/* PASSWORD */}
        <div className="form-field-group">
          <label htmlFor="password">Password</label>
          <input
            id="password"
            type="password"
            name="password"
            placeholder="Enter Password (min. 6 characters)"
            value={student.password}
            onChange={handleChange}
            onBlur={handleBlur}
            className={touched.password && errors.password ? "input-error" : ""}
            required
          />
          {touched.password && errors.password && (
            <span className="field-error" id="password-error">
              {errors.password}
            </span>
          )}
        </div>

        {/* EMAIL ID */}
        <div className="form-field-group">
          <label htmlFor="email">Email ID</label>
          <input
            id="email"
            type="email"
            name="email"
            placeholder="Enter Email ID (e.g. name@domain.com)"
            value={student.email}
            onChange={handleChange}
            onBlur={handleBlur}
            className={touched.email && errors.email ? "input-error" : ""}
            required
          />
          {touched.email && errors.email && (
            <span className="field-error" id="email-error">
              {errors.email}
            </span>
          )}
        </div>

        {/* MOBILE NUMBER */}
        <div className="form-field-group">
          <label htmlFor="mobileNo">
            Mobile Number{" "}
            <span className="char-count">({student.mobileNo.length}/10)</span>
          </label>
          <input
            id="mobileNo"
            type="tel"
            name="mobileNo"
            placeholder="Enter 10-digit Mobile Number"
            value={student.mobileNo}
            onChange={handleChange}
            onBlur={handleBlur}
            maxLength={10}
            className={touched.mobileNo && errors.mobileNo ? "input-error" : ""}
            required
          />
          {touched.mobileNo && errors.mobileNo && (
            <span className="field-error" id="mobileNo-error">
              {errors.mobileNo}
            </span>
          )}
        </div>

        {/* DEPARTMENT */}
        <div className="form-field-group">
          <label htmlFor="department">Department</label>
          <select
            id="department"
            name="department"
            value={student.department}
            onChange={handleChange}
            onBlur={handleBlur}
            className={touched.department && errors.department ? "input-error" : ""}
            required
          >
            <option value="">Select Department</option>
            <option value="MCA">MCA</option>
            <option value="BCA">BCA</option>
            <option value="Computer Science">Computer Science</option>
            <option value="IT">IT</option>
          </select>
          {touched.department && errors.department && (
            <span className="field-error" id="department-error">
              {errors.department}
            </span>
          )}
        </div>

        {/* SEMESTER */}
        <div className="form-field-group">
          <label htmlFor="sem">
            Semester{" "}
            <span className="char-count">
              {student.department ? `Sem 1 – Sem ${maxSemester}` : "Depends on Department"}
            </span>
          </label>
          <select
            id="sem"
            name="sem"
            value={student.sem}
            onChange={handleChange}
            onBlur={handleBlur}
            className={touched.sem && errors.sem ? "input-error" : ""}
            aria-invalid={Boolean(touched.sem && errors.sem)}
            disabled={!student.department}
            required
          >
            <option value="">
              {student.department ? "Select Semester" : "Select Department first"}
            </option>
            {semesterOptions.map((semOption) => (
              <option key={semOption} value={semOption}>
                {semOption}
              </option>
            ))}
          </select>
          {touched.sem && errors.sem && (
            <span className="field-error" id="sem-error">
              {errors.sem}
            </span>
          )}
        </div>

        {/* ACADEMIC YEAR */}
        <div className="form-field-group">
          <label htmlFor="academicYear">
            Academic Year{" "}
            <span className="char-count">
              {student.department ? `${departmentDuration}-Year Period` : "Depends on Department"}
            </span>
          </label>
          <span id="academicYear-hint" className="enrollment-hint">
            {student.department
              ? student.department === "BCA"
                ? "BCA uses a 3-year academic period (e.g. 2025-2028)."
                : `${student.department} uses a 2-year academic period (e.g. 2025-2027).`
              : "Select Department above to load valid academic year periods."}
          </span>
          <select
            id="academicYear"
            name="academicYear"
            value={student.academicYear}
            onChange={handleChange}
            onBlur={handleBlur}
            className={touched.academicYear && errors.academicYear ? "input-error" : ""}
            aria-invalid={Boolean(touched.academicYear && errors.academicYear)}
            aria-describedby={
              touched.academicYear && errors.academicYear
                ? "academicYear-hint academicYear-error"
                : "academicYear-hint"
            }
            disabled={!student.department}
            required
          >
            <option value="">
              {student.department ? "Select Academic Year" : "Select Department first"}
            </option>
            {academicYearOptions.map((yearRange) => (
              <option key={yearRange} value={yearRange}>
                {yearRange}
              </option>
            ))}
          </select>
          {touched.academicYear && errors.academicYear && (
            <span className="field-error" id="academicYear-error">
              {errors.academicYear}
            </span>
          )}
        </div>

        {/* ENROLLMENT NUMBER */}
        <div className="form-field-group">
          <label htmlFor="enrollmentNo">
            Enrollment Number{" "}
            <span className="char-count">
              {enrollmentPrefix ? `${enrollmentPrefix} + Series` : "AcademicYear-CI-2110"}
            </span>
          </label>
          <span id="enrollmentNo-hint" className="enrollment-hint">
            {enrollmentPrefix
              ? `Fixed prefix ${enrollmentPrefix} is applied automatically. Enter your roll series (e.g. 001, 093, 117).`
              : "Select Academic Year above to generate the prefix (e.g. 26CI2110)."}
          </span>
          <div
            className={`enrollment-input-wrap ${
              touched.enrollmentNo && errors.enrollmentNo ? "input-error" : ""
            }`}
          >
            <span className="enrollment-prefix-badge" aria-hidden="true">
              {enrollmentPrefix || "YYCI2110"}
            </span>
            <input
              id="enrollmentNo"
              type="text"
              name="enrollmentNo"
              inputMode="numeric"
              autoCorrect="off"
              autoCapitalize="none"
              spellCheck={false}
              maxLength={6}
              placeholder={enrollmentPrefix ? "e.g. 001, 093, 117" : "Select Academic Year first"}
              value={student.enrollmentNo}
              onChange={handleChange}
              onBlur={handleBlur}
              aria-invalid={Boolean(touched.enrollmentNo && errors.enrollmentNo)}
              aria-describedby={
                touched.enrollmentNo && errors.enrollmentNo
                  ? "enrollmentNo-hint enrollmentNo-error"
                  : "enrollmentNo-hint"
              }
              disabled={!enrollmentPrefix}
              required
            />
          </div>
          {enrollmentPrefix && student.enrollmentNo && (
            <span className="enrollment-preview">
              Full Enrollment No: <strong>{buildFullEnrollmentNo(enrollmentPrefix, student.enrollmentNo)}</strong>
            </span>
          )}
          {touched.enrollmentNo && errors.enrollmentNo && (
            <span className="field-error" id="enrollmentNo-error">
              {errors.enrollmentNo}
            </span>
          )}
        </div>

        <button type="submit" disabled={loading}>
          {loading ? "Registering..." : "Register"}
        </button>

        <p className="login-link">
          Already Have an Account?
          <span onClick={() => navigate("/student-login")}> Login</span>
        </p>
      </form>
    </div>
  );
}

export default StudentRegister;
