# Grazioso Salvare Rescue Dashboard (enhanced)


## What it does

* **Anyone (viewer, no login):** filter animals by rescue type, sort and search
  the table, see the top 10 breeds in a pie chart, and see the selected animal
  on a map. Read-only.
* **Admin (after logging in):** add, update and delete animals from an admin
  panel. Deleting asks "are you sure?" first.

## Current demo version

Current testing version using a mongomock database. Use this setup until a real MongoDB database is available.

From this folder:

pip install -r requirements-dev.txt
python demo.py

Then open http://127.0.0.1:8050. The admin password is `demo123`.

The demo still uses the same `AnimalShelter`, validation, authentication, callbacks, chart, map, and admin panel as the normal application. It only replaces the real MongoDB connection with a small in-memory test collection.

## Setup (REAL MONGODB DATABASE NOT YET AVAILABLE)

1. From this folder (Python 3.11 or newer):

   python -m venv venv
   venv\Scripts\activate        (Windows)    or    source venv/bin/activate   (Mac/Linux)
   pip install -r requirements.txt

2. Copy `.env.example` to `.env` and fill in your own values (MongoDB login,
   a long random `SECRET_KEY`, and an `ADMIN_PASSWORD`). `.env` is in
   `.gitignore` so it doesn't get committed.

3. Optional: put `Grazioso Salvare Logo.png` in the `assets/` folder. The app
   works without it.

4. Once MongoDB is running and the `aac` database is loaded, start the app:

   python app.py

   and open http://127.0.0.1:8050


## Tests

pip install -r requirements-dev.txt
python -m pytest

The tests use mongomock (a fake in-memory MongoDB).
They cover the input checks, the CRUD module and the login token.
