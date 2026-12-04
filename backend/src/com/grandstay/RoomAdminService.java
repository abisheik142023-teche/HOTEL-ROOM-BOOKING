package com.grandstay;

import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RoomAdminService {

    public static final String ROOM_IMAGE = "images/sample-room.jpeg";
    private static final ZoneId HOTEL_ZONE = ZoneId.of("Asia/Kolkata");

    private String today() {
        return LocalDate.now(HOTEL_ZONE).toString();
    }

    public List<Document> getAllRooms() {
        List<Document> list = new ArrayList<>();
        DBConnection.rooms().find().sort(Sorts.ascending("roomid")).into(list);
        List<Document> result = new ArrayList<>();
        for (Document room : list) {
            int roomId = room.get("roomid", Number.class).intValue();
            boolean bookedToday = DBConnection.bookings().find(Filters.and(
                    Filters.eq("roomId", roomId),
                    Filters.eq("status", "CONFIRMED"),
                    Filters.lte("checkIn", today()),
                    Filters.gt("checkOut", today())
            )).first() != null;
            result.add(new Document("roomid", roomId)
                    .append("roomtype", room.getString("roomtype"))
                    .append("capacity", room.get("capacity", Number.class).intValue())
                    .append("price", room.get("price", Number.class).doubleValue())
                    .append("availability", Boolean.TRUE.equals(room.getBoolean("availability")))
                    .append("bookedToday", bookedToday));
        }
        return result;
    }

    private boolean roomExists(int roomId) {
        return DBConnection.rooms().find(new Document("roomid", roomId)).first() != null;
    }

    private boolean hasBookings(int roomId) {
        return DBConnection.bookings().find(new Document("roomId", roomId)).first() != null;
    }

    private void validate(Document room) {
        if (room.get("roomid", Number.class) == null || room.get("capacity", Number.class) == null || room.get("price", Number.class) == null) {
            throw new IllegalArgumentException("Room ID, capacity and price are required");
        }
        int roomId = room.get("roomid", Number.class).intValue();
        String type = room.getString("roomtype");
        int capacity = room.get("capacity", Number.class).intValue();
        double price = room.get("price", Number.class).doubleValue();

        if (roomId < 1) throw new IllegalArgumentException("Enter a valid room ID");
        if (!"AC".equals(type) && !"NON-AC".equals(type)) throw new IllegalArgumentException("Room type must be AC or NON-AC");
        if (capacity < 1 || capacity > 4) throw new IllegalArgumentException("Capacity must be 1 to 4");
        if (!Double.isFinite(price) || price <= 0) throw new IllegalArgumentException("Enter a valid price");
    }

    public void addRoom(Document room) {
        validate(room);
        int roomId = room.get("roomid", Number.class).intValue();
        if (roomExists(roomId)) throw new IllegalArgumentException("Room ID already exists");
        room.put("image", ROOM_IMAGE);
        DBConnection.rooms().insertOne(room);
    }

    public void updateRoom(int roomId, Document room) {
        room.put("roomid", roomId);
        validate(room);
        if (!roomExists(roomId)) throw new IllegalArgumentException("Room not found");

        Document existingRoom = DBConnection.rooms().find(new Document("roomid", roomId)).first();
        int newCapacity = room.get("capacity", Number.class).intValue();
        String newType = room.getString("roomtype");
        boolean newActiveState = Boolean.TRUE.equals(room.getBoolean("availability"));

        for (Document booking : DBConnection.bookings().find(Filters.and(
                Filters.eq("roomId", roomId),
                Filters.eq("status", "CONFIRMED"),
                Filters.gt("checkOut", today())))) {
            int bookedGuests = booking.get("guests", Number.class).intValue();
            if (bookedGuests != newCapacity) {
                throw new IllegalArgumentException("Capacity must remain exactly " + bookedGuests + " for this room because it has a confirmed future booking");
            }
            String bookedType = booking.getString("roomType");
            if (bookedType == null) bookedType = existingRoom.getString("roomtype");
            if (bookedType != null && !bookedType.equalsIgnoreCase(newType)) {
                throw new IllegalArgumentException("Room type cannot be changed while a confirmed future booking exists");
            }
            if (!newActiveState && Boolean.TRUE.equals(existingRoom.getBoolean("availability"))) {
                throw new IllegalArgumentException("This room has a confirmed future booking and cannot be deactivated until that booking is completed or cancelled");
            }
        }

        Document changes = new Document("roomtype", newType)
                .append("capacity", newCapacity)
                .append("price", room.get("price", Number.class).doubleValue())
                .append("availability", newActiveState);
        DBConnection.rooms().updateOne(new Document("roomid", roomId), new Document("$set", changes));
    }

    public void deleteRoom(int roomId) {
        if (!roomExists(roomId)) throw new IllegalArgumentException("Room not found");
        if (hasBookings(roomId)) throw new IllegalArgumentException("This room has booking history and cannot be deleted. Deactivate it instead.");
        DBConnection.rooms().deleteOne(new Document("roomid", roomId));
    }

    public long getBookedRoomCountToday() {
        Set<Integer> roomIds = new HashSet<>();
        for (Document booking : DBConnection.bookings().find(Filters.and(
                Filters.eq("status", "CONFIRMED"),
                Filters.lte("checkIn", today()),
                Filters.gt("checkOut", today())))) {
            roomIds.add(booking.get("roomId", Number.class).intValue());
        }
        return roomIds.size();
    }

    public long getAvailableRoomCountToday() {
        long count = 0;
        for (Document room : DBConnection.rooms().find(new Document("availability", true))) {
            int roomId = room.get("roomid", Number.class).intValue();
            boolean booked = DBConnection.bookings().find(Filters.and(
                    Filters.eq("roomId", roomId), Filters.eq("status", "CONFIRMED"),
                    Filters.lte("checkIn", today()), Filters.gt("checkOut", today()))).first() != null;
            if (!booked) count++;
        }
        return count;
    }
}
