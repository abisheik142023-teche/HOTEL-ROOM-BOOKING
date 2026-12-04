let searchForm = document.getElementById("searchForm");
let checkIn = document.getElementById("checkIn");
let checkOut = document.getElementById("checkOut");

function formatDate(date) {
    let month = String(date.getMonth() + 1).padStart(2, "0");
    let day = String(date.getDate()).padStart(2, "0");
    return date.getFullYear() + "-" + month + "-" + day;
}

checkIn.min = formatDate(new Date());
checkOut.min = formatDate(new Date());

checkIn.addEventListener("change", function () {
    let nextDay = new Date(checkIn.value);
    nextDay.setDate(nextDay.getDate() + 1);
    checkOut.min = formatDate(nextDay);

    if (checkOut.value <= checkIn.value) {
        checkOut.value = "";
    }
});

searchForm.addEventListener("submit", function (event) {
    event.preventDefault();

    if (checkOut.value <= checkIn.value) {
        alert("Check-out date must be after check-in date");
        return;
    }

    sessionStorage.setItem("checkIn", checkIn.value);
    sessionStorage.setItem("checkOut", checkOut.value);
    sessionStorage.setItem("roomType", document.getElementById("roomType").value);
    sessionStorage.setItem("guests", document.getElementById("guests").value);

    window.location.href = "rooms.html";
});
