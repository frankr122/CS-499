import os
import sys

import mongomock
import pytest

# set test settings before the code under test reads them
os.environ["SECRET_KEY"] = "t" * 40
os.environ["ADMIN_PASSWORD"] = "test-admin-password"

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from CRUD_Python_Module import AnimalShelter


def sample_animals():
    """A few made-up animals made like the original collection"""
    breeds = ["Labrador Retriever Mix", "German Shepherd", "Bloodhound", "Pit Bull Mix", "Chihuahua"]
    return [{
        "rec_num": i, "animal_id": f"A{700000 + i}", "animal_type": "Dog",
        "breed": breeds[i % len(breeds)], "color": "Brown", "name": f"Dog{i}",
        "sex_upon_outcome": "Intact Male", "age_upon_outcome_in_weeks": 52.0,
        "location_lat": 30.75, "location_long": -97.48,
    } for i in range(1, 11)]


@pytest.fixture
def collection():
    col = mongomock.MongoClient().db.animals
    col.insert_many(sample_animals())
    return col


@pytest.fixture
def shelter(collection):
    return AnimalShelter(collection=collection)


GOOD_FORM = {
    "animal_id": "A999", "animal_type": "Dog", "breed": "Beagle", "color": "Tan",
    "name": "Rex", "sex_upon_outcome": "Unknown",
    "age_upon_outcome_in_weeks": "20", "location_lat": "30.5", "location_long": "-97.5",
}
