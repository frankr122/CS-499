"""Mock-up Database

Mongomock database for testing without MongoDB implementation.
"""
import os

import mongomock

from CRUD_Python_Module import AnimalShelter
from app import make_app


DEMO_ANIMALS = [
    {"rec_num": 1, "animal_id": "D001", "animal_type": "Dog", "breed": "Labrador Retriever Mix",
     "color": "Black", "name": "Buddy", "sex_upon_outcome": "Neutered Male",
     "age_upon_outcome_in_weeks": 52, "location_lat": 30.75, "location_long": -97.48,
     "age_upon_outcome": "1 year", "date_of_birth": "2024-01-01", "datetime": "2025-01-01",
     "monthyear": "2025-01", "outcome_subtype": "Partner", "outcome_type": "Transfer"},
    {"rec_num": 2, "animal_id": "D002", "animal_type": "Dog", "breed": "Newfoundland Mix",
     "color": "Brown", "name": "Max", "sex_upon_outcome": "Intact Male",
     "age_upon_outcome_in_weeks": 60, "location_lat": 30.76, "location_long": -97.47,
     "age_upon_outcome": "1 year", "date_of_birth": "2023-11-01", "datetime": "2025-02-01",
     "monthyear": "2025-02", "outcome_subtype": "Foster", "outcome_type": "Adoption"},
    {"rec_num": 3, "animal_id": "D003", "animal_type": "Dog", "breed": "Chesapeake Bay Retriever Mix",
     "color": "Brown", "name": "Rex", "sex_upon_outcome": "Neutered Male",
     "age_upon_outcome_in_weeks": 72, "location_lat": 30.74, "location_long": -97.49,
     "age_upon_outcome": "1 year", "date_of_birth": "2023-08-01", "datetime": "2025-03-01",
     "monthyear": "2025-03", "outcome_subtype": "Partner", "outcome_type": "Transfer"},
    {"rec_num": 4, "animal_id": "D004", "animal_type": "Dog", "breed": "German Shepherd Mix",
     "color": "Black/Tan", "name": "Rocky", "sex_upon_outcome": "Neutered Male",
     "age_upon_outcome_in_weeks": 48, "location_lat": 30.73, "location_long": -97.46,
     "age_upon_outcome": "11 months", "date_of_birth": "2024-02-01", "datetime": "2025-04-01",
     "monthyear": "2025-04", "outcome_subtype": "Foster", "outcome_type": "Adoption"},
    {"rec_num": 5, "animal_id": "D005", "animal_type": "Dog", "breed": "Siberian Husky Mix",
     "color": "Gray", "name": "Luna", "sex_upon_outcome": "Spayed Female",
     "age_upon_outcome_in_weeks": 80, "location_lat": 30.77, "location_long": -97.45,
     "age_upon_outcome": "1 year", "date_of_birth": "2023-06-01", "datetime": "2025-05-01",
     "monthyear": "2025-05", "outcome_subtype": "Partner", "outcome_type": "Transfer"},
    {"rec_num": 6, "animal_id": "D006", "animal_type": "Dog", "breed": "Alaskan Malamute Mix",
     "color": "White", "name": "Bear", "sex_upon_outcome": "Intact Male",
     "age_upon_outcome_in_weeks": 68, "location_lat": 30.72, "location_long": -97.44,
     "age_upon_outcome": "1 year", "date_of_birth": "2023-09-01", "datetime": "2025-06-01",
     "monthyear": "2025-06", "outcome_subtype": "Foster", "outcome_type": "Adoption"},
    {"rec_num": 7, "animal_id": "D007", "animal_type": "Dog", "breed": "Bloodhound Mix",
     "color": "Brown", "name": "Duke", "sex_upon_outcome": "Neutered Male",
     "age_upon_outcome_in_weeks": 56, "location_lat": 30.71, "location_long": -97.43,
     "age_upon_outcome": "1 year", "date_of_birth": "2023-12-01", "datetime": "2025-07-01",
     "monthyear": "2025-07", "outcome_subtype": "Partner", "outcome_type": "Transfer"},
    {"rec_num": 8, "animal_id": "D008", "animal_type": "Dog", "breed": "Bluetick Coonhound Mix",
     "color": "Black/White", "name": "Molly", "sex_upon_outcome": "Spayed Female",
     "age_upon_outcome_in_weeks": 64, "location_lat": 30.70, "location_long": -97.42,
     "age_upon_outcome": "1 year", "date_of_birth": "2023-10-01", "datetime": "2025-08-01",
     "monthyear": "2025-08", "outcome_subtype": "Foster", "outcome_type": "Adoption"},
    {"rec_num": 9, "animal_id": "D009", "animal_type": "Dog", "breed": "Black and Tan Coonhound Mix",
     "color": "Black/Tan", "name": "Sadie", "sex_upon_outcome": "Spayed Female",
     "age_upon_outcome_in_weeks": 44, "location_lat": 30.69, "location_long": -97.41,
     "age_upon_outcome": "10 months", "date_of_birth": "2024-01-01", "datetime": "2025-09-01",
     "monthyear": "2025-09", "outcome_subtype": "Partner", "outcome_type": "Transfer"},
    {"rec_num": 10, "animal_id": "D010", "animal_type": "Dog", "breed": "Beagle Mix",
     "color": "Tri-color", "name": "Coco", "sex_upon_outcome": "Spayed Female",
     "age_upon_outcome_in_weeks": 40, "location_lat": 30.78, "location_long": -97.40,
     "age_upon_outcome": "9 months", "date_of_birth": "2024-03-01", "datetime": "2025-10-01",
     "monthyear": "2025-10", "outcome_subtype": "Foster", "outcome_type": "Adoption"},
    {"rec_num": 11, "animal_id": "D011", "animal_type": "Dog", "breed": "Chihuahua Mix",
     "color": "Tan", "name": "Penny", "sex_upon_outcome": "Spayed Female",
     "age_upon_outcome_in_weeks": 36, "location_lat": 30.79, "location_long": -97.39,
     "age_upon_outcome": "8 months", "date_of_birth": "2024-04-01", "datetime": "2025-11-01",
     "monthyear": "2025-11", "outcome_subtype": "Foster", "outcome_type": "Adoption"},
    {"rec_num": 12, "animal_id": "D012", "animal_type": "Dog", "breed": "Pit Bull Mix",
     "color": "White/Brown", "name": "Sam", "sex_upon_outcome": "Neutered Male",
     "age_upon_outcome_in_weeks": 88, "location_lat": 30.80, "location_long": -97.38,
     "age_upon_outcome": "1 year", "date_of_birth": "2023-04-01", "datetime": "2025-12-01",
     "monthyear": "2025-12", "outcome_subtype": "Partner", "outcome_type": "Transfer"},
]


def make_demo_app():
    client = mongomock.MongoClient()
    collection = client.demo.animals
    collection.insert_many(DEMO_ANIMALS)

    os.environ.setdefault("SECRET_KEY", "demo-secret-key-12345678901234567890")
    os.environ.setdefault("ADMIN_PASSWORD", "demo123")

    shelter = AnimalShelter(collection=collection)
    return make_app(shelter)


if __name__ == "__main__":
    app = make_demo_app()
    print("Demo database loaded with 12 sample animals.")
    print("Admin password: demo123")
    print("Open http://127.0.0.1:8050 in your browser.")
    app.run(debug=False)
