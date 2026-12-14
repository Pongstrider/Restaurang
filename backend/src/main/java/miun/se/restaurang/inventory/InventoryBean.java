package miun.se.restaurang.inventory;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named("inventoryBean")
@ViewScoped
public class InventoryBean implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(InventoryBean.class.getName());

    @Inject
    InventoryDao inventoryDao;

    private List<InventoryItem> inventoryList = new ArrayList<>();
    private List<ShoppingItem> shoppingList = new ArrayList<>();
    private List<UsedIngredientItem> usedIngredients = new ArrayList<>();
    private String statusMessage = "";
    private String dialogIngredientName;
    private BigDecimal dialogPurchaseAmount;

    @PostConstruct
    public void initialize() {
        reloadLists();
    }

    public void addIngredientFromDialog() {
        if (dialogIngredientName == null || dialogIngredientName.isBlank()) {
            statusMessage = "Ange ett ingrediensnamn.";
            return;
        }
        try {
            inventoryDao.createIngredient(dialogIngredientName.trim());
            dialogIngredientName = "";
            statusMessage = "Ingrediensen finns nu i databasen.";
            reloadLists();
        } catch (Exception exception) {
            reportFailure("Kunde inte lägga till ingrediensen.", exception);
        }
    }

    public void deleteIngredient(InventoryItem item) {
        if (item == null) {
            statusMessage = "Välj en ingrediens att ta bort.";
            return;
        }
        try {
            if (!inventoryDao.deleteIngredient(item.getIngredientId())) {
                statusMessage = "Ingrediensen används i ett recept eller i inköpshistorik och kan därför inte tas bort.";
                return;
            }
            statusMessage = "Ingrediensen har tagits bort från registret.";
            reloadLists();
        } catch (Exception exception) {
            reportFailure("Kunde inte ta bort ingrediensen.", exception);
        }
    }

    public void addPurchaseFromDialog() {
        if (dialogIngredientName == null || dialogIngredientName.isBlank()) {
            statusMessage = "Ange ett ingrediensnamn.";
            return;
        }
        if (!isValidAmount(dialogPurchaseAmount, false)) {
            statusMessage = "Ange en inköpsmängd större än 0 gram med högst tre decimaler.";
            return;
        }
        try {
            inventoryDao.createPurchase(dialogIngredientName.trim(), dialogPurchaseAmount);
            dialogIngredientName = "";
            dialogPurchaseAmount = null;
            statusMessage = "Inköpet har lagts till. Om ingrediensen saknades skapades den automatiskt.";
            reloadLists();
        } catch (Exception exception) {
            reportFailure("Kunde inte lägga till inköpet eller registrera ingrediensen.", exception);
        }
    }

    public void saveInventoryAmount(InventoryItem item) {
        if (item == null || !isValidAmount(item.getAmount(), true)) {
            statusMessage = "Lagersaldot måste vara 0 eller mer gram med högst tre decimaler.";
            return;
        }
        try {
            inventoryDao.updateInventoryAmount(item.getIngredientId(), item.getAmount());
            statusMessage = "Lagersaldot har sparats.";
            reloadLists();
        } catch (Exception exception) {
            reportFailure("Kunde inte spara lagersaldot.", exception);
        }
    }

    public void adjustInventory(InventoryItem item, int adjustment) {
        if (item == null || item.getAmount() == null) {
            statusMessage = "Lagersaldot är ogiltigt.";
            return;
        }
        BigDecimal updatedAmount = item.getAmount().add(BigDecimal.valueOf(adjustment));
        if (updatedAmount.signum() < 0) {
            updatedAmount = BigDecimal.ZERO;
        }
        item.setAmount(updatedAmount);
        saveInventoryAmount(item);
    }

    public void savePurchaseAmount(ShoppingItem item) {
        if (item == null || !isValidAmount(item.getAmount(), false)) {
            statusMessage = "Inköpsmängden måste vara större än 0 gram med högst tre decimaler.";
            return;
        }
        try {
            inventoryDao.updatePurchaseAmount(item.getId(), item.getAmount());
            statusMessage = "Inköpsmängden har sparats.";
            reloadLists();
        } catch (Exception exception) {
            reportFailure("Kunde inte spara inköpsmängden.", exception);
        }
    }

    public void adjustPurchase(ShoppingItem item, int adjustment) {
        if (item == null || item.getAmount() == null) {
            statusMessage = "Inköpsmängden är ogiltig.";
            return;
        }
        BigDecimal updatedAmount = item.getAmount().add(BigDecimal.valueOf(adjustment));
        if (updatedAmount.signum() <= 0) {
            statusMessage = "Inköpsmängden måste vara större än 0 gram.";
            return;
        }
        item.setAmount(updatedAmount);
        savePurchaseAmount(item);
    }

    public void completeShopping() {
        try {
            int completed = inventoryDao.completePendingPurchases();
            statusMessage = completed == 0
                    ? "Inköpslistan är redan tom."
                    : completed + " inköp har genomförts och lagret har uppdaterats.";
            reloadLists();
        } catch (Exception exception) {
            reportFailure("Kunde inte genomföra inköpen.", exception);
        }
    }

    public void resetUsage() {
        try {
            inventoryDao.resetUsageStatistics();
            statusMessage = "Förbrukningsstatistiken har nollställts.";
            reloadLists();
        } catch (Exception exception) {
            reportFailure("Kunde inte nollställa förbrukningsstatistiken.", exception);
        }
    }

    private void reloadLists() {
        try {
            inventoryList = inventoryDao.findInventory();
            shoppingList = inventoryDao.findActivePurchases();
            usedIngredients = inventoryDao.findUsedIngredients();
        } catch (Exception exception) {
            reportFailure("Kunde inte läsa inventory-data från databasen.", exception);
        }
    }

    private void reportFailure(String message, Exception exception) {
        LOGGER.log(Level.SEVERE, message, exception);
        statusMessage = message;
    }

    private boolean isValidAmount(BigDecimal amount, boolean allowZero) {
        if (amount == null || (allowZero ? amount.signum() < 0 : amount.signum() <= 0)) {
            return false;
        }
        BigDecimal normalized = amount.stripTrailingZeros();
        return normalized.scale() <= 3 && normalized.precision() - normalized.scale() <= 9;
    }

    public List<InventoryItem> getInventoryList() {
        return inventoryList;
    }

    public List<ShoppingItem> getShoppingList() {
        return shoppingList;
    }

    public List<UsedIngredientItem> getUsedIngredients() {
        return usedIngredients;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public String getDialogIngredientName() {
        return dialogIngredientName;
    }

    public void setDialogIngredientName(String dialogIngredientName) {
        this.dialogIngredientName = dialogIngredientName;
    }

    public BigDecimal getDialogPurchaseAmount() {
        return dialogPurchaseAmount;
    }

    public void setDialogPurchaseAmount(BigDecimal dialogPurchaseAmount) {
        this.dialogPurchaseAmount = dialogPurchaseAmount;
    }
}