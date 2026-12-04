let roomId = new URLSearchParams(window.location.search).get("roomId");

let checkIn = sessionStorage.getItem("checkIn");
let checkOut = sessionStorage.getItem("checkOut");
let roomType = sessionStorage.getItem("roomType");
let guests = sessionStorage.getItem("guests");

let bookingForm = document.getElementById("bookingForm");
let bookButton = document.getElementById("bookButton");
let message = document.getElementById("message");

document.getElementById("roomId").textContent = roomId || "-";
document.getElementById("checkIn").textContent = checkIn || "-";
document.getElementById("checkOut").textContent = checkOut || "-";
document.getElementById("roomType").textContent = roomType || "-";
document.getElementById("guests").textContent = guests || "-";

if (!roomId || !checkIn || !checkOut || !guests) {
    bookButton.disabled = true;
    message.textContent = "Booking details are missing. Please search for a room again.";
}

bookingForm.addEventListener("submit", function (event) {
    event.preventDefault();

    let booking = {
        roomId: roomId,
        checkIn: checkIn,
        checkOut: checkOut,
        guests: guests,
        guestName: document.getElementById("guestName").value.trim(),
        email: document.getElementById("email").value.trim(),
        phone: document.getElementById("phone").value.trim()
    };

    bookButton.disabled = true;
    bookButton.textContent = "Processing...";
    message.textContent = "";

    fetch("/api/bookings", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(booking)
    })
        .then(function (response) {
            return response.json().then(function (data) {
                if (!response.ok) {
                    throw new Error(data.error);
                }
                return data;
            });
        })
        .then(function (result) {
            result.roomType = roomType;
            sessionStorage.setItem("booking", JSON.stringify(result));
            window.location.href = "confirmation.html";
        })
        .catch(function (error) {
            message.textContent = error.message || "Could not connect to server";
            bookButton.disabled = false;
            bookButton.textContent = "Confirm Booking";
        });
});
