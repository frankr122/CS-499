import time

import auth


def test_right_password_gives_an_admin_token():
    token = auth.login("test-admin-password")
    assert token and auth.is_admin(token)


def test_wrong_or_missing_password_gives_no_token():
    for password in ["wrong", "", None, 123]:
        assert auth.login(password) is None


def test_no_token_means_viewer():
    for token in [None, "", "garbage", 5]:
        assert auth.is_admin(token) is False


def test_tampered_token_rejected():
    token = auth.login("test-admin-password")
    assert auth.is_admin(token[:-3] + "abc") is False


def test_token_for_another_role_is_not_admin():
    token = auth._serializer().dumps({"role": "viewer"})
    assert auth.is_admin(token) is False


def test_token_expires():
    token = auth.login("test-admin-password")
    time.sleep(2)
    assert auth.is_admin(token, max_age=1) is False


def test_tokens_last_one_hour_by_default():
    assert auth.TOKEN_MAX_AGE == 3600


def test_non_ascii_password_works(monkeypatch):
    monkeypatch.setenv("ADMIN_PASSWORD", "pässwörd-ç")
    token = auth.login("pässwörd-ç")
    assert token and auth.is_admin(token)
