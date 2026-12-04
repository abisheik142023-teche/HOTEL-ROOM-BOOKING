let allRooms = [];
let allBookings = [];
let editingRoomId = null;
const message = document.getElementById("message");
const roomForm = document.getElementById("roomForm");
const roomFormSection = document.getElementById("roomFormSection");

function apiRequest(url, method, body) {
    const options = { method: method, headers: { "Content-Type": "application/json" } };
    if (body) options.body = JSON.stringify(body);
    return fetch(url, options).then(function (response) {
        return response.json().catch(function () { return {}; }).then(function (data) {
            if (response.status === 401) {
                window.location.href = "admin-login.html";
                throw new Error("Please login first");
            }
            if (!response.ok) throw new Error(data.error || "Request failed");
            return data;
        });
    });
}

function escapeHTML(value) {
    return String(value == null ? "" : value).replace(/[&<>"']/g, function (character) {
        return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[character];
    });
}

function loadData() {
    Promise.all([apiRequest("/api/admin/rooms", "GET"), apiRequest("/api/admin/bookings", "GET")])
        .then(function (results) {
            allRooms = results[0];
            allBookings = results[1];
            renderRooms();
            renderBookings();
        })
        .catch(function (error) { message.textContent = error.message; });
}

function roomCard(room) {
    const card = document.createElement("article");
    card.className = "room-card compact-room-card";
    const status = room.availability !== true ? "Inactive" : (room.bookedToday ? "Occupied today" : "Available today");
    card.innerHTML =
        "<h3>Room " + escapeHTML(room.roomid) + "</h3>" +
        "<p><strong>Type:</strong> " + escapeHTML(room.roomtype) + "</p>" +
        "<p><strong>Capacity:</strong> " + escapeHTML(room.capacity) + " Guests</p>" +
        "<p><strong>Price:</strong> ₹" + escapeHTML(Number(room.price).toLocaleString("en-IN")) + " / night</p>" +
        "<p><strong>Status:</strong> " + status + "</p>" +
        "<div class='card-actions'><button class='edit-button'>Edit</button>" +
        "<button class='toggle-button secondary'>Deactivate</button>" +
        "<button class='delete-button danger'>Delete</button></div>";
    card.querySelector(".edit-button").addEventListener("click", function () { editRoom(room); });
    card.querySelector(".toggle-button").addEventListener("click", function () { toggleRoom(room); });
    card.querySelector(".delete-button").addEventListener("click", function () { deleteRoom(room.roomid); });
    return card;
}

function renderRooms() {
    const availableContainer = document.getElementById("availableRoomContainer");
    const inactiveContainer = document.getElementById("inactiveRoomContainer");
    availableContainer.innerHTML = "";
    inactiveContainer.innerHTML = "";
    const activeRooms = allRooms.filter(function (room) { return room.availability === true; });
    const inactiveRooms = allRooms.filter(function (room) { return room.availability !== true; });
    if (activeRooms.length === 0) availableContainer.innerHTML = "<p>No active rooms.</p>";
    activeRooms.forEach(function (room) { availableContainer.appendChild(roomCard(room)); });
    if (inactiveRooms.length === 0) inactiveContainer.innerHTML = "<p>No inactive rooms.</p>";
    inactiveRooms.forEach(function (room) {
        const card = roomCard(room);
        card.querySelector(".toggle-button").textContent = "Activate";
        inactiveContainer.appendChild(card);
    });
}

function renderBookings() {
    const body = document.getElementById("bookingsBody");
    body.innerHTML = "";
    if (allBookings.length === 0) {
        body.innerHTML = "<tr><td colspan='13'>There is no booking history yet.</td></tr>";
        return;
    }
    allBookings.forEach(function (booking) {
        const row = document.createElement("tr");
        row.innerHTML =
            "<td>" + escapeHTML(booking.bookingId) + "</td>" +
            "<td>" + escapeHTML(booking.roomId) + "</td>" +
            "<td>" + escapeHTML(booking.roomType || "-") + "</td>" +
            "<td>" + escapeHTML(booking.roomCapacity || booking.guests) + "</td>" +
            "<td>" + escapeHTML(booking.guestName) + "</td>" +
            "<td>" + escapeHTML(booking.phone) + "<br>" + escapeHTML(booking.email) + "</td>" +
            "<td>" + escapeHTML(booking.checkIn) + "</td>" +
            "<td>" + escapeHTML(booking.checkOut) + "</td>" +
            "<td>" + escapeHTML(booking.nights) + "</td>" +
            "<td>₹" + escapeHTML(Number(booking.pricePerNight || 0).toLocaleString("en-IN")) + "</td>" +
            "<td>₹" + escapeHTML(Number(booking.totalPrice || 0).toLocaleString("en-IN")) + "</td>" +
            "<td><span class='status " + (booking.status === "CONFIRMED" ? "confirmed" : "cancelled") + "'>" + escapeHTML(booking.status || "UNKNOWN") + "</span></td>" +
            "<td><button class='edit-booked-room secondary'>Edit Room</button> " +
                (booking.status === "CONFIRMED" ? "<button class='cancel-booking danger'>Cancel</button>" : "") + "</td>";
        row.querySelector(".edit-booked-room").addEventListener("click", function () {
            const room = allRooms.find(function (item) { return Number(item.roomid) === Number(booking.roomId); });
            if (room) editRoom(room);
            else message.textContent = "The room record for this booking was not found.";
        });
        const cancelButton = row.querySelector(".cancel-booking");
        if (cancelButton) {
            cancelButton.addEventListener("click", function () { cancelBooking(booking.bookingId); });
        }
        body.appendChild(row);
    });
}

function openForm() {
    roomFormSection.style.display = "block";
    roomFormSection.scrollIntoView({ behavior: "smooth" });
}

function closeForm() {
    roomForm.reset();
    editingRoomId = null;
    document.getElementById("roomid").readOnly = false;
    document.getElementById("formTitle").textContent = "Add Room";
    document.getElementById("saveButton").textContent = "Save Room";
    roomFormSection.style.display = "none";
}

function editRoom(room) {
    editingRoomId = Number(room.roomid);
    document.getElementById("roomid").value = room.roomid;
    document.getElementById("roomid").readOnly = true;
    document.getElementById("roomtype").value = room.roomtype;
    document.getElementById("capacity").value = room.capacity;
    document.getElementById("price").value = room.price;
    document.getElementById("availability").checked = room.availability === true;
    document.getElementById("formTitle").textContent = "Edit Room " + room.roomid;
    document.getElementById("saveButton").textContent = "Update Room";
    openForm();
}

function toggleRoom(room) {
    const nextState = !room.availability;
    const action = nextState ? "activate" : "deactivate";
    if (!confirm("Are you sure you want to " + action + " Room " + room.roomid + "? Existing booking records will be preserved.")) return;
    saveRoom(room.roomid, {
        roomid: room.roomid, roomtype: room.roomtype, capacity: room.capacity,
        price: room.price, availability: nextState
    });
}

function deleteRoom(roomId) {
    if (!confirm("Delete Room " + roomId + "? Rooms with booking history cannot be deleted.")) return;
    apiRequest("/api/admin/rooms/" + roomId, "DELETE")
        .then(function (data) { message.textContent = data.message; loadData(); })
        .catch(function (error) { message.textContent = error.message; });
}

function cancelBooking(bookingId) {
    if (!confirm("Cancel booking " + bookingId + "? The booking record will be retained.")) return;
    apiRequest("/api/admin/bookings/" + encodeURIComponent(bookingId) + "/cancel", "PUT")
        .then(function (data) { message.textContent = data.message; loadData(); })
        .catch(function (error) { message.textContent = error.message; });
}

function saveRoom(roomId, room) {
    const url = roomId == null ? "/api/admin/rooms" : "/api/admin/rooms/" + roomId;
    const method = roomId == null ? "POST" : "PUT";
    apiRequest(url, method, room)
        .then(function (data) { message.textContent = data.message; closeForm(); loadData(); })
        .catch(function (error) { message.textContent = error.message; });
}

roomForm.addEventListener("submit", function (event) {
    event.preventDefault();
    const room = {
        roomid: Number(document.getElementById("roomid").value),
        roomtype: document.getElementById("roomtype").value,
        capacity: Number(document.getElementById("capacity").value),
        price: Number(document.getElementById("price").value),
        availability: document.getElementById("availability").checked
    };
    saveRoom(editingRoomId, room);
});

document.getElementById("addRoomButton").addEventListener("click", function () { closeForm(); openForm(); });
document.getElementById("cancelButton").addEventListener("click", closeForm);
document.getElementById("logoutButton").addEventListener("click", function () {
    fetch("/api/admin/logout", { method: "POST" }).finally(function () { window.location.href = "admin-login.html"; });
});
loadData();
