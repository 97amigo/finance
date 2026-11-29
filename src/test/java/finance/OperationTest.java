package finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class OperationTest {
    @Test
    void parsesMoneyWithoutFloatingPointErrors() {
        assertEquals(new BigDecimal("10.50"), Operation.parseAmount(" 10,50 "));
        assertEquals(new BigDecimal("0.30"), Operation.parseAmount("0.10").add(Operation.parseAmount("0.20")));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"-1", "0.001", "NaN", "1e3", "1,2.3", "   "})
    void rejectsInvalidAmounts(String text) {
        assertThrows(IllegalArgumentException.class, () -> Operation.parseAmount(text));
    }

    @Test
    void rejectsZeroAndInvalidOperationFields() {
        assertThrows(IllegalArgumentException.class, () -> new Operation(Operation.Type.INCOME, "Еда", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new Operation(null, "Еда", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> new Operation(Operation.Type.EXPENSE, " ", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> new Operation(Operation.Type.EXPENSE, "Еда\nТакси", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> new Operation(Operation.Type.INCOME, "Доход", null));
        assertThrows(IllegalArgumentException.class, () -> new Operation(Operation.Type.INCOME, "Доход", new BigDecimal("1.001")));
    }
}
