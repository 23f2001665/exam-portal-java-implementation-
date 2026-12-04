// services/getUserDashboard.js
export function getUserDashboard(role) {
  switch (role) {
    case "admin":
      return { name: "AdminDashboard" };

    case "examiner":
      return { name: "ExaminerDashboard" };

    case "student":
      return { name: "StudentDashboard" };

    default:
      return { name: "Login" };
  }
}
