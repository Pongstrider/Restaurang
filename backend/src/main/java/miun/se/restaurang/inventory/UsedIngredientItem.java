package miun.se.restaurang.inventory;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class UsedIngredientItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private String name;
    private BigDecimal amount;
    private LocalDateTime lastReset;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public LocalDateTime getLastReset() {
        return lastReset;
    }

    public void setLastReset(LocalDateTime lastReset) {
        this.lastReset = lastReset;
    }
}