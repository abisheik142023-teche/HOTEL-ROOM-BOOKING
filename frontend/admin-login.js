let loginForm = document.getElementById("loginForm");
let loginButton = document.getElementById("loginButton");
let message = document.getElementById("message");

fetch("/api/admin/session").then(function (response) {
    if (response.ok) {
        window.location.href = "admin-dashboard.html";
    }
});

loginForm.addEventListener("submit", function (event) {
    event.preventDefault();

    loginButton.disabled = true;
    message.textContent = "";

    fetch("/api/admin/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
            username: document.getElementById("username").value.trim(),
            password: document.getElementById("password").value
        })
    })
        .then(function (response) {
            return response.json().then(function (data) {
                if (!response.ok) {
                    throw new Error(data.error);
                }
                window.location.href = "admin-dashboard.html";
            });
        })
        .catch(function (error) {
            message.textContent = error.message || "Could not connect to server";
            loginButton.disabled = false;
        });
});
