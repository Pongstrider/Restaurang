package miun.se.restaurang.inventory;

import java.io.Serializable;
import java.math.BigDecimal;

public class InventoryItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private int ingredientId;
    private String name;
    private BigDecimal amount;

    public int getIngredientId() {
        return ingredientId;
    }

    public void setIngredientId(int ingredientId) {
        this.ingredientId = ingredientId;
    }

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
}