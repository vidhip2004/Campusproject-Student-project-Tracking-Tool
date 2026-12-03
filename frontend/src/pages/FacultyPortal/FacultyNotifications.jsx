import { useCallback, useEffect, useState } from "react";
import "./FacultyNotifications.css";

function FacultyNotifications() {
  const [notifications, setNotifications] = useState([]);
  const [assignedStudents, setAssignedStudents] = useState([]);
  const [selectedStudentId, setSelectedStudentId] = useState("all");
  const [notificationType, setNotificationType] = useState("GENERAL");

  const [title, setTitle] = useState("");
  const [message, setMessage] = useState("");

  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);

  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const getFacultyInfo = useCallback(() => {
    const stored =
      JSON.parse(localStorage.getItem("faculty")) ||
      JSON.parse(localStorage.getItem("user")) ||
      {};
    return {
      facultyId: stored.facultyId || stored.id || localStorage.getItem("facultyId") || "",
      facultyName: stored.facultyName || stored.name || localStorage.getItem("facultyName") || "",
    };
  }, []);

  // ==========================================
  // FETCH ASSIGNED STUDENTS & NOTIFICATIONS
  // ==========================================

  const loadNotificationData = useCallback(async () => {
    const { facultyId, facultyName } = getFacultyInfo();

    const params = new URLSearchParams();
    if (facultyId) params.append("facultyId", facultyId);
    if (facultyName) params.append("facultyName", facultyName);
    const queryString = params.toString();

    const [studentRes, notifRes] = await Promise.all([
      fetch(`http://localhost:8081/api/faculty-assigned-students?${queryString}`),
      fetch(`http://localhost:8081/api/notifications/faculty?${queryString}`),
    ]);

    const studentsData = studentRes.ok ? await studentRes.json() : [];
    const notifData = notifRes.ok ? await notifRes.json() : [];

    return {
      students: Array.isArray(studentsData) ? studentsData : [],
      notifications: Array.isArray(notifData) ? notifData : [],
    };
  }, [getFacultyInfo]);

  useEffect(() => {
    let active = true;

    loadNotificationData()
      .then((data) => {
        if (!active) return;
        setError("");
        setAssignedStudents(data.students);
        setNotifications(data.notifications);
      })
      .catch((err) => {
        if (!active) return;
        console.error("Error loading notification page data:", err);
        setError("Unable to load notifications. Please try again.");
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [loadNotificationData]);

  // ==========================================
  // SEND NOTIFICATION
  // ==========================================

  const getRecipientLabel = (item) => {
    if (!item) return "All Assigned Students";
    if (item.targetScope === "ALL_ASSIGNED" || !item.studentId) {
      return item.recipientCount
        ? `All Assigned Students (${item.recipientCount})`
        : item.studentName || "All Assigned Students";
    }
    const st = assignedStudents.find((s) => Number(s.id) === Number(item.studentId));
    if (st) {
      return `${st.name} (${st.enrollment || st.department})`;
    }
    return item.studentName || `Student #${item.studentId}`;
  };

  const handleSendNotification = async (e) => {
    e.preventDefault();

    setError("");
    setSuccess("");

    if (assignedStudents.length === 0) {
      setError("No students are assigned to you. Notifications can only be sent to your assigned students.");
      return;
    }

    if (!title.trim()) {
      setError("Please enter a notification title.");
      return;
    }

    if (!message.trim()) {
      setError("Please enter a notification message.");
      return;
    }

    const isAllAssigned = selectedStudentId === "all";
    if (!isAllAssigned) {
      const targetExists = assignedStudents.some(
        (st) => Number(st.id) === Number(selectedStudentId)
      );
      if (!targetExists) {
        setError("Please select a valid student assigned to you.");
        return;
      }
    }

    const { facultyId, facultyName } = getFacultyInfo();
    const queryParams = new URLSearchParams();
    if (facultyId) queryParams.append("facultyId", facultyId);
    if (facultyName) queryParams.append("facultyName", facultyName);

    setSending(true);

    try {
      const response = await fetch(
        `http://localhost:8081/api/notifications?${queryParams.toString()}`,
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            title: title.trim(),
            message: message.trim(),
            type: notificationType,
            studentId: isAllAssigned ? null : Number(selectedStudentId),
            targetScope: isAllAssigned ? "ALL_ASSIGNED" : "STUDENT",
            facultyId: facultyId ? Number(facultyId) : null,
            facultyName: facultyName || null,
          }),
        }
      );

      if (!response.ok) {
        const errData = await response.json().catch(() => ({}));
        throw new Error(errData.message || "Failed to send notification");
      }

      const newNotification = await response.json();
      setNotifications((prev) => [newNotification, ...prev]);

      if (isAllAssigned) {
        const count = newNotification.recipientCount || assignedStudents.length;
        setSuccess(`Notification sent successfully to all ${count} assigned student${count === 1 ? "" : "s"}!`);
      } else {
        setSuccess(`Notification sent successfully to ${getRecipientLabel(newNotification)}!`);
      }

      // Clear form
      setTitle("");
      setMessage("");
    } catch (err) {
      console.error("Error sending notification:", err);
      setError(err.message || "Unable to send notification. Please try again.");
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="notification-page">
      {/* ======================================
          HEADER
      ====================================== */}
      <div className="notification-header">
        <h1>Faculty Notifications</h1>
        <p>
          Send announcements, viva schedules, and feedback directly to your assigned students.
        </p>
      </div>

      {/* ======================================
          CREATE / SEND NOTIFICATION
      ====================================== */}
      <div className="create-notification-card" style={{ background: "white", padding: "25px", borderRadius: "14px", boxShadow: "0 5px 18px rgba(0,0,0,.08)", marginBottom: "30px" }}>
        <h2 style={{ fontSize: "20px", color: "#1e293b", marginBottom: "8px" }}>Send Notification</h2>
        <p style={{ color: "#64748b", fontSize: "14px", marginBottom: "20px" }}>
          Share important information such as viva dates, submission deadlines, schedule changes, and remarks.
        </p>

        {success && (
          <div style={{ padding: "12px 16px", background: "#dcfce7", color: "#166534", borderRadius: "8px", marginBottom: "15px", fontWeight: "500", fontSize: "14px" }}>
            ✓ {success}
          </div>
        )}

        {error && (
          <div style={{ padding: "12px 16px", background: "#fee2e2", color: "#991b1b", borderRadius: "8px", marginBottom: "15px", fontWeight: "500", fontSize: "14px" }}>
            ✕ {error}
          </div>
        )}

        <form onSubmit={handleSendNotification}>
          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(240px, 1fr))", gap: "15px", marginBottom: "15px" }}>
            {/* Recipient Student */}
            <div>
              <label htmlFor="target-student" style={{ display: "block", marginBottom: "6px", fontWeight: "600", color: "#334155", fontSize: "14px" }}>
                Target Student
              </label>
              <select
                id="target-student"
                value={selectedStudentId}
                onChange={(e) => setSelectedStudentId(e.target.value)}
                disabled={assignedStudents.length === 0}
                style={{ width: "100%", padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1", outline: "none", fontSize: "14px" }}
              >
                <option value="all">
                  {assignedStudents.length > 0
                    ? `📢 All Assigned Students (${assignedStudents.length})`
                    : "📢 All Assigned Students (0 assigned)"}
                </option>
                {assignedStudents.map((st) => (
                  <option key={st.id} value={st.id}>
                    {st.name} ({st.enrollment || st.department})
                  </option>
                ))}
              </select>
            </div>

            {/* Notification Type */}
            <div>
              <label htmlFor="notification-type" style={{ display: "block", marginBottom: "6px", fontWeight: "600", color: "#334155", fontSize: "14px" }}>
                Category / Type
              </label>
              <select
                id="notification-type"
                value={notificationType}
                onChange={(e) => setNotificationType(e.target.value)}
                style={{ width: "100%", padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1", outline: "none", fontSize: "14px" }}
              >
                <option value="GENERAL">General Notice</option>
                <option value="VIVA">Viva / Presentation</option>
                <option value="SUBMISSION">Submission Reminder</option>
                <option value="DEADLINE">Deadline Alert</option>
                <option value="MEETING">Project Meeting</option>
                <option value="FEEDBACK">Review Feedback</option>
              </select>
            </div>
          </div>

          {/* Title */}
          <div style={{ marginBottom: "15px" }}>
            <label htmlFor="notification-title" style={{ display: "block", marginBottom: "6px", fontWeight: "600", color: "#334155", fontSize: "14px" }}>
              Notification Title
            </label>
            <input
              id="notification-title"
              type="text"
              placeholder="e.g. Viva Schedule & Presentation Guidelines"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              style={{ width: "100%", padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1", outline: "none", fontSize: "14px" }}
            />
          </div>

          {/* Message */}
          <div style={{ marginBottom: "20px" }}>
            <label htmlFor="notification-message" style={{ display: "block", marginBottom: "6px", fontWeight: "600", color: "#334155", fontSize: "14px" }}>
              Message Content
            </label>
            <textarea
              id="notification-message"
              placeholder="Enter message details, timings, classroom/lab numbers, or specific review remarks..."
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              rows="4"
              style={{ width: "100%", padding: "10px 12px", borderRadius: "8px", border: "1px solid #cbd5e1", outline: "none", fontSize: "14px", fontFamily: "inherit" }}
            />
          </div>

          {!loading && assignedStudents.length === 0 && (
            <div style={{ padding: "10px 14px", background: "#fef3c7", color: "#92400e", borderRadius: "8px", marginBottom: "15px", fontSize: "13.5px", fontWeight: "500" }}>
              No students are currently assigned to you. Only students assigned to you can receive your notifications.
            </div>
          )}

          {/* Send Button */}
          <button
            type="submit"
            disabled={sending || loading || assignedStudents.length === 0}
            style={{
              padding: "12px 24px",
              background: "#2563eb",
              color: "#ffffff",
              border: "none",
              borderRadius: "8px",
              fontSize: "15px",
              fontWeight: "600",
              cursor: sending || loading || assignedStudents.length === 0 ? "not-allowed" : "pointer",
              opacity: sending || loading || assignedStudents.length === 0 ? 0.7 : 1,
              transition: "background 0.2s"
            }}
          >
            {sending ? "Sending Notification..." : "✉ Send Notification"}
          </button>
        </form>
      </div>

      {/* ======================================
          SENT NOTIFICATIONS HISTORY
      ====================================== */}
      <div className="sent-notifications-section">
        <div style={{ marginBottom: "15px" }}>
          <h2 style={{ fontSize: "20px", color: "#1e293b", margin: "0 0 4px 0" }}>Sent Notifications History</h2>
          <p style={{ color: "#64748b", fontSize: "14px", margin: 0 }}>
            Notifications sent to your assigned students.
          </p>
        </div>

        {loading && (
          <p style={{ color: "#64748b", fontStyle: "italic", padding: "15px 0" }}>
            Loading notification history...
          </p>
        )}

        {!loading && notifications.length === 0 && (
          <div style={{ background: "white", padding: "30px", textAlign: "center", borderRadius: "12px", color: "#64748b" }}>
            No notifications sent yet. Use the form above to send an announcement.
          </div>
        )}

        {!loading && notifications.length > 0 && (
          <div style={{ display: "flex", flexDirection: "column", gap: "15px" }}>
            {notifications.map((item) => (
              <div
                key={item.id}
                style={{
                  background: "white",
                  padding: "18px 22px",
                  borderRadius: "12px",
                  boxShadow: "0 2px 10px rgba(0,0,0,0.05)",
                  borderLeft: "4px solid #2563eb"
                }}
              >
                <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", flexWrap: "wrap", gap: "10px", marginBottom: "8px" }}>
                  <div>
                    <h3 style={{ margin: "0 0 4px 0", fontSize: "16px", color: "#1e293b" }}>{item.title}</h3>
                    <div style={{ display: "flex", gap: "8px", flexWrap: "wrap", alignItems: "center" }}>
                      <span style={{ fontSize: "12px", background: "#e0e7ff", color: "#3730a3", padding: "2px 8px", borderRadius: "12px", fontWeight: "600" }}>
                        {item.type || "GENERAL"}
                      </span>
                      <span style={{ fontSize: "12px", color: "#64748b" }}>
                        To: <strong>{getRecipientLabel(item)}</strong>
                      </span>
                    </div>
                  </div>
                  <div style={{ textAlign: "right", fontSize: "12px", color: "#94a3b8" }}>
                    {item.createdAt ? new Date(item.createdAt).toLocaleString() : item.date || ""}
                  </div>
                </div>

                <p style={{ margin: "8px 0 0 0", color: "#334155", fontSize: "14px", lineHeight: "1.5", whiteSpace: "pre-wrap" }}>
                  {item.message}
                </p>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

export default FacultyNotifications;