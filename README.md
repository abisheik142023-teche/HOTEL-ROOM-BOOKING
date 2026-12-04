# GrandStay Hotel Booking Website

GrandStay is a beginner-friendly hotel room booking project using HTML, CSS, JavaScript, Java 21 and MongoDB. The Java backend uses Java's built-in `HttpServer`, the MongoDB Java Sync Driver and Gson. It does not currently use Spring Boot or Maven.

## Project structure

```text
GrandStay/
├── backend/
│   ├── lib/                       Required MongoDB and Gson JAR files
│   └── src/com/grandstay/
│       ├── Main.java               Starts the website and API
│       ├── DBConnection.java       Connects to MongoDB
│       ├── BookingService.java     Room search and booking operations
│       ├── RoomAdminService.java   Admin room operations
│       ├── AdminService.java       Admin login sessions and password hashing
│       ├── AdminCredentialChange.java  Secure terminal credential update
│       └── Setup.java              First-time room/admin setup
└── frontend/
    ├── images/
    ├── index.html
    ├── rooms.html
    ├── booking.html
    ├── confirmation.html
    ├── admin-login.html
    ├── admin-dashboard.html
    └── admin-rooms.html
```

## Requirements

- Windows 10 or 11
- JDK 21 (both `java` and `javac` must work in Command Prompt)
- MongoDB Community Server running locally

Check Java:

```bat
java -version
javac -version
```

## 1. Start MongoDB manually

Open Command Prompt and check whether the MongoDB Windows service exists:

```bat
sc query MongoDB
```

If it is installed as a Windows service and is stopped, open Command Prompt as Administrator and run:

```bat
net start MongoDB
```

If the service is already running, you do not need to start it again. If MongoDB was installed without a Windows service, start it using the `mongod` command and the data directory configured during installation.

The default local connection used below is:

```text
mongodb://127.0.0.1:27017
```

## 2. Open the backend folder

Open a normal Command Prompt and change to the backend folder. Update the path if your project is stored elsewhere:

```bat
cd /d B:\javafullstack\GrandStay\backend
```

Set the MongoDB connection string in this same Command Prompt window:

```bat
set "MONGODB_URI=mongodb://127.0.0.1:27017"
```

## 3. Compile the Java backend

Run these commands from the `backend` folder:

```bat
if not exist out mkdir out
javac -encoding UTF-8 -cp "lib/*" -d out src\com\grandstay\*.java
```

If compilation succeeds, the command returns to the prompt without showing compilation errors.

## 4. First-time setup (only if needed)

If the database has no rooms, setup creates starter rooms. If no admin account exists, it asks you to create one. It does not overwrite an existing admin account.

```bat
java -cp "out;lib/*" com.grandstay.Setup
```

You do not need to repeat setup every time you start the website.

## 5. Start the website manually

From the same `backend` folder and Command Prompt window:

```bat
java -cp "out;lib/*" com.grandstay.Main
```

Wait for the terminal to show `MongoDB connected` and the website address. Keep this window open while using the website.

Open these addresses in your browser:

- Homepage: http://localhost:8080
- Admin login: http://localhost:8080/admin-login.html

Press `Ctrl+C` in the backend Command Prompt to stop the server.

## 6. Change administrator credentials

Stop the server first with `Ctrl+C`. In the backend folder, set `MONGODB_URI` again if you opened a new Command Prompt, then run:

```bat
java -cp "out;lib/*" com.grandstay.AdminCredentialChange
```

Enter the current admin username and password to verify the account, then enter the new username and password. Passwords are stored as salted PBKDF2 hashes, not plain text. When run in a normal Windows Command Prompt, Java's console password input is hidden. Some IDE consoles do not support hidden password input; in that case, the tool displays a warning that typed input may be visible.

Start the website again with `java -cp "out;lib/*" com.grandstay.Main` and sign in using the new credentials.

## Admin features

- Dashboard counts total rooms, rooms available today, rooms occupied today and total booking records.
- Active room inventory shows room ID, room type, capacity, price and today's occupancy state, including rooms occupied today. Inactive rooms are listed separately.
- Inactive rooms are listed separately.
- Room editing changes room type, capacity, price and active status only.
- Room capacity and room type cannot be changed in a way that would invalidate a confirmed future booking. Because searches use exact guest-capacity matching, capacity must remain an exact match for those reservations.
- A room with a confirmed future booking cannot be deactivated until the booking is completed or cancelled.
- Existing booking totals are stored at confirmation time. Later room price changes do not change an existing booking amount.
- Booking history lists confirmed and cancelled records, including customer contact details, dates, nights and total amount. Only confirmed bookings can be cancelled.
- Cancelling a booking changes its status to `CANCELLED`; it does not delete the booking record.
- A room with booking history cannot be deleted. Deactivate it instead.
- Admin pages redirect to login when there is no valid admin session, and admin APIs check the session too. Admin sessions expire after 30 minutes of inactivity and are cleared when the server stops.

## Booking and room filtering

Room search requires an exact capacity match: selecting 2 guests returns rooms whose capacity is exactly 2. `ALL` room type includes both AC and NON-AC rooms; selecting AC or NON-AC filters to that type. A room is excluded if it is inactive or has a confirmed booking overlapping the selected dates.

The booking total is calculated on the backend using decimal arithmetic, rounded to two decimal places, and stored with the confirmed booking as `pricePerNight × numberOfNights`. The booking stores a room type/capacity snapshot so later room edits do not rewrite the booking details.

## Database

The application uses MongoDB database `hotel_booking` and collections:

- `rooms`
- `bookings`
- `admins`

The application does not delete or reset these collections during normal startup. Back up the database before making manual database changes. Booking overlap checks are synchronized inside this single running Java server process; this beginner project is intended to run as one backend instance, not as a multi-server production reservation system.

## Important technical note

This delivered source project is Core Java with a small built-in HTTP server. It has no `pom.xml` and is not a Spring Boot project, so `mvn spring-boot:run` is not a valid startup command for this version. The compile and run commands above use the JAR files already included in `backend/lib`.

## Verification

The Java sources should be compiled with the JDK 21 compiler and the included JAR files. The delivered source was compiled with Java 21 and the included JAR files. All frontend JavaScript files passed Node.js syntax checks, local HTML resource references were checked, and the included archive was checked for ZIP integrity. Small self-tests also checked password hashing and password-input handling. This review environment has no MongoDB server installed, so a live database connection and browser-based booking/admin workflow could not be exercised here. Run the manual steps above on your Windows computer to verify against your local MongoDB. Do not treat source compilation alone as proof of a live booking test.
