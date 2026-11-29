package finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import finance.cli.ReportFormatter;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WalletTest {
    private Wallet wallet;

    @BeforeEach
    void setUp() {
        wallet = new Wallet();
    }

    @Test
    void calculatesExampleFromAssignment() {
        add(Operation.Type.INCOME, "Зарплата", "20000");
        add(Operation.Type.INCOME, "Зарплата", "40000");
        add(Operation.Type.INCOME, "Бонус", "3000");
        add(Operation.Type.EXPENSE, "Еда", "300");
        add(Operation.Type.EXPENSE, "Еда", "500");
        add(Operation.Type.EXPENSE, "Развлечения", "3000");
        add(Operation.Type.EXPENSE, "Коммунальные услуги", "3000");
        add(Operation.Type.EXPENSE, "Такси", "1500");
        wallet.setBudget("Еда", new BigDecimal("4000"));
        wallet.setBudget("Развлечения", new BigDecimal("3000"));
        wallet.setBudget("Коммунальные услуги", new BigDecimal("2500"));

        assertEquals(new BigDecimal("63000.00"), wallet.getIncome(List.of()));
        assertEquals(new BigDecimal("8300.00"), wallet.getExpenses(List.of()));
        assertEquals(new BigDecimal("54700.00"), wallet.getBalance());
        assertEquals(new BigDecimal("3200.00"), wallet.getRemainingBudget("Еда"));
        assertEquals(new BigDecimal("0.00"), wallet.getRemainingBudget("Развлечения"));
        assertEquals(new BigDecimal("-500.00"), wallet.getRemainingBudget("Коммунальные услуги"));
        assertEquals(new BigDecimal("2300.00"), wallet.getExpenses(List.of("Еда", "Такси", "Еда")));
        String report = ReportFormatter.format(wallet, List.of("Еда", "Такси"));
        assertTrue(report.contains("Общие расходы: 2300.00"));
        assertFalse(report.contains("Зарплата"));
    }

    @Test
    void rejectsUnknownCategoriesAndInvalidLists() {
        assertThrows(IllegalArgumentException.class, () -> wallet.getIncome(List.of("Нет")));
        assertThrows(IllegalArgumentException.class, () -> wallet.setBudget("Нет", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> wallet.getExpenses(null));
    }

    @Test
    void failedOperationDoesNotCreateCategory() {
        assertThrows(IllegalArgumentException.class, () -> add(Operation.Type.EXPENSE, "Еда", "-10"));
        assertTrue(wallet.getCategories().isEmpty());
        assertTrue(wallet.getOperations().isEmpty());
    }

    @Test
    void renamesCategoryWithOperationsAndBudget() {
        add(Operation.Type.EXPENSE, "Еда", "20");
        wallet.setBudget("Еда", new BigDecimal("100"));
        wallet.createCategory("Такси");
        wallet.renameCategory(" Еда ", " Продукты ");

        assertEquals(List.of("Продукты", "Такси"), wallet.getCategories());
        assertEquals("Продукты", wallet.getOperations().get(0).getCategory());
        assertEquals(new BigDecimal("80.00"), wallet.getRemainingBudget("Продукты"));
        assertFalse(wallet.getBudgets().containsKey("Еда"));
    }

    @Test
    void rejectsCategoryCollisionsWithoutChangingWallet() {
        wallet.createCategory("Еда");
        wallet.createCategory("Такси");
        assertThrows(IllegalArgumentException.class, () -> wallet.createCategory(" Еда "));
        assertThrows(IllegalArgumentException.class, () -> wallet.renameCategory("Еда", "Такси"));
        assertEquals(List.of("Еда", "Такси"), wallet.getCategories());
    }

    @Test
    void deletesUnusedCategoryAndItsBudgetButProtectsHistory() {
        wallet.createCategory("Пустая");
        wallet.setBudget("Пустая", BigDecimal.TEN);
        wallet.deleteCategory("Пустая");
        assertTrue(wallet.getBudgets().isEmpty());
        add(Operation.Type.EXPENSE, "Еда", "1");
        assertThrows(IllegalArgumentException.class, () -> wallet.deleteCategory("Еда"));
        assertEquals(List.of("Еда"), wallet.getCategories());
    }

    @Test
    void editsAndRemovesBudgetWithoutChangingOperations() {
        add(Operation.Type.EXPENSE, "Еда", "20");
        wallet.setBudget(" Еда ", new BigDecimal("100"));
        wallet.setBudget("Еда", new BigDecimal("50"));
        assertThrows(IllegalArgumentException.class, () -> wallet.setBudget("Еда", new BigDecimal("-1")));
        assertEquals(new BigDecimal("30.00"), wallet.getRemainingBudget("Еда"));
        wallet.removeBudget("Еда");
        assertEquals(new BigDecimal("20.00"), wallet.getExpenses(List.of("Еда")));
        assertThrows(IllegalArgumentException.class, () -> wallet.getRemainingBudget("Еда"));
        assertThrows(IllegalArgumentException.class, () -> wallet.removeBudget("Еда"));
    }

    @Test
    void warnsAtEightyPercentAtLimitAndBeyondLimit() {
        add(Operation.Type.INCOME, "Зарплата", "1000");
        wallet.createCategory("Еда");
        wallet.setBudget("Еда", new BigDecimal("100"));
        add(Operation.Type.EXPENSE, "Еда", "79.99");
        assertTrue(wallet.getWarnings().isEmpty());
        add(Operation.Type.EXPENSE, "Еда", "0.01");
        assertTrue(wallet.getWarnings().get(0).contains("80%"));
        add(Operation.Type.EXPENSE, "Еда", "20");
        assertTrue(wallet.getWarnings().get(0).contains("исчерпан"));
        add(Operation.Type.EXPENSE, "Еда", "0.01");
        assertTrue(wallet.getWarnings().get(0).contains("на 0.01"));
    }

    @Test
    void warnsOnZeroBalanceAndExpensesExceedingIncome() {
        assertTrue(wallet.getWarnings().isEmpty());
        add(Operation.Type.INCOME, "Зарплата", "10");
        add(Operation.Type.EXPENSE, "Еда", "10");
        assertTrue(wallet.getWarnings().contains("Баланс кошелька равен нулю."));
        add(Operation.Type.EXPENSE, "Еда", "1");
        assertTrue(wallet.getWarnings().contains("Расходы превысили доходы."));
        assertFalse(wallet.getWarnings().contains("Баланс кошелька равен нулю."));
    }

    @Test
    void zeroBudgetIsValidAndReportsMissingOperations() {
        wallet.createCategory("Еда");
        wallet.setBudget("Еда", BigDecimal.ZERO);
        assertEquals(new BigDecimal("0.00"), wallet.getRemainingBudget("Еда"));
        assertTrue(ReportFormatter.format(wallet, List.of("Еда")).contains("Нет операций"));
    }

    @Test
    void returnedCollectionsDoNotAllowBypassingValidation() {
        add(Operation.Type.INCOME, "Зарплата", "10");
        assertThrows(UnsupportedOperationException.class, () -> wallet.getCategories().clear());
        assertThrows(UnsupportedOperationException.class, () -> wallet.getOperations().clear());
        assertThrows(UnsupportedOperationException.class, () -> wallet.getBudgets().put("Нет", BigDecimal.TEN));
        assertEquals(new BigDecimal("10.00"), wallet.getBalance());
    }

    private void add(Operation.Type type, String category, String amount) {
        wallet.addOperation(type, category, new BigDecimal(amount));
    }
}
