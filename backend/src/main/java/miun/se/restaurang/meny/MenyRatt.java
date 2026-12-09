package miun.se.restaurang.meny;

import java.io.Serializable;

public class MenyRatt implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String name;
    private int price;
    private String description;
    private String categoryName;
    private String recipeContents;
    private String steakGrades;
    private String accompaniments;
    private boolean inMenu;

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getPrice() {
        return price;
    }

    public void setPrice(int price) {
        this.price = price;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getRecipeContents() {
        return recipeContents;
    }

    public void setRecipeContents(String recipeContents) {
        this.recipeContents = recipeContents;
    }

    public String getSteakGrades() {
        return steakGrades;
    }

    public void setSteakGrades(String steakGrades) {
        this.steakGrades = steakGrades;
    }

    public String getAccompaniments() {
        return accompaniments;
    }

    public void setAccompaniments(String accompaniments) {
        this.accompaniments = accompaniments;
    }

    public boolean isInMenu() {
        return inMenu;
    }

    public void setInMenu(boolean inMenu) {
        this.inMenu = inMenu;
    }
}