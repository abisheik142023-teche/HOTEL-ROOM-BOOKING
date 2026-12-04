package com.grandstay;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bson.Document;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;

public class Main {

    static Gson gson = new Gson();
    static BookingService bookingService = new BookingService();
    static AdminService adminService = new AdminService();
    static RoomAdminService roomService = new RoomAdminService();

    static Map<String, long[]> loginFailures = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {

        DBConnection.connect();

        int port = 8080;
        String configuredPort = System.getenv("PORT");
        if (configuredPort != null && !configuredPort.isBlank()) {
            try {
                port = Integer.parseInt(configuredPort.trim());
            } catch (NumberFormatException e) {
                DBConnection.close();
                throw new IllegalArgumentException("PORT must be a number between 1 and 65535", e);
            }
        }
        if (port < 1 || port > 65535) {
            DBConnection.close();
            throw new IllegalArgumentException("PORT must be a number between 1 and 65535");
        }

        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress(port), 0);
        } catch (IOException e) {
            DBConnection.close();
            throw e;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(1);
            DBConnection.close();
        }, "grandstay-shutdown"));

        server.createContext("/api/admin/login", exchange -> handle(exchange, Main::login));
        server.createContext("/api/admin/logout", exchange -> handle(exchange, Main::logout));
        server.createContext("/api/admin/session", exchange -> handle(exchange, Main::session));
        server.createContext("/api/admin/dashboard", exchange -> handle(exchange, Main::dashboard));
        server.createContext("/api/admin/rooms", exchange -> handle(exchange, Main::adminRooms));
        server.createContext("/api/admin/bookings", exchange -> handle(exchange, Main::adminBookings));
        server.createContext("/api/rooms/search", exchange -> handle(exchange, Main::searchRooms));
        server.createContext("/api/bookings", exchange -> handle(exchange, Main::createBooking));
        server.createContext("/", Main::serveFile);

        server.start();

        System.out.println("Website: http://localhost:" + port);
        System.out.println("Admin:   http://localhost:" + port + "/admin-login.html");
    }

    interface Route {
        void run(HttpExchange exchange) throws Exception;
    }

    static void handle(HttpExchange exchange, Route route) throws IOException {
        try {
            route.run(exchange);
        } catch (IllegalArgumentException e) {
            send(exchange, error(e.getMessage()), 400);
        } catch (Exception e) {
            e.printStackTrace();
            send(exchange, error("Server error"), 500);
        }
    }

    static String error(String message) {
        return gson.toJson(new Document("error", message));
    }

    static void send(HttpExchange exchange, String json, int status) throws IOException {
        byte[] data = json.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, data.length);
        exchange.getResponseBody().write(data);
        exchange.close();
    }

    static void sendMessage(HttpExchange exchange, String message, int status) throws IOException {
        send(exchange, gson.toJson(new Document("message", message)), status);
    }

    static JsonObject readJson(HttpExchange exchange) throws IOException {
        byte[] bodyBytes = exchange.getRequestBody().readNBytes(65537);
        if (bodyBytes.length > 65536) {
            throw new IllegalArgumentException("Request is too large");
        }
        String body = new String(bodyBytes, StandardCharsets.UTF_8);

        try {
            return JsonParser.parseString(body).getAsJsonObject();
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid request");
        }
    }

    static String getText(JsonObject json, String field) {
        JsonElement value = json.get(field);

        if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
                || value.getAsString().trim().isEmpty()) {
            throw new IllegalArgumentException(field + " is required");
        }

        return value.getAsString().trim();
    }

    static String getPassword(JsonObject json, String field) {
        JsonElement value = json.get(field);
        if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
                || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(field + " is required");
        }
        String password = value.getAsString();
        if (password.isEmpty()) {
            throw new IllegalArgumentException(field + " is required");
        }
        if (password.length() > 100) {
            throw new IllegalArgumentException(field + " is too long");
        }
        return password;
    }

    static int getInt(JsonObject json, String field) {
        try {
            return Integer.parseInt(getText(json, field));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }

    static double getDouble(JsonObject json, String field) {
        try {
            return Double.parseDouble(getText(json, field));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }

    static Map<String, String> getParams(HttpExchange exchange) {
        Map<String, String> params = new HashMap<>();
        String query = exchange.getRequestURI().getRawQuery();

        if (query != null) {
            for (String pair : query.split("&")) {
                String[] parts = pair.split("=", 2);
                String value = parts.length > 1 ? parts[1] : "";

                params.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(value, StandardCharsets.UTF_8));
            }
        }

        return params;
    }

    static String getSessionId(HttpExchange exchange) {
        String cookies = exchange.getRequestHeaders().getFirst("Cookie");

        if (cookies != null) {
            for (String cookie : cookies.split(";")) {
                String[] parts = cookie.trim().split("=", 2);

                if (parts.length == 2 && parts[0].equals("GRANDSTAY_SESSION")) {
                    return parts[1];
                }
            }
        }

        return null;
    }

    static void setCookie(HttpExchange exchange, String value, int seconds) {
        String cookie = "GRANDSTAY_SESSION=" + value + "; HttpOnly; SameSite=Lax; Path=/; Max-Age=" + seconds;

        if ("https".equals(exchange.getRequestHeaders().getFirst("X-Forwarded-Proto"))) {
            cookie += "; Secure";
        }

        exchange.getResponseHeaders().add("Set-Cookie", cookie);
    }

    static boolean isAdmin(HttpExchange exchange) throws IOException {
        if (adminService.getUsername(getSessionId(exchange)) == null) {
            send(exchange, error("Please login first"), 401);
            return false;
        }

        return true;
    }

    static void login(HttpExchange exchange) throws Exception {
        if (!exchange.getRequestMethod().equals("POST")) {
            send(exchange, error("POST method required"), 405);
            return;
        }
        JsonObject json = readJson(exchange);

        String username = getText(json, "username");
        String password = getPassword(json, "password");

        long[] failed = loginFailures.get(username);

        if (failed != null && failed[0] >= 5 && System.currentTimeMillis() < failed[1]) {
            send(exchange, error("Too many failed attempts. Try again after 5 minutes."), 429);
            return;
        }

        if (!adminService.verifyAdmin(username, password)) {
            long count = (failed == null || System.currentTimeMillis() >= failed[1]) ? 1 : failed[0] + 1;
            loginFailures.put(username, new long[] { count, System.currentTimeMillis() + 5 * 60 * 1000 });
            send(exchange, error("Invalid username or password"), 401);
            return;
        }

        loginFailures.remove(username);
        setCookie(exchange, adminService.createSession(username), 86400);
        sendMessage(exchange, "Login successful", 200);
    }

    static void logout(HttpExchange exchange) throws Exception {
        if (!exchange.getRequestMethod().equals("POST")) {
            send(exchange, error("POST method required"), 405);
            return;
        }
        adminService.removeSession(getSessionId(exchange));
        setCookie(exchange, "", 0);
        sendMessage(exchange, "Logged out", 200);
    }

    static void session(HttpExchange exchange) throws Exception {
        if (!exchange.getRequestMethod().equals("GET")) {
            send(exchange, error("GET method required"), 405);
            return;
        }
        String username = adminService.getUsername(getSessionId(exchange));

        if (username == null) {
            send(exchange, error("Not logged in"), 401);
        } else {
            send(exchange, gson.toJson(new Document("username", username)), 200);
        }
    }

    static void dashboard(HttpExchange exchange) throws Exception {
        if (!exchange.getRequestMethod().equals("GET")) {
            send(exchange, error("GET method required"), 405);
            return;
        }
        if (!isAdmin(exchange)) return;

        Document data = new Document("totalRooms", DBConnection.rooms().countDocuments())
                .append("totalBookings", DBConnection.bookings().countDocuments())
                .append("availableRooms", roomService.getAvailableRoomCountToday())
                .append("bookedRooms", roomService.getBookedRoomCountToday());

        send(exchange, gson.toJson(data), 200);
    }

    static Document readRoom(JsonObject json) {
        return new Document("roomid", getInt(json, "roomid"))
                .append("roomtype", getText(json, "roomtype").toUpperCase())
                .append("capacity", getInt(json, "capacity"))
                .append("price", getDouble(json, "price"))
                .append("availability", json.has("availability") && json.get("availability").getAsBoolean());
    }

    static int readRoomId(String path) {
        try {
            return Integer.parseInt(path.substring(path.lastIndexOf("/") + 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid room ID");
        }
    }

    static void adminRooms(HttpExchange exchange) throws Exception {
        if (!isAdmin(exchange)) return;

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if (method.equals("GET") && path.equals("/api/admin/rooms")) {
            send(exchange, gson.toJson(roomService.getAllRooms()), 200);

        } else if (method.equals("POST")) {
            roomService.addRoom(readRoom(readJson(exchange)));
            sendMessage(exchange, "Room added successfully", 201);

        } else if (method.equals("PUT")) {
            int roomId = readRoomId(path);
            roomService.updateRoom(roomId, readRoom(readJson(exchange)));
            sendMessage(exchange, "Room updated successfully", 200);

        } else if (method.equals("DELETE")) {
            int roomId = readRoomId(path);
            roomService.deleteRoom(roomId);
            sendMessage(exchange, "Room deleted successfully", 200);

        } else {
            send(exchange, error("Method not allowed"), 405);
        }
    }

    static void adminBookings(HttpExchange exchange) throws Exception {
        if (!isAdmin(exchange)) return;
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        if (method.equals("GET") && path.equals("/api/admin/bookings")) {
            send(exchange, gson.toJson(bookingService.getAllBookings()), 200);
        } else if (method.equals("PUT") && path.endsWith("/cancel")) {
            String bookingId = path.substring("/api/admin/bookings/".length(), path.length() - "/cancel".length());
            if (bookingId.isBlank() || bookingId.contains("/")) throw new IllegalArgumentException("Invalid booking ID");
            bookingService.cancelBooking(bookingId);
            sendMessage(exchange, "Booking cancelled successfully", 200);
        } else {
            send(exchange, error("Method not allowed"), 405);
        }
    }

    static void searchRooms(HttpExchange exchange) throws Exception {
        Map<String, String> params = getParams(exchange);

        if (!params.containsKey("checkIn") || !params.containsKey("checkOut")
                || !params.containsKey("roomType") || !params.containsKey("guests")) {
            throw new IllegalArgumentException("Missing search details");
        }

        int guests;
        try {
            guests = Integer.parseInt(params.get("guests"));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid guests value");
        }

        List<Document> rooms = bookingService.searchRooms(
                params.get("checkIn"),
                params.get("checkOut"),
                params.get("roomType"),
                guests);

        send(exchange, gson.toJson(rooms), 200);
    }

    static void createBooking(HttpExchange exchange) throws Exception {
        if (!exchange.getRequestMethod().equals("POST")) {
            send(exchange, error("POST method required"), 405);
            return;
        }

        JsonObject json = readJson(exchange);

        Document request = new Document("roomId", getInt(json, "roomId"))
                .append("guests", getInt(json, "guests"))
                .append("guestName", getText(json, "guestName"))
                .append("email", getText(json, "email"))
                .append("phone", getText(json, "phone"))
                .append("checkIn", getText(json, "checkIn"))
                .append("checkOut", getText(json, "checkOut"));

        send(exchange, gson.toJson(bookingService.createBooking(request)), 201);
    }

    static void serveFile(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equals("GET")) {
            send(exchange, error("GET method required"), 405);
            return;
        }
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
        exchange.getResponseHeaders().set("Referrer-Policy", "strict-origin-when-cross-origin");
        exchange.getResponseHeaders().set("Content-Security-Policy", "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; connect-src 'self'; form-action 'self'; base-uri 'self'; frame-ancestors 'none'");
        String path = exchange.getRequestURI().getPath();

        if ((path.equals("/admin-dashboard.html") || path.equals("/admin-rooms.html"))
                && adminService.getUsername(getSessionId(exchange)) == null) {
            exchange.getResponseHeaders().set("Location", "/admin-login.html");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
            return;
        }

        if (path.equals("/")) {
            path = "/index.html";
        }

        Path folder = Paths.get("frontend").toAbsolutePath().normalize();
        if (!Files.isDirectory(folder)) {
            folder = Paths.get("..", "frontend").toAbsolutePath().normalize();
        }
        Path file = folder.resolve(path.substring(1)).normalize();

        if (!file.startsWith(folder) || !Files.isRegularFile(file)) {
            send(exchange, error("File not found"), 404);
            return;
        }

        String name = file.getFileName().toString();
        String type = "application/octet-stream";

        if (name.endsWith(".html")) type = "text/html; charset=UTF-8";
        else if (name.endsWith(".css")) type = "text/css";
        else if (name.endsWith(".js")) type = "application/javascript";
        else if (name.endsWith(".jpeg") || name.endsWith(".jpg")) type = "image/jpeg";
        else if (name.endsWith(".png")) type = "image/png";
        else if (name.endsWith(".svg")) type = "image/svg+xml";

        byte[] data = Files.readAllBytes(file);

        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, data.length);
        exchange.getResponseBody().write(data);
        exchange.close();
    }
}
