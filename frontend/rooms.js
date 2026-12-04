let checkIn = sessionStorage.getItem("checkIn");
let checkOut = sessionStorage.getItem("checkOut");
let roomType = sessionStorage.getItem("roomType");
let guests = sessionStorage.getItem("guests");

let roomList = document.getElementById("roomList");

document.getElementById("showCheckIn").textContent = checkIn || "-";
document.getElementById("showCheckOut").textContent = checkOut || "-";
document.getElementById("showRoomType").textContent = roomType || "-";
document.getElementById("showGuests").textContent = guests || "-";

if (!checkIn || !checkOut || !roomType || !guests) {
    roomList.innerHTML = "<p>Please search for rooms from the home page.</p>";
} else {
    loadRooms();
}

function loadRooms() {
    let url = "/api/rooms/search?checkIn=" + encodeURIComponent(checkIn) +
        "&checkOut=" + encodeURIComponent(checkOut) +
        "&roomType=" + encodeURIComponent(roomType) +
        "&guests=" + guests;

    fetch(url)
        .then(function (response) {
            return response.json().then(function (data) {
                if (!response.ok) {
                    throw new Error(data.error);
                }
                return data;
            });
        })
        .then(function (rooms) {
            showRooms(rooms);
        })
        .catch(function (error) {
            roomList.innerHTML = "<p class='error'>" + (error.message || "Could not connect to server") + "</p>";
        });
}

function escapeHTML(value) {
    return String(value == null ? "" : value).replace(/[&<>"']/g, function (character) {
        return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[character];
    });
}

function showRooms(rooms) {
    roomList.innerHTML = "";

    if (rooms.length === 0) {
        roomList.innerHTML = "<p>No rooms found. Try different dates or room type.</p>";
        return;
    }

    let nights = (new Date(checkOut) - new Date(checkIn)) / 86400000;

    rooms.forEach(function (room) {
        let card = document.createElement("div");
        card.className = "card";

        card.innerHTML =
            "<img src='" + escapeHTML(room.image) + "' alt='Room'>" +
            "<h3>" + escapeHTML(room.roomtype) + " Room</h3>" +
            "<p>Room ID: " + escapeHTML(room.roomid) + "</p>" +
            "<p>Capacity: " + escapeHTML(room.capacity) + " guests</p>" +
            "<p>Bed: " + escapeHTML(room.bedType) + " | Size: " + escapeHTML(room.roomSize) + "</p>" +
            "<p>" + escapeHTML(room.description) + "</p>" +
            "<div class='room-facilities'><strong>Facilities:</strong> " +
                ["Wi-Fi", "Television", "Balcony", "Room Service", "Parking", "Mini Fridge", "Hot Water", "Work Desk", "Wardrobe"].map(escapeHTML).join(" · ") + "</div>" +
            "<p>Price: ₹" + escapeHTML(room.price) + " per night</p>" +
            "<p><b>Total for " + nights + " night(s): ₹" + room.price * nights + "</b></p>" +
            "<button class='btn'>Book Now</button>";

        card.querySelector("button").addEventListener("click", function () {
            sessionStorage.setItem("roomType", room.roomtype);
            window.location.href = "booking.html?roomId=" + room.roomid;
        });

        roomList.appendChild(card);
    });
}
