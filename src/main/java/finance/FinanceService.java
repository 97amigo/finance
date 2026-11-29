package finance;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;

public class FinanceService {
    private final UserRepository repository;
    private Map<String, User> users;
    private User currentUser;

    public FinanceService(UserRepository repository) {
        this.repository = repository;
    }

    public void register(String login, String password) throws IOException {
        requireLoggedOut();
        Map<String, User> loaded = repository.loadUsers();
        if (loaded.containsKey(login)) {
            throw new IllegalArgumentException("Этот логин уже занят.");
        }
        User user = new User(login, password);
        loaded.put(login, user);
        repository.saveUsers(loaded);
        users = loaded;
    }

    public void login(String login, String password) throws IOException {
        requireLoggedOut();
        Map<String, User> loaded = repository.loadUsers();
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
        repository.saveUsers(users);
        currentUser = null;
    }

    public void replaceWallet(Wallet wallet) {
        getWallet();
        currentUser.replaceWallet(wallet);
    }

    public void transfer(String recipientLogin, BigDecimal amount) {
        Wallet senderWallet = getWallet();
        User recipient = users.get(recipientLogin);
        if (recipient == null) {
            throw new IllegalArgumentException("Получатель не найден: " + recipientLogin);
        }
        if (recipient == currentUser) {
            throw new IllegalArgumentException("Нельзя перевести деньги самому себе.");
        }
        // Сначала проверяем обе операции, затем изменяем оба кошелька в памяти.
        Operation expense = new Operation(Operation.Type.EXPENSE, "Перевод для " + recipientLogin, amount);
        Operation income = new Operation(Operation.Type.INCOME, "Перевод от " + currentUser.getLogin(), amount);
        if (senderWallet.getBalance().compareTo(expense.getAmount()) < 0) {
            throw new IllegalArgumentException("Недостаточно средств для перевода.");
        }
        senderWallet.addOperation(expense.getType(), expense.getCategory(), expense.getAmount());
        recipient.getWallet().addOperation(income.getType(), income.getCategory(), income.getAmount());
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
