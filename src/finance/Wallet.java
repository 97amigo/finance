package finance;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Wallet implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final LinkedHashSet<String> categories = new LinkedHashSet<>();
    private final ArrayList<Operation> operations = new ArrayList<>();
    private final LinkedHashMap<String, BigDecimal> budgets = new LinkedHashMap<>();

    public void createCategory(String name) {
        String category = checkCategory(name);
        if (!categories.add(category)) {
            throw new IllegalArgumentException("Категория уже существует: " + category);
        }
    }

    public void addOperation(Operation.Type type, String category, BigDecimal amount) {
        Operation operation = new Operation(type, category, amount);
        categories.add(operation.getCategory());
        operations.add(operation);
    }

    public void setBudget(String category, BigDecimal limit) {
        requireCategory(category);
        budgets.put(category, Operation.checkAmount(limit));
    }

    public List<Operation> getOperations() {
        return new ArrayList<>(operations);
    }

    public BigDecimal getIncome(List<String> selectedCategories) {
        return getTotal(Operation.Type.INCOME, selectedCategories);
    }

    public BigDecimal getExpenses(List<String> selectedCategories) {
        return getTotal(Operation.Type.EXPENSE, selectedCategories);
    }

    public BigDecimal getBalance() {
        return getIncome(List.of()).subtract(getExpenses(List.of()));
    }

    public BigDecimal getRemainingBudget(String category) {
        requireCategory(category);
        if (!budgets.containsKey(category)) {
            throw new IllegalArgumentException("Бюджет не установлен: " + category);
        }
        return budgets.get(category).subtract(getExpenses(List.of(category)));
    }

    public String getReport(List<String> selectedCategories) {
        Set<String> selected = selectCategories(selectedCategories);
        List<String> names = new ArrayList<>(selected);
        BigDecimal income = getIncome(names);
        BigDecimal expenses = getExpenses(names);
        StringBuilder report = new StringBuilder();
        report.append("Общий доход: ").append(income.toPlainString()).append('\n');
        report.append("Общие расходы: ").append(expenses.toPlainString()).append('\n');
        report.append(selectedCategories.isEmpty() ? "Баланс кошелька: " : "Баланс выбранных категорий: ");
        report.append(income.subtract(expenses).toPlainString()).append('\n');
        report.append("Доходы и расходы по категориям:\n");
        for (String category : selected) {
            report.append(category).append(": доход ").append(getIncome(List.of(category)).toPlainString());
            report.append(", расход ").append(getExpenses(List.of(category)).toPlainString()).append('\n');
        }
        report.append("Бюджеты по категориям:\n");
        for (String category : selected) {
            report.append(category).append(": ");
            if (budgets.containsKey(category)) {
                report.append(budgets.get(category).toPlainString());
                report.append(", оставшийся бюджет: ").append(getRemainingBudget(category).toPlainString());
            } else {
                report.append("бюджет не установлен");
            }
            report.append('\n');
        }
        if (selected.isEmpty()) {
            report.append("Категорий и операций пока нет.\n");
        }
        return report.toString();
    }

    public List<String> getWarnings() {
        List<String> warnings = new ArrayList<>();
        if (getExpenses(List.of()).compareTo(getIncome(List.of())) > 0) {
            warnings.add("Расходы превысили доходы.");
        }
        for (String category : budgets.keySet()) {
            BigDecimal remaining = getRemainingBudget(category);
            if (remaining.signum() < 0) {
                warnings.add("Превышен бюджет категории «" + category + "» на "
                        + remaining.negate().toPlainString() + ".");
            }
        }
        return warnings;
    }

    private BigDecimal getTotal(Operation.Type type, List<String> selectedCategories) {
        Set<String> selected = selectCategories(selectedCategories);
        BigDecimal total = ZERO;
        for (Operation operation : operations) {
            if (operation.getType() == type && selected.contains(operation.getCategory())) {
                total = total.add(operation.getAmount());
            }
        }
        return total;
    }

    private Set<String> selectCategories(List<String> selectedCategories) {
        if (selectedCategories.isEmpty()) {
            return new LinkedHashSet<>(categories);
        }
        Set<String> selected = new LinkedHashSet<>();
        for (String category : selectedCategories) {
            requireCategory(category);
            selected.add(category);
        }
        return selected;
    }

    private void requireCategory(String category) {
        if (!categories.contains(category)) {
            throw new IllegalArgumentException("Категория не найдена: " + category);
        }
    }

    static String checkCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new IllegalArgumentException("Название категории не может быть пустым.");
        }
        return category.trim();
    }
}
