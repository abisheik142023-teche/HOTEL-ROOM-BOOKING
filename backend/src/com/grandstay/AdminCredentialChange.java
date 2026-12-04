package com.grandstay;

import org.bson.Document;
import java.io.Console;
import java.util.Arrays;
import java.util.Scanner;

public class AdminCredentialChange {
    public static void main(String[] args) {
        DBConnection.connect();
        char[] currentPasswordChars = null;
        char[] newPasswordChars = null;
        try {
            Console console = System.console();
            Scanner scanner = console == null ? new Scanner(System.in) : null;

            String currentUsername;
            String newUsername;
            if (console != null) {
                currentUsername = console.readLine("Current admin username: ").trim();
                currentPasswordChars = console.readPassword("Current admin password: ");
                newUsername = console.readLine("New admin username: ").trim();
                newPasswordChars = console.readPassword("New admin password (minimum 8 characters): ");
            } else {
                System.out.print("Current admin username: ");
                currentUsername = scanner.nextLine().trim();
                System.out.print("Current admin password: ");
                currentPasswordChars = scanner.nextLine().toCharArray();
                System.out.print("New admin username: ");
                newUsername = scanner.nextLine().trim();
                System.out.print("New admin password (minimum 8 characters): ");
                newPasswordChars = scanner.nextLine().toCharArray();
                System.out.println("Note: password input is visible because this terminal does not support hidden input.");
            }

            String currentPassword = new String(currentPasswordChars);
            String newPassword = new String(newPasswordChars);
            Document existing = DBConnection.admins().find(new Document("username", currentUsername)).first();
            if (existing == null || !new AdminService().verifyAdmin(currentUsername, currentPassword)) {
                System.out.println("Current administrator credentials are incorrect. No changes made.");
            } else if (newUsername.length() < 3 || newUsername.length() > 30
                    || newPassword.length() < 8 || newPassword.length() > 100) {
                System.out.println("Invalid username or password length. No changes made.");
            } else if (!currentUsername.equals(newUsername)
                    && DBConnection.admins().find(new Document("username", newUsername)).first() != null) {
                System.out.println("That new username already exists. No changes made.");
            } else {
                String salt = AdminService.newSalt();
                DBConnection.admins().updateOne(new Document("username", currentUsername),
                        new Document("$set", new Document("username", newUsername)
                                .append("salt", salt)
                                .append("passwordHash", AdminService.hashPassword(newPassword, salt))));
                System.out.println("Admin credentials updated successfully. Log in again using the new credentials.");
            }
        } finally {
            if (currentPasswordChars != null) Arrays.fill(currentPasswordChars, '\0');
            if (newPasswordChars != null) Arrays.fill(newPasswordChars, '\0');
            DBConnection.close();
        }
    }
}
