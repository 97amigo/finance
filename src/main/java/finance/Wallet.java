package finance;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

    public void renameCategory(String name, String newName) {
        String category = requireCategory(name);
        String replacement = checkCategory(newName);
        if (categories.contains(replacement)) {
            throw new IllegalArgumentException("Категория уже существует: " + replacement);
        }
        LinkedHashSet<String> renamed = new LinkedHashSet<>();
        for (String existing : categories) {
            renamed.add(existing.equals(category) ? replacement : existing);
        }
        categories.clear();
        categories.addAll(renamed);
        for (int i = 0; i < operations.size(); i++) {
            Operation operation = operations.get(i);
            if (operation.getCategory().equals(category)) {
                operations.set(i, new Operation(operation.getType(), replacement, operation.getAmount()));
            }
        }
        if (budgets.containsKey(category)) {
            budgets.put(replacement, budgets.remove(category));
        }
    }

    public void deleteCategory(String name) {
        String category = requireCategory(name);
        for (Operation operation : operations) {
            if (operation.getCategory().equals(category)) {
                throw new IllegalArgumentException("В категории есть операции. Можно переименовать её.");
            }
        }
        categories.remove(category);
        budgets.remove(category);
    }

    public void addOperation(Operation.Type type, String category, BigDecimal amount) {
        Operation operation = new Operation(type, category, amount);
        categories.add(operation.getCategory());
        operations.add(operation);
    }

    public void setBudget(String category, BigDecimal limit) {
        budgets.put(requireCategory(category), Operation.checkAmount(limit));
    }

    public void removeBudget(String name) {
        String category = requireCategory(name);
        if (budgets.remove(category) == null) {
            throw new IllegalArgumentException("Бюджет не установлен: " + category);
        }
    }

    public List<String> getCategories() {
        return List.copyOf(categories);
    }

    public List<String> getCategories(List<String> selectedCategories) {
        return List.copyOf(selectCategories(selectedCategories));
    }

    public Map<String, BigDecimal> getBudgets() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(budgets));
    }

    public List<Operation> getOperations() {
        return List.copyOf(operations);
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
        category = requireCategory(category);
        if (!budgets.containsKey(category)) {
            throw new IllegalArgumentException("Бюджет не установлен: " + category);
        }
        return budgets.get(category).subtract(getExpenses(List.of(category)));
    }

    public List<String> getWarnings() {
        List<String> warnings = new ArrayList<>();
        if (getExpenses(List.of()).compareTo(getIncome(List.of())) > 0) {
            warnings.add("Расходы превысили доходы.");
        }
        if (!operations.isEmpty() && getBalance().signum() == 0) {
            warnings.add("Баланс кошелька равен нулю.");
        }
        for (String category : budgets.keySet()) {
            BigDecimal remaining = getRemainingBudget(category);
            if (remaining.signum() < 0) {
                warnings.add("Превышен бюджет категории «" + category + "» на "
                        + remaining.negate().toPlainString() + ".");
            } else if (remaining.signum() == 0) {
                warnings.add("Бюджет категории «" + category + "» исчерпан.");
            } else if (getExpenses(List.of(category)).compareTo(budgets.get(category)
                    .multiply(new BigDecimal("0.80"))) >= 0) {
                warnings.add("Использовано не менее 80% бюджета категории «" + category + "».");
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
        if (selectedCategories == null) {
            throw new IllegalArgumentException("Укажите список категорий.");
        }
        if (selectedCategories.isEmpty()) {
            return new LinkedHashSet<>(categories);
        }
        Set<String> selected = new LinkedHashSet<>();
        for (String category : selectedCategories) {
            selected.add(requireCategory(category));
        }
        return selected;
    }

    private String requireCategory(String category) {
        category = checkCategory(category);
        if (!categories.contains(category)) {
            throw new IllegalArgumentException("Категория не найдена: " + category);
        }
        return category;
    }

    static String checkCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new IllegalArgumentException("Название категории не может быть пустым.");
        }
        if (category.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Название категории не должно содержать управляющие символы.");
        }
        return category.trim();
    }
}
