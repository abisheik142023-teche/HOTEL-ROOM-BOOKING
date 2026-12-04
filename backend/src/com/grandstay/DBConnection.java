package com.grandstay;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

public class DBConnection {

    private static MongoClient client;
    private static MongoDatabase database;

    public static synchronized void connect() {
        if (database != null) {
            return;
        }

        String url = System.getenv("MONGODB_URI");

        if (url == null || url.isEmpty()) {
            throw new RuntimeException("MONGODB_URI is missing");
        }

        MongoClient newClient = MongoClients.create(url);
        try {
            MongoDatabase newDatabase = newClient.getDatabase("hotel_booking");
            newDatabase.runCommand(new Document("ping", 1));
            client = newClient;
            database = newDatabase;
            System.out.println("MongoDB connected");
        } catch (RuntimeException e) {
            newClient.close();
            throw new RuntimeException("Could not connect to MongoDB. Check that MongoDB is running and MONGODB_URI is correct.", e);
        }
    }

    public static MongoCollection<Document> rooms() {
        return database.getCollection("rooms");
    }

    public static MongoCollection<Document> bookings() {
        return database.getCollection("bookings");
    }

    public static MongoCollection<Document> admins() {
        return database.getCollection("admins");
    }

    public static synchronized void close() {
        if (client != null) {
            client.close();
        }
        client = null;
        database = null;
    }
}
