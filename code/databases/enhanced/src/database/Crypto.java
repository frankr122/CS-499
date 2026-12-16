package database;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

//encrypts the private fields before they go in the database
//uses AES-GCM; the key comes from a passphrase that is not stored anywhere
public class Crypto {

	private final SecretKeySpec key;

	public Crypto(String passphrase) {
		if (passphrase == null || passphrase.isEmpty()) {
			throw new IllegalArgumentException("Set the DB_KEY environment variable first");
		}
		try {
			//hash the passphrase to get the key
			byte[] keyBytes = MessageDigest.getInstance("SHA-256")
					.digest(passphrase.getBytes(StandardCharsets.UTF_8));
			key = new SecretKeySpec(keyBytes, "AES");
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	//returns the iv and encrypted text together as one string
	public String encrypt(String text) {
		try {
			//new random iv for every value
			byte[] iv = new byte[12];
			new SecureRandom().nextBytes(iv);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
			byte[] encrypted = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));

			byte[] all = new byte[iv.length + encrypted.length];
			System.arraycopy(iv, 0, all, 0, iv.length);
			System.arraycopy(encrypted, 0, all, iv.length, encrypted.length);
			return Base64.getEncoder().encodeToString(all);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Encryption failed", e);
		}
	}

	public String decrypt(String stored) {
		try {
			byte[] all = Base64.getDecoder().decode(stored);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, all, 0, 12));
			return new String(cipher.doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
		} catch (GeneralSecurityException | IllegalArgumentException e) {
			throw new IllegalStateException("Could not decrypt the data (wrong key?)", e);
		}
	}
}
