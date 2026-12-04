package com.grandstay;

import com.mongodb.client.model.Filters;
import org.bson.Document;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BookingService {

    private static final ZoneId HOTEL_ZONE = ZoneId.of("Asia/Kolkata");

    private LocalDate today() {
        return LocalDate.now(HOTEL_ZONE);
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Please select check-in and check-out dates");
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Dates must be in YYYY-MM-DD format");
        }
    }

    private void checkDates(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn.isBefore(today())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }
    }

    private boolean isBooked(int roomId, String checkIn, String checkOut) {
        Document booking = DBConnection.bookings().find(Filters.and(
                Filters.eq("roomId", roomId),
                Filters.eq("status", "CONFIRMED"),
                Filters.lt("checkIn", checkOut),
                Filters.gt("checkOut", checkIn)
        )).first();

        return booking != null;
    }

    public List<Document> searchRooms(String checkIn, String checkOut,
                                      String roomType, int guests) {

        LocalDate start = parseDate(checkIn);
        LocalDate end = parseDate(checkOut);
        checkDates(start, end);

        if (guests < 1 || guests > 4) {
            throw new IllegalArgumentException("Guests must be between 1 and 4");
        }

        roomType = roomType == null || roomType.trim().isEmpty() ? "ALL" : roomType.trim().toUpperCase();

        if (!roomType.equals("ALL") && !roomType.equals("AC") && !roomType.equals("NON-AC")) {
            throw new IllegalArgumentException("Invalid room type");
        }

        List<Document> found = new ArrayList<>();

        for (Document room : DBConnection.rooms().find(Filters.eq("availability", true))) {

            Number roomIdValue = room.get("roomid", Number.class);
            Number capacityValue = room.get("capacity", Number.class);
            Number priceValue = room.get("price", Number.class);
            String type = room.getString("roomtype");
            if (roomIdValue == null || capacityValue == null || priceValue == null || type == null) continue;
            type = type.trim().toUpperCase();

            int roomId = roomIdValue.intValue();
            int capacity = capacityValue.intValue();
            if (capacity != guests) continue;
            if (!roomType.equals("ALL") && !roomType.equals(type)) continue;
            if (isBooked(roomId, start.toString(), end.toString())) continue;

            found.add(new Document("roomid", roomId)
                    .append("roomtype", type)
                    .append("capacity", capacity)
                    .append("price", priceValue.doubleValue())
                    .append("image", room.getString("image") == null ? "images/sample-room.jpeg" : room.getString("image"))
                    .append("bedType", room.getString("bedType"))
                    .append("roomSize", room.getString("roomSize"))
                    .append("description", room.getString("description"))
                    .append("availability", true));
        }

        List<Document> result = new ArrayList<>(found);

        result.sort((a, b) -> {
            int byPrice = Double.compare(a.get("price", Number.class).doubleValue(), b.get("price", Number.class).doubleValue());
            return byPrice != 0 ? byPrice : Integer.compare(a.getInteger("roomid"), b.getInteger("roomid"));
        });

        return result;
    }

    public synchronized Document createBooking(Document request) {

        int roomId = request.getInteger("roomId");
        int guests = request.getInteger("guests");
        String name = request.getString("guestName");
        String email = request.getString("email");
        String phone = request.getString("phone");

        if (name == null || name.trim().length() < 2 || name.trim().length() > 100) {
            throw new IllegalArgumentException("Please enter a valid name");
        }

        if (email == null || !email.matches("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException("Please enter a valid email address");
        }

        if (phone == null || !phone.matches("^\\+?[0-9 ()\\-]{7,20}$")) {
            throw new IllegalArgumentException("Please enter a valid phone number");
        }

        if (guests < 1 || guests > 4) {
            throw new IllegalArgumentException("Guests must be between 1 and 4");
        }

        LocalDate start = parseDate(request.getString("checkIn"));
        LocalDate end = parseDate(request.getString("checkOut"));
        checkDates(start, end);

        Document room = DBConnection.rooms().find(Filters.and(
                Filters.eq("roomid", roomId),
                Filters.eq("availability", true)
        )).first();

        if (room == null) {
            throw new IllegalArgumentException("Room is not available");
        }

        if (room.get("capacity", Number.class).intValue() != guests) {
            throw new IllegalArgumentException("Please select a room with capacity for exactly " + guests + " guest(s)");
        }

        if (isBooked(roomId, start.toString(), end.toString())) {
            throw new IllegalArgumentException("Room is already booked for these dates");
        }

        long nights = ChronoUnit.DAYS.between(start, end);
        double pricePerNight = room.get("price", Number.class).doubleValue();
        double total = BigDecimal.valueOf(pricePerNight)
                .multiply(BigDecimal.valueOf(nights))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();

        Document booking = new Document("bookingId", UUID.randomUUID().toString())
                .append("roomId", roomId)
                .append("guestName", name.trim())
                .append("email", email)
                .append("phone", phone)
                .append("checkIn", start.toString())
                .append("checkOut", end.toString())
                .append("guests", guests)
                .append("roomType", room.getString("roomtype"))
                .append("roomCapacity", room.get("capacity", Number.class).intValue())
                .append("pricePerNight", pricePerNight)
                .append("nights", nights)
                .append("totalPrice", total)
                .append("status", "CONFIRMED");

        DBConnection.bookings().insertOne(booking);
        booking.remove("_id");

        return booking;
    }

    public List<Document> getAllBookings() {
        List<Document> bookings = new ArrayList<>();
        for (Document booking : DBConnection.bookings().find()) {
            Number roomIdValue = booking.get("roomId", Number.class);
            Document room = roomIdValue == null ? null
                    : DBConnection.rooms().find(new Document("roomid", roomIdValue.intValue())).first();

            if (!booking.containsKey("roomType") && room != null) {
                booking.append("roomType", room.getString("roomtype"));
            }
            if (!booking.containsKey("roomCapacity") && room != null
                    && room.get("capacity") instanceof Number capacity) {
                booking.append("roomCapacity", capacity.intValue());
            }

            long nights = 0;
            String checkIn = booking.getString("checkIn");
            String checkOut = booking.getString("checkOut");
            try {
                if (checkIn != null && checkOut != null) {
                    LocalDate start = LocalDate.parse(checkIn);
                    LocalDate end = LocalDate.parse(checkOut);
                    if (end.isAfter(start)) nights = ChronoUnit.DAYS.between(start, end);
                }
            } catch (RuntimeException ignored) {
                // Keep malformed legacy records visible in history instead of failing the entire list.
            }

            Number pricePerNight = booking.get("pricePerNight", Number.class);
            Number totalPrice = booking.get("totalPrice", Number.class);
            if (pricePerNight == null && totalPrice != null && nights > 0) {
                pricePerNight = totalPrice.doubleValue() / nights;
                booking.append("pricePerNight", pricePerNight.doubleValue());
            }
            if (totalPrice == null && pricePerNight != null && nights > 0) {
                totalPrice = BigDecimal.valueOf(pricePerNight.doubleValue())
                        .multiply(BigDecimal.valueOf(nights)).setScale(2, RoundingMode.HALF_UP);
                booking.append("totalPrice", ((BigDecimal) totalPrice).doubleValue());
            }

            booking.put("nights", nights);
            booking.remove("_id");
            bookings.add(booking);
        }
        bookings.sort((a, b) -> String.valueOf(b.get("checkIn", String.class))
                .compareTo(String.valueOf(a.get("checkIn", String.class))));
        return bookings;
    }

    public synchronized void cancelBooking(String bookingId) {
        Document booking = DBConnection.bookings().find(new Document("bookingId", bookingId)).first();
        if (booking == null) {
            throw new IllegalArgumentException("Booking not found");
        }
        if (!"CONFIRMED".equals(booking.getString("status"))) {
            throw new IllegalArgumentException("Only confirmed bookings can be cancelled");
        }
        DBConnection.bookings().updateOne(
                new Document("bookingId", bookingId).append("status", "CONFIRMED"),
                new Document("$set", new Document("status", "CANCELLED")));
    }
}
