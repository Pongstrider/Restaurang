package miun.se.restaurang.meny;

import java.io.Serializable;
import java.math.BigDecimal;

public class ReceptIngrediensInput implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer ingredientId;
    private BigDecimal amountGrams;

    public Integer getIngredientId() {
        return ingredientId;
    }

    public void setIngredientId(Integer ingredientId) {
        this.ingredientId = ingredientId;
    }

    public BigDecimal getAmountGrams() {
        return amountGrams;
    }

    public void setAmountGrams(BigDecimal amountGrams) {
        this.amountGrams = amountGrams;
    }
}