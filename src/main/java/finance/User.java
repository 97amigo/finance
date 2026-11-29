package finance;

import java.io.Serializable;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String login;
    private final byte[] salt;
    private final byte[] passwordHash;
    private Wallet wallet;

    public User(String login, String password) {
        if (login == null || !login.matches("[\\p{L}\\p{N}_-]{1,32}")) {
            throw new IllegalArgumentException("Логин: от 1 до 32 букв, цифр, символов _ или -.");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Пароль не может быть пустым.");
        }
        this.login = login;
        salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        passwordHash = hashPassword(password);
        wallet = new Wallet();
    }

    public String getLogin() {
        return login;
    }

    public Wallet getWallet() {
        return wallet;
    }

    void replaceWallet(Wallet wallet) {
        if (wallet == null) {
            throw new IllegalArgumentException("Укажите кошелёк.");
        }
        this.wallet = wallet;
    }

    public boolean checkPassword(String password) {
        return password != null && MessageDigest.isEqual(passwordHash, hashPassword(password));
    }

    private byte[] hashPassword(String password) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 120000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Не удалось обработать пароль.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
