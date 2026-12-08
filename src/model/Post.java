package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * Abstract parent of every post (inheritance hierarchy #2).
 * TeamPost, LostFoundPost and SecondHandPost all live in ONE Post[] array
 * in PostManager. Each subclass overrides how it is saved, shown, searched,
 * closed and turned into JSON, so PostManager can treat them all the same way.
 */
public abstract class Post {
    protected String id;           // P0001, P0002, ...
    protected String ownerId;      // internal user ID of the poster
    protected String title;
    protected String description;
    protected String status;       // depends on the subclass
    protected String createdDate;  // YYYY-MM-DD

    public Post(String id, String ownerId, String title, String description,
                String status, String createdDate) {
        this.id = id;
        this.ownerId = ownerId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.createdDate = createdDate;
    }

    /** First field in posts.txt: TEAM, LOST, FOUND or SALE. */
    public abstract String getType();

    /** One line for posts.txt. */
    public abstract String toFileLine();

    /** One-line text for lists and logs. */
    public abstract String getSummary();

    /** Marks the post as finished (team closed / item returned / item sold). */
    public abstract void close();

    /** True while the post is still active. */
    public abstract boolean isOpen();

    /** All the fields the web page needs, as JSON. */
    public abstract String toJson();

    /** Keyword search on title and description. Subclasses add their own fields. */
    public boolean matches(String keyword) {
        if (TextUtil.isBlank(keyword)) {
            return true;
        }
        return TextUtil.containsIgnoreCase(title, keyword)
            || TextUtil.containsIgnoreCase(description, keyword);
    }

    public boolean isOwnedBy(String userId) {
        return ownerId.equals(userId);
    }

    /** The fields every post has; subclasses add theirs and call toString(). */
    protected JsonBuilder baseJson() {
        return new JsonBuilder().put("id", id).put("type", getType()).put("ownerId", ownerId)
            .put("title", title).put("description", description).put("status", status)
            .put("createdDate", createdDate).put("open", isOpen());
    }

    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getStatus() { return status; }
    public String getCreatedDate() { return createdDate; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
}
