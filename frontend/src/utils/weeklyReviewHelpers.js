/**
 * Normalize backend/UI weekly review status strings into canonical keys.
 */
export const normalizeWeeklyStatus = (itemOrStatus) => {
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

/**
 * Return canonical key, display label, and CSS class for a weekly report status.
 */
export const getWeeklyStatusMeta = (itemOrStatus) => {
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

/**
 * Derive a stable React key / map key for a grouped student row.
 */
export const getStudentGroupKey = (group, index) => {
  if (group?.studentId != null) return String(group.studentId);
  if (group?.studentName) return `name-${group.studentName}-${index}`;
  return `row-${index}`;
};

/**
 * Resolve the active week string, report object, and week list for a grouped student row.
 */
export const getActiveReportForGroup = (group, selectedWeekByStudent, key) => {
  const availableWeeks = Array.isArray(group?.availableWeeks) ? group.availableWeeks : [];
  const chosenWeek = selectedWeekByStudent[key];
  const activeWeek =
    chosenWeek && availableWeeks.includes(chosenWeek)
      ? chosenWeek
      : group?.defaultWeek || availableWeeks[availableWeeks.length - 1] || "";

  const activeReport =
    (activeWeek && group?.reportsByWeek?.[activeWeek]) ||
    group?.selectedReport ||
    null;

  return { activeWeek, activeReport, availableWeeks };
};

/**
 * Preserve valid user-selected weeks across refreshes or fall back to each student's default week.
 */
export const mergeSelectedWeeks = (prevSelection, groups) => {
  const next = {};
  groups.forEach((group, idx) => {
    const key = getStudentGroupKey(group, idx);
    const available = Array.isArray(group?.availableWeeks) ? group.availableWeeks : [];
    const prevChoice = prevSelection[key];
    if (prevChoice && available.includes(prevChoice)) {
      next[key] = prevChoice;
    } else {
      next[key] = group?.defaultWeek || available[available.length - 1] || "";
    }
  });
  return next;
};

/**
 * When a status filter is selected, switch each student's active week to their latest
 * week matching that status if the currently selected week does not match.
 */
export const selectMatchingWeeksForStatus = (prevSelection, groups, targetStatus) => {
  if (!targetStatus) return prevSelection;
  const next = { ...prevSelection };
  groups.forEach((group, idx) => {
    const key = getStudentGroupKey(group, idx);
    const { availableWeeks, activeReport } = getActiveReportForGroup(group, prevSelection, key);
    if (activeReport && getWeeklyStatusMeta(activeReport).key === targetStatus) {
      return;
    }
    const matchingWeek = [...availableWeeks]
      .reverse()
      .find((wk) => {
        const report = group?.reportsByWeek?.[wk];
        return report && getWeeklyStatusMeta(report).key === targetStatus;
      });
    if (matchingWeek) {
      next[key] = matchingWeek;
    }
  });
  return next;
};
