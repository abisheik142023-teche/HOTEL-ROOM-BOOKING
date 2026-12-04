function loadDashboard() {
    fetch("/api/admin/dashboard")
        .then(function (response) {
            if (response.status === 401) {
                window.location.href = "admin-login.html";
                return null;
            }
            if (!response.ok) throw new Error("Could not load dashboard");
            return response.json();
        })
        .then(function (data) {
            if (!data) return;
            document.getElementById("totalRooms").textContent = data.totalRooms;
            document.getElementById("availableRooms").textContent = data.availableRooms;
            document.getElementById("bookedRooms").textContent = data.bookedRooms;
            document.getElementById("totalBookings").textContent = data.totalBookings;
        })
        .catch(function (error) {
            document.getElementById("message").textContent = error.message;
        });
}

document.getElementById("logoutButton").addEventListener("click", function () {
    fetch("/api/admin/logout", { method: "POST" }).finally(function () {
        window.location.href = "admin-login.html";
    });
});
loadDashboard();
