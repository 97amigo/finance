package finance.cli;

import finance.Wallet;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Один формат для отчёта в терминале и текстовом файле. */
public final class ReportFormatter {
    private ReportFormatter() {
    }

    public static String format(Wallet wallet, List<String> selectedCategories) {
        List<String> selected = wallet.getCategories(selectedCategories);
        BigDecimal income = wallet.getIncome(selectedCategories);
        BigDecimal expenses = wallet.getExpenses(selectedCategories);
        StringBuilder report = new StringBuilder();
        report.append("Общий доход: ").append(income.toPlainString()).append('\n');
        report.append("Общие расходы: ").append(expenses.toPlainString()).append('\n');
        report.append(selectedCategories.isEmpty() ? "Баланс кошелька: " : "Баланс выбранных категорий: ");
        report.append(income.subtract(expenses).toPlainString()).append('\n');

        int width = Math.max(9, selected.stream().mapToInt(String::length).max().orElse(9));
        String row = "%-" + width + "s | %14s | %14s | %14s | %14s%n";
        report.append(String.format(Locale.ROOT, row, "Категория", "Доход", "Расход", "Бюджет", "Остаток"));
        report.append("-".repeat(width + 72)).append('\n');
        Map<String, BigDecimal> budgets = wallet.getBudgets();
        for (String category : selected) {
            String budget = budgets.containsKey(category) ? budgets.get(category).toPlainString() : "не установлен";
            String remaining = budgets.containsKey(category) ? wallet.getRemainingBudget(category).toPlainString() : "—";
            report.append(String.format(Locale.ROOT, row, category,
                    wallet.getIncome(List.of(category)).toPlainString(),
                    wallet.getExpenses(List.of(category)).toPlainString(), budget, remaining));
        }
        boolean hasOperations = wallet.getOperations().stream()
                .anyMatch(operation -> selected.contains(operation.getCategory()));
        if (!hasOperations) {
            report.append("Нет операций для выбранных категорий.\n");
        }
        report.append("Все суммы в рублях. Бюджеты учитываются за всё время.\n");
        return report.toString();
    }
}
