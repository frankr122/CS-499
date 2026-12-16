import pytest

from tests.conftest import GOOD_FORM
from validation import ValidationError, safe_query, validate_animal


def test_good_form_is_cleaned_and_numbers_converted():
    cleaned = validate_animal(GOOD_FORM)
    assert cleaned["age_upon_outcome_in_weeks"] == 20.0
    assert cleaned["breed"] == "Beagle"


def test_missing_required_field_is_reported():
    form = dict(GOOD_FORM, breed="")
    with pytest.raises(ValidationError, match="breed is required"):
        validate_animal(form)


def test_unknown_field_refused():
    with pytest.raises(ValidationError):
        validate_animal(dict(GOOD_FORM, is_admin="yes"))


@pytest.mark.parametrize("bad", [{"$ne": ""}, ["Beagle"], 42])
def test_text_must_be_text(bad):
    with pytest.raises(ValidationError):
        validate_animal(dict(GOOD_FORM, breed=bad))


@pytest.mark.parametrize("bad", ["$where", "a{b}", 'say "hi"'])
def test_operator_characters_refused(bad):
    with pytest.raises(ValidationError):
        validate_animal(dict(GOOD_FORM, name=bad))


def test_names_like_real_data_are_fine():
    for name in ["*Milo", "Mary-Jane", "O'Brien", ""]:
        assert validate_animal(dict(GOOD_FORM, name=name))["name"] == name


@pytest.mark.parametrize("field,value", [
    ("location_lat", "95"), ("location_long", "-200"),
    ("age_upon_outcome_in_weeks", "-5"), ("location_lat", "abc"),
    ("location_lat", "nan"), ("location_lat", True),
])
def test_bad_numbers_refused(field, value):
    with pytest.raises(ValidationError):
        validate_animal(dict(GOOD_FORM, **{field: value}))


def test_animal_type_must_be_in_the_list():
    with pytest.raises(ValidationError):
        validate_animal(dict(GOOD_FORM, animal_type="Dragon"))


@pytest.mark.parametrize("query", [{}, None, {"$where": "1"},
                                   {"rec_num": {"$ne": 0}}, {"password": "x"}])
def test_unsafe_queries_refused(query):
    with pytest.raises(ValidationError):
        safe_query(query)


def test_simple_query_allowed():
    assert safe_query({"rec_num": 3}) == {"rec_num": 3}
