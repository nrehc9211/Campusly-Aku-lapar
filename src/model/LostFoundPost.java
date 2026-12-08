package model;

import util.TextUtil;

/**
 * A lost item report or a found item report.
 * posts.txt: LOST|id|owner|title|description|status|date|category|location|dateFound|photo
 *        or  FOUND|...same fields...
 * Status: OPEN or RETURNED. dateFound is the day it was lost / found (not the posting date).
 */
public class LostFoundPost extends Post {
    private String kind;        // "LOST" or "FOUND"
    private String category;    // Electronics, Card, Bottle, Book, Clothing, Other
    private String location;
    private String dateFound;   // YYYY-MM-DD
    private String photo;       // file name in uploads/ (may be empty)

    public LostFoundPost(String kind, String id, String ownerId, String title, String description,
                         String status, String createdDate, String category, String location,
                         String dateFound, String photo) {
        super(id, ownerId, title, description, status, createdDate);
        this.kind = kind;
        this.category = category;
        this.location = location;
        this.dateFound = dateFound;
        this.photo = photo;
    }

    @Override
    public String getType() {
        return kind;
    }

    @Override
    public String toFileLine() {
        return TextUtil.join(kind, id, ownerId, title, description, status, createdDate,
            category, location, dateFound, photo);
    }

    @Override
    public String getSummary() {
        return id + " [" + kind + "] " + title + " | " + category + " | at " + location + " | " + status;
    }

    @Override
    public void close() {
        status = "RETURNED";
    }

    @Override
    public boolean isOpen() {
        return status.equals("OPEN");
    }

    @Override
    public String toJson() {
        return baseJson().put("category", category).put("location", location)
            .put("dateFound", dateFound).put("photo", photo).toString();
    }

    @Override
    public boolean matches(String keyword) {
        return super.matches(keyword)
            || TextUtil.containsIgnoreCase(category, keyword)
            || TextUtil.containsIgnoreCase(location, keyword);
    }

    public String getKind() { return kind; }
    public String getCategory() { return category; }
    public String getLocation() { return location; }
    public String getDateFound() { return dateFound; }
    public String getPhoto() { return photo; }

    public void setPhoto(String photo) { this.photo = photo; }
}
