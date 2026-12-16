"""CRUD operations for the animals collection in MongoDB.

Changes made:
  * the login comes from environment variables rather than code
  * create/update check the data first (validation.py)
  * update and delete refuse empty queries and only touch one record
    unless many=True is passed
  * connection timeout and a close() method
  * the old "next record number" stub is now next_record_number()
"""
import logging
import os

from pymongo import DESCENDING, MongoClient
from pymongo.errors import PyMongoError

from validation import safe_query, validate_animal

log = logging.getLogger(__name__)


class AnimalShelter:
    def __init__(self, collection=None):
        """Set up the animal collection.

        A collection can be passed in for testing or demo use.
        Otherwise, connect using the MongoDB settings.
        """
        self.client = None
        if collection is not None:
            self.collection = collection
            return
        user = os.environ.get("MONGO_USER")
        password = os.environ.get("MONGO_PASSWORD")
        if not user or not password:
            raise RuntimeError("Set MONGO_USER and MONGO_PASSWORD (see .env.example)")
        # pass the login separately so special characters in the
        # password don't cause problems with the connection string.
        self.client = MongoClient(
            host=os.environ.get("MONGO_HOST", "localhost"),
            port=int(os.environ.get("MONGO_PORT", "27017")),
            username=user,
            password=password,
            serverSelectionTimeoutMS=5000,
        )
        db_name = os.environ.get("MONGO_DB", "aac")
        col_name = os.environ.get("MONGO_COLLECTION", "animals")
        self.collection = self.client[db_name][col_name]

    def close(self):
        if self.client is not None:
            self.client.close()

    def next_record_number(self):
        """Highest rec_num in the collection plus one (1 if it is empty)."""
        try:
            top = self.collection.find_one({}, {"rec_num": 1, "_id": 0},
                                           sort=[("rec_num", DESCENDING)])
        except PyMongoError as err:
            log.error("Could not get next record number: %s", type(err).__name__)
            return None
        return int(top["rec_num"]) + 1 if top and "rec_num" in top else 1

    def create(self, data):
        """Add one animal. Returns its new rec_num, or None if the database failed.

        Raises ValidationError if the data does not pass the checks.
        """
        record = validate_animal(data)
        record["rec_num"] = self.next_record_number()
        if record["rec_num"] is None:
            return None
        try:
            self.collection.insert_one(record)
            return record["rec_num"]
        except PyMongoError as err:
            log.error("Create failed: %s", type(err).__name__)
            return None

    def read(self, query):
        """Return the animal records that match the given query."""
        try:
            return list(self.collection.find(query, {"_id": 0}))
        except PyMongoError as err:
            log.error("Read failed: %s", type(err).__name__)
            return []

    def update(self, query, new_values, many=False):
        """Change fields on matching animals. Returns how many were changed."""
        query = safe_query(query)
        changes = validate_animal(new_values, require_all=False)
        try:
            if many:
                result = self.collection.update_many(query, {"$set": changes})
            else:
                result = self.collection.update_one(query, {"$set": changes})
            return result.modified_count
        except PyMongoError as err:
            log.error("Update failed: %s", type(err).__name__)
            return 0

    def delete(self, query, many=False):
        """Remove matching animals. Returns how many were deleted."""
        query = safe_query(query)
        try:
            if many:
                result = self.collection.delete_many(query)
            else:
                result = self.collection.delete_one(query)
            return result.deleted_count
        except PyMongoError as err:
            log.error("Delete failed: %s", type(err).__name__)
            return 0
