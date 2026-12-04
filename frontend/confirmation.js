let saved = sessionStorage.getItem("booking");

if (!saved) {
    document.getElementById("details").innerHTML =
        "<h2>Booking not found</h2><p>Please make a booking first.</p>";
} else {
    let booking = JSON.parse(saved);
    let nights = (new Date(booking.checkOut) - new Date(booking.checkIn)) / 86400000;

    document.getElementById("bookingId").textContent = booking.bookingId;
    document.getElementById("guestName").textContent = booking.guestName;
    document.getElementById("email").textContent = booking.email;
    document.getElementById("phone").textContent = booking.phone;
    document.getElementById("roomId").textContent = booking.roomId;
    document.getElementById("roomType").textContent = booking.roomType;
    document.getElementById("checkIn").textContent = booking.checkIn;
    document.getElementById("checkOut").textContent = booking.checkOut;
    document.getElementById("nights").textContent = nights;
    document.getElementById("guests").textContent = booking.guests;
    document.getElementById("totalPrice").textContent = "₹" + booking.totalPrice;
    document.getElementById("status").textContent = booking.status;
}
