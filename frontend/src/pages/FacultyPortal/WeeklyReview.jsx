import { useCallback, useEffect, useMemo, useState } from "react";
import axios from "axios";
import "./WeeklyReview.css";

const DATE_TIME_FORMAT_OPTIONS = {
  day: "2-digit",
  month: "short",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hour12: true,
};

const formatSubmissionDateTime = (dateValue) => {
  if (!dateValue) return "Date unavailable";
  const raw = String(dateValue).trim();
  if (!raw) return "Date unavailable";

  if (typeof globalThis.Temporal !== "undefined") {
    try {
      const plainDateTime = globalThis.Temporal.PlainDateTime.from(raw);
      return plainDateTime.toLocaleString(undefined, DATE_TIME_FORMAT_OPTIONS);
    } catch {
      // Fall through to Intl.DateTimeFormat if input includes an offset or unexpected format
    }
  }

  const parsed = new Date(raw);
  if (Number.isNaN(parsed.getTime())) {
    return "Date unavailable";
  }

  return new Intl.DateTimeFormat(undefined, DATE_TIME_FORMAT_OPTIONS).format(parsed);
};

const normalizeWeeklyStatus = (itemOrStatus) => {
  const raw =
    typeof itemOrStatus === "string"
      ? itemOrStatus
      : itemOrStatus?.status || itemOrStatus?.reviewStatus || "";
  const normalized = String(raw).trim().toLowerCase();
  if (normalized === "approved") return "Approved";
  if (normalized === "needs improvement" || normalized === "changes requested") {
    return "Needs Improvement";
  }
  return "Submitted";
};

const getWeeklyStatusMeta = (itemOrStatus) => {
  const key = normalizeWeeklyStatus(itemOrStatus);
  if (key === "Approved") {
    return {
      key,
      label: "Approved",
      className: "status-approved",
    };
  }
  if (key === "Needs Improvement") {
    return {
      key,
      label: "Changes Requested",
      className: "status-improvement",
    };
  }
  return {
    key: "Submitted",
    label: "Submitted",
    className: "status-submitted",
  };
};

function WeeklyReview() {
  const WEEKLY_PROGRESS_API =
    "http://localhost:8081/api/weekly-progress";

  const WEEKLY_REVIEW_API =
    "http://localhost:8081/api/weekly-review";

  const [weeklyData, setWeeklyData] = useState([]);
  const [search, setSearch] = useState("");
  const [selectedWeek, setSelectedWeek] = useState(null);
  const [studentWeekSelections, setStudentWeekSelections] = useState({});
  const [feedback, setFeedback] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  const getFacultyInfo = useCallback(() => {
    const stored = JSON.parse(localStorage.getItem("faculty")) || JSON.parse(localStorage.getItem("user")) || {};
    return {
      facultyId: stored.facultyId || stored.id || localStorage.getItem("facultyId") || "",
      facultyName: stored.facultyName || stored.name || localStorage.getItem("facultyName") || ""
    };
  }, []);

  // =========================================================
  // FETCH WEEKLY PROGRESS
  // =========================================================

  const loadWeeklyProgress = useCallback(async () => {
    const { facultyId, facultyName } = getFacultyInfo();

    const response = await axios.get(WEEKLY_PROGRESS_API, {
      params: {
        facultyId: facultyId || undefined,
        facultyName: facultyName || undefined,
      }
    });

    console.log("Weekly Progress:", response.data);
    return response.data || [];
  }, [getFacultyInfo]);

  const fetchWeeklyProgress = useCallback(async ({ silent = false } = {}) => {
    try {
      if (!silent) {
        setLoading(true);
      }
      setError("");

      const data = await loadWeeklyProgress();
      setWeeklyData(data);
    } catch (error) {
      console.error("Error fetching weekly progress:", error);

      setError("Unable to load weekly progress.");
      if (!silent) {
        setWeeklyData([]);
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  }, [loadWeeklyProgress]);

  useEffect(() => {
    let active = true;

    loadWeeklyProgress()
      .then((data) => {
        if (!active) return;
        setError("");
        setWeeklyData(data);
      })
      .catch((err) => {
        if (!active) return;
        console.error("Error fetching weekly progress:", err);
        setError("Unable to load weekly progress.");
        setWeeklyData([]);
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [loadWeeklyProgress]);

  // =========================================================
  // GET STUDENT NAME
  // =========================================================

  const getStudentName = (item) => {
    return (
      item.studentName ||
      item.student?.studentName ||
      item.student?.name ||
      item.student?.fullName ||
      `Student ${item.studentId || ""}`
    );
  };

  const getWeekNumber = (week) => {
    const match = String(week || "").match(/\d+/);
    return match ? Number(match[0]) : 0;
  };

  // Group all weekly submissions so each student appears only once.
  const groupedStudents = useMemo(() => {
    const groups = new Map();

    weeklyData.forEach((item) => {
      const studentName = getStudentName(item);
      const studentId =
        item.studentId ||
        item.student?.studentId ||
        item.student?.id;

      // Prefer a stable student ID. Fall back to the normalized name.
      const studentKey = studentId
        ? String(studentId)
        : studentName.trim().toLowerCase();

      if (!groups.has(studentKey)) {
        groups.set(studentKey, {
          studentKey,
          studentName,
          projectTitle: item.projectTitle || "Project Title Not Available",
          submissions: [],
        });
      }

      groups.get(studentKey).submissions.push(item);
    });

    return Array.from(groups.values()).map((student) => {
      const sortedSubmissions = [...student.submissions].sort((a, b) => {
        const weekDifference = getWeekNumber(a.week) - getWeekNumber(b.week);
        if (weekDifference !== 0) return weekDifference;
        return new Date(a.submittedAt || a.updatedAt || 0) -
          new Date(b.submittedAt || b.updatedAt || 0);
      });

      const weekMap = new Map();
      sortedSubmissions.forEach((submission) => {
        const weekLabel = String(submission.week || "Week Not Available").trim();
        // If duplicate submissions exist for a week, keep the latest one.
        weekMap.set(weekLabel, submission);
      });

      const weeks = Array.from(weekMap.keys()).sort(
        (a, b) => getWeekNumber(a) - getWeekNumber(b)
      );

      return {
        ...student,
        weeks,
        submissionsByWeek: weekMap,
        latestWeek: weeks[weeks.length - 1] || "",
      };
    });
  }, [weeklyData]);

  const filteredStudents = groupedStudents.filter((student) => {
    const query = search.trim().toLowerCase();
    return (
      student.studentName.toLowerCase().includes(query) ||
      student.projectTitle.toLowerCase().includes(query)
    );
  });

  const getSelectedSubmission = (student) => {
    const savedWeekSelection = studentWeekSelections[student.studentKey];
    const selectedWeekLabel = student.weeks.includes(savedWeekSelection)
      ? savedWeekSelection
      : student.latestWeek;
    return student.submissionsByWeek.get(selectedWeekLabel) ||
      student.submissionsByWeek.get(student.latestWeek);
  };

  // =========================================================
  // OPEN REVIEW
  // =========================================================

  const openReview = async (item) => {
    try {
      setError("");
      setSelectedWeek(item);

      setFeedback(item.facultyFeedback || "");

      try {
        const { facultyId, facultyName } = getFacultyInfo();
        const response = await axios.get(
          `${WEEKLY_REVIEW_API}/progress/${item.progressId}`,
          {
            params: {
              facultyId: facultyId || undefined,
              facultyName: facultyName || undefined,
            },
          }
        );

        if (response.data) {
          setFeedback(
            response.data.facultyFeedback || ""
          );
        }
      } catch {
        console.log("No existing faculty review found.");
      }
    } catch (error) {
      console.error(
        "Error opening weekly review:",
        error
      );

      setError("Unable to open weekly review.");
    }
  };

  const submitReview = async (status) => {
    if (!selectedWeek) {
      return;
    }

    if (status === "Needs Improvement" && (!feedback || !feedback.trim())) {
      setError("Faculty feedback is required when requesting changes.");
      return;
    }

    try {
      setSaving(true);
      setError("");

      const { facultyId, facultyName } = getFacultyInfo();
      const authParams = {
        facultyId: facultyId || undefined,
        facultyName: facultyName || undefined,
      };

      // ATOMIC REVIEW OPERATION (status + feedback + notification)
      const response = await axios.put(
        `${WEEKLY_REVIEW_API}/progress/${selectedWeek.progressId}`,
        {
          progressId: selectedWeek.progressId,
          status: status,
          facultyFeedback: feedback ? feedback.trim() : "",
        },
        {
          params: authParams,
        }
      );

      const savedReview = response.data || {};
      const nextStatus = savedReview.status || status;
      const nextFeedback =
        savedReview.facultyFeedback !== undefined
          ? savedReview.facultyFeedback
          : feedback
          ? feedback.trim()
          : "";

      setWeeklyData((prev) =>
        prev.map((item) =>
          item.progressId === selectedWeek.progressId
            ? {
                ...item,
                status: nextStatus,
                reviewStatus: nextStatus,
                facultyFeedback: nextFeedback,
                reviewedAt: savedReview.reviewedAt || item.reviewedAt,
              }
            : item
        )
      );

      setSelectedWeek(null);
      setFeedback("");

      await fetchWeeklyProgress({ silent: true });
    } catch (error) {
      console.error(
        "Error submitting weekly review:",
        error
      );

      const backendMessage =
        error.response?.data?.message;

      setError(
        backendMessage ||
          "Unable to submit weekly review. Please try again."
      );
    } finally {
      setSaving(false);
    }
  };

  // =========================================================
  // CLOSE MODAL
  // =========================================================

  const closeModal = () => {
    if (saving) {
      return;
    }

    setSelectedWeek(null);
    setFeedback("");
    setError("");
  };

  // =========================================================
  // UI
  // =========================================================

  return (
    <div className="weekly-page">

      {/* =====================================================
          HEADER
      ===================================================== */}

      <div className="weekly-header">
        <h1>Weekly Review</h1>

        <p>
          Review weekly progress submitted by students.
        </p>
      </div>


      {/* =====================================================
          SEARCH + FILTER
      ===================================================== */}

      <div className="weekly-toolbar">

        <input
          type="text"
          placeholder="Search Student or Project Title..."
          value={search}
          onChange={(e) =>
            setSearch(e.target.value)
          }
        />


      </div>


      {/* =====================================================
          ERROR
      ===================================================== */}

      {error && (
        <div className="error-message">
          {error}
        </div>
      )}


      {/* =====================================================
          LOADING
      ===================================================== */}

      {loading && (
        <div className="no-data">
          <h3>Loading...</h3>

          <p>
            Fetching weekly progress.
          </p>
        </div>
      )}


      {/* =====================================================
          NO DATA
      ===================================================== */}

      {!loading &&
        filteredStudents.length === 0 && (
          <div className="no-data">
            <h3>
              No Weekly Progress Found
            </h3>

            <p>
              {weeklyData.length > 0
                ? "No students match your search."
                : "No weekly progress has been submitted by students yet."}
            </p>
          </div>
        )}


      {/* =====================================================
          WEEKLY SUBMISSIONS TABLE
      ===================================================== */}

      {!loading &&
        filteredStudents.length > 0 && (
          <div
            className="weekly-table-container"
            tabIndex={0}
            role="region"
            aria-label="Weekly Review Students Table"
          >
            <table className="weekly-review-table">
              <thead>
                <tr>
                  <th>Project Title</th>
                  <th>Student Name</th>
                  <th>Select Week</th>
                  <th>Submission Date</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>

              <tbody>
                {filteredStudents.map((student) => {
                  const selectedSubmission = getSelectedSubmission(student);
                  if (!selectedSubmission) return null;

                  const statusMeta = getWeeklyStatusMeta(selectedSubmission);
                  const submissionDate = formatSubmissionDateTime(
                    selectedSubmission.submittedAt || selectedSubmission.updatedAt
                  );
                  const savedWeekSelection = studentWeekSelections[student.studentKey];
                  const selectedWeekLabel = student.weeks.includes(savedWeekSelection)
                    ? savedWeekSelection
                    : student.latestWeek;

                  return (
                    <tr key={student.studentKey}>
                      <td className="weekly-project-cell">
                        {student.projectTitle}
                      </td>

                      <td className="weekly-student-cell">
                        {student.studentName}
                      </td>

                      <td>
                        <select
                          className="week-select"
                          aria-label={`Select week for ${student.studentName}`}
                          value={selectedWeekLabel}
                          onChange={(e) =>
                            setStudentWeekSelections((previous) => ({
                              ...previous,
                              [student.studentKey]: e.target.value,
                            }))
                          }
                        >
                          {student.weeks.map((week) => (
                            <option key={week} value={week}>
                              {week}
                            </option>
                          ))}
                        </select>
                      </td>

                      <td className="weekly-date-cell">
                        {submissionDate}
                      </td>

                      <td className="weekly-status-cell">
                        <span className={`weekly-status-badge ${statusMeta.className}`}>
                          {statusMeta.label}
                        </span>
                      </td>

                      <td>
                        <button
                          type="button"
                          className="view-btn"
                          onClick={() => openReview(selectedSubmission)}
                        >
                          View
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

      {/* =====================================================
          REVIEW MODAL
      ===================================================== */}

      {/* =====================================================
          REVIEW MODAL
      ===================================================== */}

      {selectedWeek && (
        <div className="weekly-review-overlay" onClick={closeModal}>

          <div className="weekly-review-modal" onClick={(e) => e.stopPropagation()}>


            {/* =================================================
                MODAL HEADER
            ================================================= */}

            <div className="review-modal-header">

              <div>

                <h2>
                  {getStudentName(selectedWeek)}
                </h2>

                <p>
                  Weekly Progress Review
                </p>

              </div>

              <button
                className="modal-x-btn"
                onClick={closeModal}
                disabled={saving}
                title="Close"
              >
                ×
              </button>

            </div>


            {/* =================================================
                SUMMARY (RECTANGULAR STAT CARDS)
            ================================================= */}

            <div className="review-summary">

              <div className="summary-item">

                <span>
                  Week
                </span>

                <strong>
                  {selectedWeek.week || "-"}
                </strong>

              </div>


              <div className="summary-item">

                <span>
                  Progress
                </span>

                <strong>
                  {selectedWeek.percentage ?? 0}%
                </strong>

              </div>


              <div className="summary-item">

                <span>
                  Status
                </span>

                <div>
                  {(() => {
                    const modalStatusMeta = getWeeklyStatusMeta(selectedWeek);
                    return (
                      <span className={`summary-status-tag ${modalStatusMeta.className}`}>
                        {modalStatusMeta.label}
                      </span>
                    );
                  })()}
                </div>

              </div>


              <div className="summary-item">

                <span>
                  Student ID
                </span>

                <strong>
                  {selectedWeek.studentId || "-"}
                </strong>

              </div>

            </div>


            {/* =================================================
                SCROLLABLE REVIEW BODY (RECTANGULAR CONTENT BOXES)
            ================================================= */}

            <div className="review-modal-body">


              {/* PROJECT */}

              <section className="review-section">

                <div className="section-title">
                  Project Details
                </div>

                <div className="project-box">

                  <span>
                    Project Title
                  </span>

                  <strong>
                    {selectedWeek.projectTitle || "-"}
                  </strong>

                </div>

              </section>


              {/* PROGRESS TITLE */}

              <section className="review-section">

                <div className="section-title">
                  Progress Title
                </div>

                <div className="content-box">
                  {selectedWeek.progressTitle || "-"}
                </div>

              </section>


              {/* WORK COMPLETED */}

              <section className="review-section">

                <div className="section-title">
                  What Did the Student Complete?
                </div>

                <div className="content-box large-text">
                  {selectedWeek.workCompleted ||
                    selectedWeek.tasks ||
                    "No task completion details provided."}
                </div>

              </section>


              {/* CHALLENGES */}

              <section className="review-section">

                <div className="section-title">
                  Challenges Faced
                </div>

                <div className="content-box large-text">
                  {selectedWeek.challenges || "No challenges reported."}
                </div>

              </section>


              {/* NEXT PLAN */}

              <section className="review-section">

                <div className="section-title">
                  Plan for Next Week
                </div>

                <div className="content-box large-text">
                  {selectedWeek.nextPlan || "No next week plan submitted."}
                </div>

              </section>


              {/* FILE */}

              <section className="review-section">

                <div className="section-title">
                  Submitted File
                </div>

                <div className="content-box">
                  {selectedWeek.fileName ? (
                    <div className="file-info-row">
                      <span className="file-name-text">
                        📄 {selectedWeek.fileName.split("/").pop().split("\\").pop()}
                      </span>
                      <a
                        href={`http://localhost:8081/api/files/download?path=${encodeURIComponent(
                          selectedWeek.fileName
                        )}&studentId=${selectedWeek.studentId}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="download-file-btn"
                      >
                        ⬇ Download File
                      </a>
                    </div>
                  ) : (
                    <span style={{ color: "#64748b", fontStyle: "italic" }}>
                      No file submitted
                    </span>
                  )}
                </div>

              </section>


              {/* GITHUB */}

              <section className="review-section">

                <div className="section-title">
                  GitHub Repository
                </div>

                <div className="content-box">
                  {selectedWeek.githubUrl ? (
                    <a
                      className="github-link"
                      href={selectedWeek.githubUrl}
                      target="_blank"
                      rel="noreferrer"
                    >
                      🔗 {selectedWeek.githubUrl}
                    </a>
                  ) : (
                    <span style={{ color: "#64748b", fontStyle: "italic" }}>
                      No GitHub repository provided.
                    </span>
                  )}
                </div>

              </section>


              {/* FACULTY FEEDBACK */}

              <section className="review-section feedback-section">

                <div className="section-title">
                  Faculty Feedback
                </div>

                <textarea
                  className="faculty-feedback"
                  placeholder="Write your review feedback for the student..."
                  value={feedback}
                  onChange={(e) =>
                    setFeedback(e.target.value)
                  }
                  disabled={saving}
                />

              </section>

            </div>


            {/* =================================================
                FOOTER ACTIONS
            ================================================= */}

            <div className="review-modal-footer">

              <button
                className="approve-btn"
                disabled={saving}
                onClick={() =>
                  submitReview("Approved")
                }
              >
                {saving
                  ? "Saving..."
                  : "✓ Approve"}
              </button>


              <button
                className="improve-btn"
                disabled={saving}
                onClick={() =>
                  submitReview(
                    "Needs Improvement"
                  )
                }
              >
                {saving
                  ? "Saving..."
                  : "✎ Request Changes"}
              </button>


              <button
                className="close-btn"
                disabled={saving}
                onClick={closeModal}
              >
                Close
              </button>

            </div>

          </div>

        </div>
      )}
    </div>
  );
}

export default WeeklyReview;