# TripaTrack

A food and symptom diary with a guided low-FODMAP program, built around Ecuadorian dishes.
You log what you eat and how you feel, and the app looks for **possible triggers** with simple statistics (no machine learning, no AI API).

> **Prototype.** TripaTrack is a help to write things down and take your record to a doctor or nutritionist. It does not diagnose and does not replace a health professional. The FODMAP classification is based on data published by Monash University and has not been validated by a nutritionist.

Project for the Advanced Programming course (PROJECT-IIS2026), Yachay Tech University.

## Project structure

| Folder | What it is | Tech |
| --- | --- | --- |
| `api/` | REST API | Java 21, Maven, Javalin 7.2.4, PostgreSQL (pgJDBC 42.7.15), BCrypt 0.10.2 |
| `admin/` | Admin panel to edit the FODMAP groups of each ingredient | Java 21, Maven, Swing, Jackson 2.18.2 |
| `android/` | Android app | Java, Android Studio, Gradle 8.13, Material 3, min SDK 26 |
| `db/` | Database scripts | PostgreSQL (`schema.sql`, `seed.sql`) |

## How to run it on another computer

### Requirements
- JDK 21
- IntelliJ IDEA (for `api/` and `admin/`) and Android Studio (for `android/`)
- A free [Supabase](https://supabase.com) project (PostgreSQL)

### 1. Create the database
1. Create a Supabase project.
2. Open **SQL Editor** and run `db/schema.sql`, then `db/seed.sql` (20 Ecuadorian dishes, their ingredients, FODMAP groups and symptom types).

### 2. Set the environment variables
Copy the values from `.env.example` into the environment variables of the IntelliJ run configuration for the API:

| Variable | Value |
| --- | --- |
| `DB_URL` | JDBC URL of your Supabase project (Connect > Session pooler), for example `jdbc:postgresql://<host>:5432/postgres` |
| `DB_USER` | Database user shown in Supabase |
| `DB_PASSWORD` | Database password |
| `ADMIN_KEY` | Any long random text; it protects the admin routes |

Real values are never committed (`.env` is in `.gitignore`).

### 3. Run the API
Open the `api/` folder in IntelliJ and run `com.tripatrack.api.Main`.
The API listens on port **7070**; open <http://localhost:7070/health> and it should answer `ok`.

### 4. Run the admin panel (optional)
Open the `admin/` folder in IntelliJ and run `com.tripatrack.admin.AdminApp`. Type the same `ADMIN_KEY` in the window to list and edit ingredients.

### 5. Run the Android app
Open the `android/` folder in Android Studio and run the app on an emulator (the demo used a Pixel 8, API 37).
From the emulator, the API on your computer is reached at `http://10.0.2.2:7070`. Cleartext HTTP is allowed only for this local demo; a real deployment would use HTTPS.

## Main API routes

| Route | What it does |
| --- | --- |
| `POST /register`, `POST /login` | Create an account / log in (returns a Bearer token valid for 7 days) |
| `GET /dishes`, `GET /dishes/{id}/ingredients` | Dishes and the ingredients of a dish |
| `POST /meals`, `GET /meals` | Log a meal with its real ingredients / list meals |
| `POST /symptoms`, `GET /symptoms` | Log a symptom (the server flags red-flag symptoms) / list symptoms |
| `GET /triggers` | Possible triggers per FODMAP group |
| `GET /admin/ingredients`, `PUT /admin/ingredients/{id}` | Admin only (`X-Admin-Key` header) |

## How possible triggers are found
For each FODMAP group, the API compares the percentage of meals followed by a symptom within a time window (6 hours by default) when the meal contained that group versus when it did not. A group is shown as a possible trigger only when there are enough meals (at least 3 with and without the group) and the rate is higher with the group. Meals with unclassified ingredients are left out and counted separately. These are associations, not a diagnosis.
