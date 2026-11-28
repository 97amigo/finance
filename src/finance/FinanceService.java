package finance;

import java.io.IOException;
import java.util.Map;

public class FinanceService {
    private final FileManager fileManager;
    private Map<String, User> users;
    private User currentUser;

    public FinanceService(FileManager fileManager) {
        this.fileManager = fileManager;
    }

    public void register(String login, String password) throws IOException {
        requireLoggedOut();
        Map<String, User> loaded = fileManager.loadUsers();
        if (loaded.containsKey(login)) {
            throw new IllegalArgumentException("Этот логин уже занят.");
        }
        User user = new User(login, password);
        loaded.put(login, user);
        fileManager.saveUsers(loaded);
        users = loaded;
    }

    public void login(String login, String password) throws IOException {
        requireLoggedOut();
        Map<String, User> loaded = fileManager.loadUsers();
        User user = loaded.get(login);
        if (user == null || !user.checkPassword(password)) {
            throw new IllegalArgumentException("Неверный логин или пароль.");
        }
        users = loaded;
        currentUser = user;
    }

    public Wallet getWallet() {
        if (currentUser == null) {
            throw new IllegalStateException("Сначала войдите в аккаунт командой login.");
        }
        return currentUser.getWallet();
    }

    public void logout() throws IOException {
        getWallet();
        fileManager.saveUsers(users);
        currentUser = null;
    }

    public void saveOnExit() throws IOException {
        if (currentUser != null) {
            logout();
        }
    }

    private void requireLoggedOut() {
        if (currentUser != null) {
            throw new IllegalStateException("Сначала выйдите из аккаунта командой logout.");
        }
    }
}
