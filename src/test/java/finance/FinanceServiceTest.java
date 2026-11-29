package finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FinanceServiceTest {
    private MemoryRepository repository;
    private FinanceService service;

    @BeforeEach
    void setUp() {
        repository = new MemoryRepository();
        service = new FinanceService(repository);
    }

    @Test
    void acceptsUnicodeLoginsAndChecksPasswords() {
        User user = new User("Иван_123", " пароль ");
        assertTrue(user.checkPassword(" пароль "));
        assertFalse(user.checkPassword("пароль"));
        assertFalse(user.checkPassword(null));
        assertThrows(IllegalArgumentException.class, () -> new User("bad login", "pass"));
        assertThrows(IllegalArgumentException.class, () -> new User("user", "   "));
    }

    @Test
    void requiresAuthenticationAndRejectsInvalidPassword() throws IOException {
        assertThrows(IllegalStateException.class, service::getWallet);
        service.register("ivan", "pass");
        assertThrows(IllegalArgumentException.class, () -> service.login("ivan", "wrong"));
        assertThrows(IllegalStateException.class, service::getWallet);
        service.login("ivan", "pass");
        assertTrue(service.getWallet().getOperations().isEmpty());
        assertThrows(IllegalStateException.class, () -> service.login("ivan", "pass"));
        assertThrows(IllegalStateException.class, () -> service.register("maria", "pass"));
    }

    @Test
    void rejectsDuplicateRegistration() throws IOException {
        service.register("ivan", "pass");
        assertThrows(IllegalArgumentException.class, () -> service.register("ivan", "other"));
        service.login("ivan", "pass");
    }

    @Test
    void separatesWalletsOfDifferentUsers() throws IOException {
        registerTwoUsers();
        service.login("ivan", "pass");
        service.getWallet().addOperation(Operation.Type.INCOME, "Зарплата", new BigDecimal("100"));
        service.logout();
        service.login("maria", "pass");
        assertEquals(new BigDecimal("0.00"), service.getWallet().getBalance());
    }

    @Test
    void transferCreatesExpenseAndIncomeForMatchingUsers() throws IOException {
        registerTwoUsers();
        service.login("ivan", "pass");
        service.getWallet().addOperation(Operation.Type.INCOME, "Зарплата", new BigDecimal("100"));
        service.transfer("maria", new BigDecimal("25.50"));
        assertEquals(new BigDecimal("74.50"), service.getWallet().getBalance());
        assertEquals(Operation.Type.EXPENSE, service.getWallet().getOperations().get(1).getType());
        service.logout();
        service.login("maria", "pass");
        assertEquals(new BigDecimal("25.50"), service.getWallet().getBalance());
        assertEquals("Перевод от ivan", service.getWallet().getOperations().get(0).getCategory());
    }

    @Test
    void invalidTransfersDoNotModifyEitherWallet() throws IOException {
        registerTwoUsers();
        service.login("ivan", "pass");
        service.getWallet().addOperation(Operation.Type.INCOME, "Зарплата", BigDecimal.TEN);
        assertThrows(IllegalArgumentException.class, () -> service.transfer("missing", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("ivan", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("maria", new BigDecimal("11")));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("maria", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("maria", new BigDecimal("-1")));
        assertEquals(1, service.getWallet().getOperations().size());
        assertTrue(repository.users.get("maria").getWallet().getOperations().isEmpty());
    }

    @Test
    void failedSaveKeepsSessionAvailableForRetry() throws IOException {
        service.register("ivan", "pass");
        service.login("ivan", "pass");
        service.getWallet().addOperation(Operation.Type.INCOME, "Зарплата", BigDecimal.TEN);
        repository.failSave = true;
        assertThrows(IOException.class, service::logout);
        assertEquals(new BigDecimal("10.00"), service.getWallet().getBalance());
        repository.failSave = false;
        service.saveOnExit();
        assertThrows(IllegalStateException.class, service::getWallet);
    }

    @Test
    void replacesOnlyCurrentWallet() throws IOException {
        registerTwoUsers();
        Wallet imported = new Wallet();
        imported.addOperation(Operation.Type.INCOME, "Импорт", BigDecimal.TEN);
        assertThrows(IllegalStateException.class, () -> service.replaceWallet(imported));
        service.login("ivan", "pass");
        service.replaceWallet(imported);
        assertEquals(new BigDecimal("10.00"), service.getWallet().getBalance());
        assertThrows(IllegalArgumentException.class, () -> service.replaceWallet(null));
        assertTrue(repository.users.get("maria").getWallet().getOperations().isEmpty());
    }

    private void registerTwoUsers() throws IOException {
        service.register("ivan", "pass");
        service.register("maria", "pass");
    }

    private static class MemoryRepository implements UserRepository {
        private Map<String, User> users = new LinkedHashMap<>();
        private boolean failSave;

        @Override
        public Map<String, User> loadUsers() {
            return new LinkedHashMap<>(users);
        }

        @Override
        public void saveUsers(Map<String, User> users) throws IOException {
            if (failSave) {
                throw new IOException("Запись недоступна");
            }
            this.users = new LinkedHashMap<>(users);
        }
    }
}
