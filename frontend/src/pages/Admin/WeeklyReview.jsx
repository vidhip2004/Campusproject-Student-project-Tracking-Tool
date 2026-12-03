import { useEffect, useMemo, useState } from "react";
import axios from "axios";
import "./WeeklyReview.css";

const API_URL = "http://localhost:8081/api/admin/weekly-progress";

function WeeklyReview() {
  const [weeklyData, setWeeklyData] = useState([]);
  const [search, setSearch] = useState("");
  const [selectedWeekFilter, setSelectedWeekFilter] = useState("");
  const [selectedStatusFilter, setSelectedStatusFilter] = useState("");
  const [selectedItem, setSelectedItem] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    fetchAllWeeklyProgress();
  }, []);

  const fetchAllWeeklyProgress = async () => {
    try {
      setLoading(true);
      setError("");
      const res = await axios.get(API_URL);
      setWeeklyData(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      console.error("ADMIN WEEKLY PROGRESS ERROR:", err);
      setError("Unable to load weekly progress submissions.");
      setWeeklyData([]);
    } finally {
      setLoading(false);
    }
  };

  const availableWeeks = useMemo(() => {
    const extractNum = (wk) => {
      if (!wk) return 999;
      const d = String(wk).replace(/\D+/g, "");
      return d ? parseInt(d, 10) : 999;
    };
    const set = new Set(["Week 1", "Week 2", "Week 3", "Week 4", "Week 5", "Week 6"]);
    weeklyData.forEach((item) => {
      if (item.week && item.week.trim()) {
        set.add(item.week.trim());
      }
    });
    return Array.from(set).sort((a, b) => extractNum(a) - extractNum(b));
  }, [weeklyData]);

  const stats = useMemo(() => {
    const total = weeklyData.length;
    const approved = weeklyData.filter(
      (i) => (i.reviewStatus || i.status || "").toLowerCase() === "approved"
    ).length;
    const needsImprovement = weeklyData.filter(
      (i) => (i.reviewStatus || i.status || "").toLowerCase() === "needs improvement"
    ).length;
    const pending = Math.max(0, total - approved - needsImprovement);
    return { total, approved, needsImprovement, pending };
  }, [weeklyData]);

  const filteredData = useMemo(() => {
    return weeklyData.filter((item) => {
      const q = search.trim().toLowerCase();
      const matchesSearch =
        !q ||
        (item.studentName || "").toLowerCase().includes(q) ||
        (item.projectTitle || "").toLowerCase().includes(q) ||
        (item.guideName || "").toLowerCase().includes(q) ||
        (item.enrollmentNo || "").toLowerCase().includes(q);

      const matchesWeek =
        !selectedWeekFilter ||
        (item.week || "").trim().toLowerCase() === selectedWeekFilter.toLowerCase();

      const itemStatus = (item.reviewStatus || item.status || "Submitted").toLowerCase();
      const matchesStatus =
        !selectedStatusFilter || itemStatus === selectedStatusFilter.toLowerCase();

      return matchesSearch && matchesWeek && matchesStatus;
    });
  }, [weeklyData, search, selectedWeekFilter, selectedStatusFilter]);

  const getStatusClass = (status) => {
    const s = (status || "").toLowerCase();
    if (s === "approved") return "status-approved";
    if (s === "needs improvement") return "status-improvement";
    return "status-submitted";
  };

  const getStatusLabel = (status) => {
    if (status === "Needs Improvement") return "Changes Requested";
    if (status === "Submitted" || !status) return "Submitted — Pending Review";
    return status;
  };

  return (
    <div className="weekly-page">
      <div className="weekly-header" style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "12px" }}>
        <div>
          <h1>Weekly Progress Reports</h1>
          <p>
            Live weekly progress submissions and faculty reviews across all students ({stats.total} total • {stats.approved} approved • {stats.pending} pending • {stats.needsImprovement} revision)
          </p>
        </div>
        <button
          type="button"
          className="view-btn"
          style={{ width: "auto", padding: "10px 18px" }}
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

        <select
          value={selectedWeekFilter}
          onChange={(e) => setSelectedWeekFilter(e.target.value)}
        >
          <option value="">All Weeks</option>
          {availableWeeks.map((wk) => (
            <option key={wk} value={wk}>
              {wk}
            </option>
          ))}
        </select>

        <select
          value={selectedStatusFilter}
          onChange={(e) => setSelectedStatusFilter(e.target.value)}
        >
          <option value="">All Statuses</option>
          <option value="Submitted">Pending Review</option>
          <option value="Approved">Approved</option>
          <option value="Needs Improvement">Changes Requested</option>
        </select>
      </div>

      {error && <div className="error-message">{error}</div>}

      {loading && (
        <div className="no-data">
          <h3>Loading...</h3>
          <p>Fetching live weekly progress records.</p>
        </div>
      )}

      {!loading && filteredData.length === 0 && (
        <div className="no-data">
          <h3>No Weekly Progress Found</h3>
          <p>No weekly progress submissions match the current filters.</p>
        </div>
      )}

      {!loading && filteredData.length > 0 && (
        <div className="weekly-grid">
          {filteredData.map((item) => {
            const status = item.reviewStatus || item.status || "Submitted";
            const progress = item.percentage ?? 0;

            return (
              <div className="weekly-card" key={item.progressId}>
                <div className="weekly-top">
                  <div className="student-info">
                    <h3>{item.studentName || `Student ${item.studentId || ""}`}</h3>
                    <span>
                      {item.groupNumber !== "-" ? `${item.groupNumber} • ` : ""}
                      Guide: {item.guideName || "Not Assigned"}
                    </span>
                  </div>

                  <span className={getStatusClass(status)}>
                    {getStatusLabel(status)}
                  </span>
                </div>

                <div className="week-row">
                  {item.week || "Week"} • {item.projectTitle || "Project"}
                </div>

                <div className="progress-container">
                  <div className="progress-header">
                    <span>Weekly Completion</span>
                    <strong>{progress}%</strong>
                  </div>
                  <div className="progress-bar">
                    <div
                      className="progress-fill"
                      style={{ width: `${Math.min(100, progress * 10)}%` }}
                    />
                  </div>
                </div>

                <button
                  type="button"
                  className="view-btn"
                  onClick={() => setSelectedItem(item)}
                >
                  View Submission Details
                </button>
              </div>
            );
          })}
        </div>
      )}

      {selectedItem && (
        <div className="weekly-review-overlay" onClick={() => setSelectedItem(null)}>
          <div className="weekly-review-modal" onClick={(e) => e.stopPropagation()}>
            <div className="review-modal-header">
              <div>
                <h2>{selectedItem.studentName}</h2>
                <p>
                  {selectedItem.week} • {selectedItem.projectTitle}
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
                  <span className={`summary-status-tag ${getStatusClass(selectedItem.reviewStatus || selectedItem.status)}`}>
                    {getStatusLabel(selectedItem.reviewStatus || selectedItem.status)}
                  </span>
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
