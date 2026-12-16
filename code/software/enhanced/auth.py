"""Login and tokens.


-Viewer role grants access to view the dashboard
-Admin role (with admin password) grants a signed token for one hour, allowing for add,
update, or delete controls when the server checks the server.
"""
import hmac
import os

from itsdangerous import BadSignature, URLSafeTimedSerializer

TOKEN_MAX_AGE = 3600  # seconds (one hour)


def _serializer():
    key = os.environ.get("SECRET_KEY")
    if not key or len(key) < 32:
        raise RuntimeError("Set SECRET_KEY to a random value of 32+ characters (see .env.example)")
    return URLSafeTimedSerializer(key, salt="admin-login")


def login(password):
    """Return a token if the password is right, otherwise None."""
    expected = os.environ.get("ADMIN_PASSWORD", "")
    if not expected or not isinstance(password, str):
        return None
    # Compare bytes so passwords with non-ASCII characters work too.
    password_bytes = password.encode("utf-8")
    expected_bytes = expected.encode("utf-8")
    if hmac.compare_digest(password_bytes, expected_bytes):
        return _serializer().dumps({"role": "admin"})
    return None


def is_admin(token, max_age=TOKEN_MAX_AGE):
    """True only for a real, unexpired admin token."""
    if not token or not isinstance(token, str):
        return False
    try:
        data = _serializer().loads(token, max_age=max_age)
    except BadSignature:  # also covers expired tokens
        return False
    return isinstance(data, dict) and data.get("role") == "admin"
