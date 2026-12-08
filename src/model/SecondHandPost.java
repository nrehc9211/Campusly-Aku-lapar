package model;

import util.TextUtil;

/**
 * An item for sale in the second-hand market.
 * posts.txt: SALE|id|owner|title|description|status|date|price|condition|category|pickupLocation|photo
 * Status: AVAILABLE or SOLD.
 */
public class SecondHandPost extends Post {
    private double price;           // in RM
    private String condition;       // New, Like new, Good, Fair
    private String category;        // Books, Electronics, Room essentials, Clothing, Other
    private String pickupLocation;
    private String photo;

    public SecondHandPost(String id, String ownerId, String title, String description, String status,
                          String createdDate, double price, String condition, String category,
                          String pickupLocation, String photo) {
        super(id, ownerId, title, description, status, createdDate);
        this.price = price;
        this.condition = condition;
        this.category = category;
        this.pickupLocation = pickupLocation;
        this.photo = photo;
    }

    @Override
    public String getType() {
        return "SALE";
    }

    @Override
    public String toFileLine() {
        return TextUtil.join("SALE", id, ownerId, title, description, status, createdDate,
            String.valueOf(price), condition, category, pickupLocation, photo);
    }

    @Override
    public String getSummary() {
        return id + " [SALE] " + title + " | RM " + String.format("%.2f", price) + " | " + condition + " | " + status;
    }

    @Override
    public void close() {
        status = "SOLD";
    }

    @Override
    public boolean isOpen() {
        return status.equals("AVAILABLE");
    }

    @Override
    public String toJson() {
        return baseJson().put("price", price).put("condition", condition).put("category", category)
            .put("pickupLocation", pickupLocation).put("photo", photo).toString();
    }

    @Override
    public boolean matches(String keyword) {
        return super.matches(keyword)
            || TextUtil.containsIgnoreCase(condition, keyword)
            || TextUtil.containsIgnoreCase(category, keyword);
    }

    public double getPrice() { return price; }
    public String getCondition() { return condition; }
    public String getCategory() { return category; }
    public String getPickupLocation() { return pickupLocation; }
    public String getPhoto() { return photo; }

    public void setPrice(double price) { this.price = price; }
    public void setPhoto(String photo) { this.photo = photo; }
}
