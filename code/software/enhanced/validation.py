"""Validation for animal records entered through the admin panel."""

import math

ANIMAL_TYPES = ["Dog", "Cat", "Bird", "Livestock", "Other"]
SEX_VALUES = ["Intact Male", "Intact Female", "Neutered Male", "Spayed Female", "Unknown"]

# maximum character length for each text field.
TEXT_FIELDS = {"animal_id": 20, "breed": 60, "color": 40, "name": 40}
# allowed ranges for age and location values.
NUMBER_FIELDS = {
    "age_upon_outcome_in_weeks": (0, 1500),
    "location_lat": (-90, 90),
    "location_long": (-180, 180),
}
REQUIRED = ["animal_id", "animal_type", "breed", "sex_upon_outcome",
            "age_upon_outcome_in_weeks", "location_lat", "location_long"]

# Characters blocked in text fields to prevent MongoDB
# query syntax from being entered through the admin form.
BAD_CHARS = '${}[]\\"'

# fields a query is allowed to match on
QUERY_FIELDS = ["rec_num", "animal_id", "animal_type", "breed", "name"]


class ValidationError(ValueError):
    """Raised when the input does not pass the checks."""


def clean_text(label, value, max_len):
    """Check a text value and remove extra spaces."""
    if not isinstance(value, str):
        raise ValidationError(f"{label} must be text")
    value = value.strip()
    if len(value) > max_len:
        raise ValidationError(f"{label} must be {max_len} characters or fewer")
    if any(ch in value for ch in BAD_CHARS):
        raise ValidationError(f"{label} has characters that are not allowed")
    return value


def clean_number(label, value, low, high):
    if isinstance(value, bool) or not isinstance(value, (int, float, str)):
        raise ValidationError(f"{label} must be a number")
    try:
        number = float(value)
    except ValueError:
        raise ValidationError(f"{label} must be a number")
    if math.isnan(number) or math.isinf(number) or not low <= number <= high:
        raise ValidationError(f"{label} must be between {low} and {high}")
    return number


def validate_animal(data, require_all=True):
    """Return a cleaned copy of an animal record or raise ValidationError.

    With require_all=False only the fields given are checked (for small updates).
    """
    if not isinstance(data, dict) or not data:
        raise ValidationError("No animal data given")
    problems = []
    cleaned = {}
    known = set(TEXT_FIELDS) | set(NUMBER_FIELDS) | {"animal_type", "sex_upon_outcome"}
    if any(key not in known for key in data):
        problems.append("Unknown fields are not allowed")
    if require_all:
        problems += [f"{name} is required" for name in REQUIRED if data.get(name) in (None, "")]

    for name, value in data.items():
        if name not in known or (require_all and name in REQUIRED and value in (None, "")):
            continue
        try:
            if name in TEXT_FIELDS:
                cleaned[name] = clean_text(name, value, TEXT_FIELDS[name])
            elif name in NUMBER_FIELDS:
                cleaned[name] = clean_number(name, value, *NUMBER_FIELDS[name])
            else:  # animal_type or sex_upon_outcome
                choices = ANIMAL_TYPES if name == "animal_type" else SEX_VALUES
                if value not in choices:
                    raise ValidationError(f"{name} must be one of: " + ", ".join(choices))
                cleaned[name] = value
        except ValidationError as err:
            problems.append(str(err))
    if problems:
        raise ValidationError("; ".join(problems))
    return cleaned


def safe_query(query):
    """Only allow exact matches on a few known fields (used for update and delete).

    An empty query is refused so delete({}) can never remove everything.
    """
    if not isinstance(query, dict) or not query:
        raise ValidationError("Query cannot be empty")
    for key, value in query.items():
        if key not in QUERY_FIELDS:
            raise ValidationError("Query uses a field that is not allowed")
        if isinstance(value, bool) or not isinstance(value, (str, int)):
            raise ValidationError("Query values must be plain text or whole numbers")
        if isinstance(value, str) and any(ch in value for ch in BAD_CHARS):
            raise ValidationError("Query has characters that are not allowed")
    return query
