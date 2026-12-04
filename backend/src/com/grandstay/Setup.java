package com.grandstay;

import org.bson.Document;
import java.io.Console;
import java.util.Arrays;
import java.util.Scanner;

public class Setup {
    public static void main(String[] args) {
        DBConnection.connect();
        try {
            createSampleRooms();
            createFirstAdmin();
        } finally {
            DBConnection.close();
        }
    }

    // Ensures 5 active rooms for each of the 8 exact capacity/type combinations.
    // Existing rooms and bookings are not deleted or modified.
    static void createSampleRooms() {
        final int minimumPerCombination = 5;
        String[] types = { "AC", "NON-AC" };
        String[] beds = { "Single", "Double", "Queen", "Twin" };
        int nextId = 100;
        for (Document existing : DBConnection.rooms().find()) {
            Number id = existing.get("roomid", Number.class);
            if (id != null) nextId = Math.max(nextId, id.intValue());
        }

        int added = 0;
        for (String type : types) {
            for (int capacity = 1; capacity <= 4; capacity++) {
                long count = DBConnection.rooms().countDocuments(new Document("roomtype", type)
                        .append("capacity", capacity).append("availability", true));
                while (count < minimumPerCombination) {
                    nextId++;
                    double price = (type.equals("AC") ? 1800 : 1000) + capacity * 300 + (count % 3) * 150;
                    DBConnection.rooms().insertOne(new Document("roomid", nextId)
                            .append("roomtype", type)
                            .append("capacity", capacity)
                            .append("price", price)
                            .append("image", RoomAdminService.ROOM_IMAGE)
                            .append("availability", true)
                            .append("bedType", beds[capacity - 1])
                            .append("description", "Comfortable room for a relaxing stay.")
                            .append("roomSize", (120 + capacity * 35) + " sq. ft."));
                    count++;
                    added++;
                }
            }
        }
        if (added == 0) {
            System.out.println("Room inventory check complete. Every filter combination already has at least " + minimumPerCombination + " active rooms.");
        } else {
            System.out.println("Room inventory check complete. Added " + added + " room(s) to fill missing filter combinations (minimum " + minimumPerCombination + " active rooms per guest-count/type).");
        }
    }

    static void createFirstAdmin() {
        if (DBConnection.admins().countDocuments() > 0) {
            System.out.println("An admin account already exists. It was NOT changed.");
            return;
        }
        Console console = System.console();
        Scanner scanner = console == null ? new Scanner(System.in) : null;
        String username;
        char[] passwordChars;
        if (console != null) {
            username = console.readLine("Admin username (3-30 characters): ").trim();
            passwordChars = console.readPassword("Admin password (8-100 characters): ");
        } else {
            System.out.print("Admin username (3-30 characters): ");
            username = scanner.nextLine().trim();
            System.out.print("Admin password (8-100 characters): ");
            passwordChars = scanner.nextLine().toCharArray();
            System.out.println("Note: password input is visible because this terminal does not support hidden input.");
        }
        String password = new String(passwordChars);
        if (username.length() < 3 || username.length() > 30 || password.length() < 8 || password.length() > 100) {
            System.out.println("Invalid username or password. Admin not created.");
        } else {
            String salt = AdminService.newSalt();
            DBConnection.admins().insertOne(new Document("username", username)
                    .append("salt", salt)
                    .append("passwordHash", AdminService.hashPassword(password, salt)));
            System.out.println("Admin account created successfully: " + username);
        }
        Arrays.fill(passwordChars, '\0');
    }
}
