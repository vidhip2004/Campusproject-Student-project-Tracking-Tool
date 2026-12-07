import { useCallback, useEffect, useMemo, useState } from "react";
import axios from "axios";
import "./WeeklyReview.css";

const API_URL = "http://localhost:8081/api/admin/weekly-progress";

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
  const [weeklyData, setWeeklyData] = useState([]);
  const [search, setSearch] = useState("");
  const [selectedWeekByStudent, setSelectedWeekByStudent] = useState({});
  const [selectedItem, setSelectedItem] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadWeeklyProgress = useCallback(async () => {
    const res = await axios.get(API_URL);
    return Array.isArray(res.data) ? res.data : [];
  }, []);

  const fetchAllWeeklyProgress = useCallback(async () => {
    try {
      setLoading(true);
      setError("");
      const data = await loadWeeklyProgress();
      setWeeklyData(data);
    } catch (err) {
      console.error("ADMIN WEEKLY PROGRESS ERROR:", err);
      setError("Unable to load weekly progress submissions.");
      setWeeklyData([]);
    } finally {
      setLoading(false);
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
        console.error("ADMIN WEEKLY PROGRESS ERROR:", err);
        setError("Unable to load weekly progress submissions.");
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

  const getWeekNumber = (week) => {
    const digits = String(week || "").match(/\d+/);
    return digits ? Number(digits[0]) : -1;
  };

  const groupedStudents = useMemo(() => {
    const groups = new Map();

    weeklyData.forEach((item) => {
      const studentKey =
        item.studentId ??
        item.enrollmentNo ??
        item.studentName ??
        "unknown-student";

      if (!groups.has(String(studentKey))) {
        groups.set(String(studentKey), {
          key: String(studentKey),
          items: [],
        });
      }

      groups.get(String(studentKey)).items.push(item);
    });

    return Array.from(groups.values()).map((group) => {
      const sortedItems = [...group.items].sort(
        (a, b) => getWeekNumber(b.week) - getWeekNumber(a.week)
      );
      const weeks = [...new Set(
        group.items
          .map((item) => String(item.week || "").trim())
          .filter(Boolean)
      )].sort((a, b) => getWeekNumber(a) - getWeekNumber(b));

      return {
        ...group,
        items: sortedItems,
        weeks,
        latestItem: sortedItems[0],
      };
    });
  }, [weeklyData]);

  useEffect(() => {
    setSelectedWeekByStudent((current) => {
      const next = { ...current };

      groupedStudents.forEach((group) => {
        const selectedStillExists = group.weeks.includes(next[group.key]);
        if (!selectedStillExists) {
          next[group.key] = group.latestItem?.week || group.weeks[0] || "";
        }
      });

      Object.keys(next).forEach((key) => {
        if (!groupedStudents.some((group) => group.key === key)) {
          delete next[key];
        }
      });

      return next;
    });
  }, [groupedStudents]);

  const stats = useMemo(() => {
    const total = weeklyData.length;
    const approved = weeklyData.filter(
      (i) => normalizeWeeklyStatus(i) === "Approved"
    ).length;
    const needsImprovement = weeklyData.filter(
      (i) => normalizeWeeklyStatus(i) === "Needs Improvement"
    ).length;
    const pending = Math.max(0, total - approved - needsImprovement);
    return { total, approved, needsImprovement, pending };
  }, [weeklyData]);

  const filteredStudents = useMemo(() => {
    const q = search.trim().toLowerCase();

    return groupedStudents.filter((group) =>
      group.items.some((item) => {
        const projectName = (item.projectName || item.projectTitle || "").toLowerCase();
        return (
          !q ||
          (item.studentName || "").toLowerCase().includes(q) ||
          projectName.includes(q) ||
          (item.guideName || "").toLowerCase().includes(q) ||
          (item.enrollmentNo || "").toLowerCase().includes(q)
        );
      })
    );
  }, [groupedStudents, search]);

  const handleWeekChange = (studentKey, week) => {
    setSelectedWeekByStudent((current) => ({
      ...current,
      [studentKey]: week,
    }));
  };

  const getSelectedWeekItem = (group) => {
    const selectedWeek = selectedWeekByStudent[group.key];
    return (
      group.items.find(
        (item) => String(item.week || "").trim() === String(selectedWeek || "").trim()
      ) || group.latestItem
    );
  };

  return (
    <div className="weekly-page admin-weekly-page">
      <div className="weekly-header" style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "12px" }}>
        <div>
          <h1>Weekly Progress Reports</h1>
          <p>
            Live weekly progress submissions and faculty reviews across all students ({stats.total} total • {stats.approved} approved • {stats.pending} submitted • {stats.needsImprovement} revision)
          </p>
        </div>
        <button
          type="button"
          className="admin-refresh-btn"
          onClick={fetchAllWeeklyProgress}
          disabled={loading}
        >
          {loading ? "Refreshing..." : "Refresh"}
        </button>
      </div>

      <div className="weekly-toolbar">
        <input
          type="text"
          placeholder="Search student, project, enrollment, or mentor..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
      </div>

      {error && <div className="error-message">{error}</div>}

      {loading && (
        <div className="no-data">
          <h3>Loading...</h3>
          <p>Fetching live weekly progress records.</p>
        </div>
      )}

      {!loading && filteredStudents.length === 0 && (
        <div className="no-data">
          <h3>No Weekly Progress Found</h3>
          <p>No weekly progress submissions match the current filters.</p>
        </div>
      )}

      {!loading && filteredStudents.length > 0 && (
        <div
          className="admin-weekly-table-container"
          tabIndex={0}
          role="region"
          aria-label="Admin Weekly Progress Reports Table"
        >
          <table className="admin-weekly-table">
            <thead>
              <tr>
                <th>Project Name</th>
                <th>Student Name</th>
                <th>Select Week</th>
                <th>Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {filteredStudents.map((group) => {
                const item = getSelectedWeekItem(group);
                const projectName =
                  item?.projectName || item?.projectTitle || "Untitled Project";
                const studentName =
                  item?.studentName || `Student ${item?.studentId || ""}`;
                const statusMeta = getWeeklyStatusMeta(item);

                return (
                  <tr key={group.key}>
                    <td className="admin-weekly-project-cell">{projectName}</td>
                    <td>{studentName}</td>
                    <td>
                      <select
                        className="admin-week-select"
                        aria-label={`Select week for ${studentName}`}
                        value={item?.week || ""}
                        onChange={(e) => handleWeekChange(group.key, e.target.value)}
                      >
                        {group.weeks.map((week) => (
                          <option key={week} value={week}>
                            {week}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td>
                      <span className={statusMeta.className}>
                        {statusMeta.label}
                      </span>
                    </td>
                    <td>
                      <button
                        type="button"
                        className="admin-view-btn"
                        onClick={() => setSelectedItem(item)}
                        disabled={!item}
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

      {selectedItem && (
        <div className="weekly-review-overlay" onClick={() => setSelectedItem(null)}>
          <div className="weekly-review-modal" onClick={(e) => e.stopPropagation()}>
            <div className="review-modal-header">
              <div>
                <h2>{selectedItem.studentName}</h2>
                <p>
                  {selectedItem.week} • {selectedItem.projectName || selectedItem.projectTitle}
                </p>
              </div>
              <button
                type="button"
                className="modal-x-btn"
                onClick={() => setSelectedItem(null)}
                title="Close"
              >
                ×
              </button>
            </div>

            <div className="review-summary">
              <div className="summary-item">
                <span>Week</span>
                <strong>{selectedItem.week || "-"}</strong>
              </div>
              <div className="summary-item">
                <span>Progress</span>
                <strong>+{selectedItem.percentage ?? 0}%</strong>
              </div>
              <div className="summary-item">
                <span>Guide</span>
                <strong>{selectedItem.guideName || "Not Assigned"}</strong>
              </div>
              <div className="summary-item">
                <span>Status</span>
                <div>
                  {(() => {
                    const modalStatusMeta = getWeeklyStatusMeta(selectedItem);
                    return (
                      <span className={`summary-status-tag ${modalStatusMeta.className}`}>
                        {modalStatusMeta.label}
                      </span>
                    );
                  })()}
                </div>
              </div>
            </div>

            <div className="review-modal-body">
              <section className="review-section">
                <div className="section-title">Progress Title</div>
                <div className="content-box">{selectedItem.progressTitle || "-"}</div>
              </section>

              <section className="review-section">
                <div className="section-title">Work Completed</div>
                <div className="content-box large-text">
                  {selectedItem.workCompleted || "No details provided."}
                </div>
              </section>

              <section className="review-section">
                <div className="section-title">Challenges Faced</div>
                <div className="content-box large-text">
                  {selectedItem.challenges || "No challenges reported."}
                </div>
              </section>

              <section className="review-section">
                <div className="section-title">Next Week Plan</div>
                <div className="content-box large-text">
                  {selectedItem.nextPlan || "No next week plan submitted."}
                </div>
              </section>

              <section className="review-section">
                <div className="section-title">Faculty Feedback</div>
                <div className="content-box large-text">
                  {selectedItem.facultyFeedback || "No faculty feedback yet."}
                </div>
              </section>
            </div>

            <div className="review-modal-footer">
              <button
                type="button"
                className="close-btn"
                onClick={() => setSelectedItem(null)}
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