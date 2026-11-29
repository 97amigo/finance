package finance;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;

public class Operation implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Type {
        INCOME, EXPENSE
    }

    private final Type type;
    private final String category;
    private final BigDecimal amount;

    public Operation(Type type, String category, BigDecimal amount) {
        if (type == null) {
            throw new IllegalArgumentException("Укажите тип операции.");
        }
        this.type = type;
        this.category = Wallet.checkCategory(category);
        this.amount = checkAmount(amount);
        if (this.amount.signum() == 0) {
            throw new IllegalArgumentException("Сумма операции должна быть больше нуля.");
        }
    }

    public Type getType() {
        return type;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public static BigDecimal parseAmount(String text) {
        if (text == null || !text.trim().matches("[0-9]+([.,][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Введите неотрицательную сумму, не более двух знаков после запятой.");
        }
        return checkAmount(new BigDecimal(text.trim().replace(',', '.')));
    }

    static BigDecimal checkAmount(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("Сумма не может быть отрицательной.");
        }
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Допускается не больше двух знаков после запятой.");
        }
    }
}
