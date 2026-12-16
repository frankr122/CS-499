import pytest

from tests.conftest import GOOD_FORM
from validation import ValidationError


def test_read_returns_everything_without_object_ids(shelter):
    rows = shelter.read({})
    assert len(rows) == 10
    assert "_id" not in rows[0]


def test_read_with_a_filter(shelter):
    rows = shelter.read({"animal_type": "Dog", "breed": {"$regex": "Bloodhound"}})
    assert rows and all("Bloodhound" in r["breed"] for r in rows)


def test_create_gets_the_next_record_number(shelter):
    assert shelter.create(GOOD_FORM) == 11
    assert shelter.read({"rec_num": 11})[0]["breed"] == "Beagle"


def test_bad_create_adds_nothing(shelter, collection):
    with pytest.raises(ValidationError):
        shelter.create(dict(GOOD_FORM, breed={"$ne": ""}))
    assert collection.count_documents({}) == 10


@pytest.mark.parametrize("query", [{}, None, {"rec_num": {"$gte": 0}}])
def test_delete_refuses_empty_or_operator_queries(shelter, collection, query):
    with pytest.raises(ValidationError):
        shelter.delete(query)
    assert collection.count_documents({}) == 10


def test_delete_removes_one_record_by_default(shelter, collection):
    assert shelter.delete({"animal_type": "Dog"}) == 1
    assert collection.count_documents({}) == 9


def test_delete_many_only_when_asked(shelter, collection):
    assert shelter.delete({"animal_type": "Dog"}, many=True) == 10
    assert collection.count_documents({}) == 0


def test_update_one_record(shelter):
    assert shelter.update({"rec_num": 2}, {"name": "Fido"}) == 1
    assert shelter.read({"rec_num": 2})[0]["name"] == "Fido"


def test_update_refuses_empty_query_and_bad_values(shelter):
    with pytest.raises(ValidationError):
        shelter.update({}, {"name": "x"})
    with pytest.raises(ValidationError):
        shelter.update({"rec_num": 2}, {"name": {"$set": "x"}})


def test_next_record_number_on_empty_collection():
    import mongomock
    from CRUD_Python_Module import AnimalShelter
    assert AnimalShelter(collection=mongomock.MongoClient().db.empty).next_record_number() == 1
